package com.dashstreamer.tv

import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView

class MainActivity : AppCompatActivity() {

    private lateinit var etStreamUrl: EditText
    private lateinit var tvLanAddress: TextView
    private lateinit var tvNoRecent: TextView
    private lateinit var recentAdapter: RecentStreamsAdapter
    private var lanPushServer: LanPushServer? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        etStreamUrl = findViewById(R.id.etStreamUrl)
        tvLanAddress = findViewById(R.id.tvLanAddress)
        tvNoRecent = findViewById(R.id.tvNoRecent)

        val btnPlay: Button = findViewById(R.id.btnPlay)
        val btnPaste: Button = findViewById(R.id.btnPaste)
        val btnClear: Button = findViewById(R.id.btnClear)
        val cardDemoHls: View = findViewById(R.id.cardDemoHls)
        val cardDemoDash: View = findViewById(R.id.cardDemoDash)
        val rvRecent: RecyclerView = findViewById(R.id.rvRecentStreams)

        recentAdapter = RecentStreamsAdapter(
            onSelect = { url -> openPlayer(url) },
            onRemove = { url ->
                StreamHistory.remove(this, url)
                refreshRecentStreams()
            }
        )
        rvRecent.layoutManager = LinearLayoutManager(this)
        rvRecent.adapter = recentAdapter

        btnPlay.setOnClickListener {
            val url = etStreamUrl.text.toString().trim()
            if (url.isEmpty()) {
                Toast.makeText(this, R.string.error_empty_url, Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            if (!StreamClassifier.isValidHttpUrl(url)) {
                Toast.makeText(this, R.string.error_invalid_url, Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            openPlayer(url)
        }

        etStreamUrl.setOnEditorActionListener { _, actionId, event ->
            val isGo = actionId == EditorInfo.IME_ACTION_GO ||
                actionId == EditorInfo.IME_ACTION_DONE ||
                (event?.keyCode == KeyEvent.KEYCODE_ENTER && event.action == KeyEvent.ACTION_DOWN)
            if (isGo) {
                btnPlay.performClick()
                true
            } else {
                false
            }
        }

        btnPaste.setOnClickListener {
            val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            val text = clipboard.primaryClip?.getItemAt(0)?.coerceToText(this)?.toString()?.trim()
            if (!text.isNullOrEmpty()) {
                etStreamUrl.setText(text)
                etStreamUrl.setSelection(text.length)
                btnPlay.requestFocus()
            } else {
                Toast.makeText(this, R.string.clipboard_empty, Toast.LENGTH_SHORT).show()
            }
        }

        btnClear.setOnClickListener {
            etStreamUrl.setText("")
            etStreamUrl.requestFocus()
        }

        cardDemoHls.setOnClickListener { openPlayer(DEMO_HLS_URL) }
        cardDemoDash.setOnClickListener { openPlayer(DEMO_DASH_URL) }

        lanPushServer = LanPushServer(port = 8080) { pushedUrl ->
            etStreamUrl.setText(pushedUrl)
            openPlayer(pushedUrl)
        }

        btnPlay.requestFocus()
    }

    override fun onStart() {
        super.onStart()
        val address = lanPushServer?.start()
        tvLanAddress.text = address ?: getString(R.string.lan_push_unavailable)
    }

    override fun onResume() {
        super.onResume()
        refreshRecentStreams()
    }

    override fun onStop() {
        lanPushServer?.stop()
        super.onStop()
    }

    private fun refreshRecentStreams() {
        val urls = StreamHistory.getAll(this)
        recentAdapter.submitList(urls)
        tvNoRecent.visibility = if (urls.isEmpty()) View.VISIBLE else View.GONE
    }

    private fun openPlayer(url: String) {
        StreamHistory.add(this, url)
        val intent = Intent(this, PlayerActivity::class.java).apply {
            putExtra(PlayerActivity.EXTRA_STREAM_URL, url)
        }
        startActivity(intent)
    }

    companion object {
        // Public unencrypted demo test streams for quick verification on Mi TV 5X
        private const val DEMO_HLS_URL = "https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8"
        private const val DEMO_DASH_URL = "https://dash.akamaized.net/akamai/bbb_30fps/bbb_30fps.mpd"
    }
}
