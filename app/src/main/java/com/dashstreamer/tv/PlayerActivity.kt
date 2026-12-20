package com.dashstreamer.tv

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.KeyEvent
import android.view.View
import android.widget.Button
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.ui.PlayerView

class PlayerActivity : AppCompatActivity() {

    private lateinit var playerView: PlayerView
    private lateinit var tvFeedback: TextView
    private lateinit var errorOverlay: View
    private lateinit var tvErrorMessage: TextView
    private lateinit var btnRetry: Button

    private var player: ExoPlayer? = null
    private var currentUrl: String = ""
    private val feedbackHandler = Handler(Looper.getMainLooper())
    private val hideFeedbackRunnable = Runnable { tvFeedback.visibility = View.GONE }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_player)
        enterImmersiveMode()

        playerView = findViewById(R.id.playerView)
        tvFeedback = findViewById(R.id.tvFeedback)
        errorOverlay = findViewById(R.id.errorOverlay)
        tvErrorMessage = findViewById(R.id.tvErrorMessage)
        btnRetry = findViewById(R.id.btnRetry)
        val btnBack: Button = findViewById(R.id.btnBack)

        btnRetry.setOnClickListener {
            hideError()
            startStream(currentUrl)
        }
        btnBack.setOnClickListener { finish() }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (errorOverlay.visibility == View.GONE && playerView.isControllerFullyVisible) {
                    playerView.hideController()
                } else {
                    finish()
                }
            }
        })

        currentUrl = extractUrlFromIntent(intent).orEmpty()
        if (currentUrl.isNotEmpty()) {
            StreamHistory.add(this, currentUrl)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val newUrl = extractUrlFromIntent(intent)
        if (!newUrl.isNullOrBlank()) {
            currentUrl = newUrl
            StreamHistory.add(this, currentUrl)
            hideError()
            startStream(currentUrl)
        }
    }

    override fun onStart() {
        super.onStart()
        initializePlayer()
        if (StreamClassifier.isValidHttpUrl(currentUrl)) {
            startStream(currentUrl)
        } else {
            showError("No valid stream URL was provided.")
        }
    }

    override fun onStop() {
        releasePlayer()
        super.onStop()
    }

    override fun onDestroy() {
        feedbackHandler.removeCallbacks(hideFeedbackRunnable)
        super.onDestroy()
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (errorOverlay.visibility == View.VISIBLE) {
            return super.dispatchKeyEvent(event)
        }

        val activePlayer = player ?: return super.dispatchKeyEvent(event)
        if (event.action == KeyEvent.ACTION_DOWN) {
            when (event.keyCode) {
                KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> {
                    togglePlayPause(activePlayer)
                    return true
                }
                KeyEvent.KEYCODE_MEDIA_PLAY -> {
                    activePlayer.play()
                    showFeedback("Playing")
                    return true
                }
                KeyEvent.KEYCODE_MEDIA_PAUSE -> {
                    activePlayer.pause()
                    showFeedback("Paused")
                    return true
                }
                KeyEvent.KEYCODE_MEDIA_STOP -> {
                    finish()
                    return true
                }
                KeyEvent.KEYCODE_MEDIA_REWIND -> {
                    seekBy(activePlayer, -SEEK_STEP_MS)
                    return true
                }
                KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> {
                    seekBy(activePlayer, SEEK_STEP_MS)
                    return true
                }
            }

            // When controls are hidden, make the Mi TV remote D-pad feel effortless
            if (!playerView.isControllerFullyVisible) {
                when (event.keyCode) {
                    KeyEvent.KEYCODE_DPAD_CENTER,
                    KeyEvent.KEYCODE_ENTER -> {
                        togglePlayPause(activePlayer)
                        playerView.showController()
                        return true
                    }
                    KeyEvent.KEYCODE_DPAD_LEFT -> {
                        seekBy(activePlayer, -SEEK_STEP_MS)
                        return true
                    }
                    KeyEvent.KEYCODE_DPAD_RIGHT -> {
                        seekBy(activePlayer, SEEK_STEP_MS)
                        return true
                    }
                    KeyEvent.KEYCODE_DPAD_UP,
                    KeyEvent.KEYCODE_DPAD_DOWN -> {
                        playerView.showController()
                        return true
                    }
                }
            }
        }

        return super.dispatchKeyEvent(event)
    }

    private fun initializePlayer() {
        if (player != null) return
        val trackSelector = DefaultTrackSelector(this)
        player = ExoPlayer.Builder(this)
            .setTrackSelector(trackSelector)
            .build()
            .also { exoPlayer ->
                exoPlayer.addListener(object : Player.Listener {
                    override fun onPlaybackStateChanged(playbackState: Int) {
                        if (playbackState == Player.STATE_READY) {
                            hideError()
                        }
                    }

                    override fun onPlayerError(error: PlaybackException) {
                        showError(formatPlaybackError(error))
                    }
                })
                playerView.player = exoPlayer
            }
    }

    private fun startStream(url: String) {
        val exoPlayer = player ?: return
        val streamType = StreamClassifier.classify(url)
        val itemBuilder = MediaItem.Builder().setUri(Uri.parse(url))
        if (streamType.mimeType != null) {
            itemBuilder.setMimeType(streamType.mimeType)
        }

        showFeedback("Loading ${streamType.label}…")
        exoPlayer.setMediaItem(itemBuilder.build())
        exoPlayer.prepare()
        exoPlayer.playWhenReady = true
    }

    private fun releasePlayer() {
        playerView.player = null
        player?.release()
        player = null
    }

    private fun togglePlayPause(exoPlayer: ExoPlayer) {
        if (exoPlayer.isPlaying) {
            exoPlayer.pause()
            showFeedback("Paused")
        } else {
            exoPlayer.play()
            showFeedback("Playing")
        }
    }

    private fun seekBy(exoPlayer: ExoPlayer, deltaMs: Long) {
        val target = (exoPlayer.currentPosition + deltaMs).coerceAtLeast(0L)
        val bounded = if (exoPlayer.duration > 0) target.coerceAtMost(exoPlayer.duration) else target
        exoPlayer.seekTo(bounded)
        val seconds = (deltaMs / 1000L).toInt()
        showFeedback(if (seconds > 0) "+${seconds}s" else "${seconds}s")
    }

    private fun showFeedback(text: String) {
        tvFeedback.text = text
        tvFeedback.visibility = View.VISIBLE
        feedbackHandler.removeCallbacks(hideFeedbackRunnable)
        feedbackHandler.postDelayed(hideFeedbackRunnable, 1200L)
    }

    private fun showError(message: String) {
        tvErrorMessage.text = message
        errorOverlay.visibility = View.VISIBLE
        btnRetry.requestFocus()
    }

    private fun hideError() {
        errorOverlay.visibility = View.GONE
        playerView.requestFocus()
    }

    private fun formatPlaybackError(error: PlaybackException): String {
        val name = error.errorCodeName
        return when {
            error.errorCode == PlaybackException.ERROR_CODE_DRM_SCHEME_UNSUPPORTED ||
                error.errorCode == PlaybackException.ERROR_CODE_DRM_LICENSE_ACQUISITION_FAILED ||
                error.errorCode == PlaybackException.ERROR_CODE_DRM_DISALLOWED_OPERATION ||
                error.errorCode == PlaybackException.ERROR_CODE_DRM_CONTENT_ERROR ->
                "This stream appears to be DRM-protected and cannot play without an authorized license. ($name)"

            error.errorCode == PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS ->
                "The server rejected the stream request (expired token, HTTP 403/404, or access restriction). ($name)"

            error.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED ||
                error.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT ->
                "Network error while reaching the stream. Check your TV's Wi-Fi connection and URL. ($name)"

            else ->
                "${error.localizedMessage ?: "Unsupported or unreachable stream format."} ($name)"
        }
    }

    private fun extractUrlFromIntent(intent: Intent?): String? {
        if (intent == null) return null
        intent.getStringExtra(EXTRA_STREAM_URL)?.takeIf { it.isNotBlank() }?.let { return it.trim() }

        val data = intent.data ?: return null
        return if (data.scheme == "dashstreamer" && data.host == "play") {
            data.getQueryParameter("url")?.trim()
        } else {
            data.toString().trim()
        }
    }

    private fun enterImmersiveMode() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }

    companion object {
        const val EXTRA_STREAM_URL = "extra_stream_url"
        private const val SEEK_STEP_MS = 10_000L
    }
}
