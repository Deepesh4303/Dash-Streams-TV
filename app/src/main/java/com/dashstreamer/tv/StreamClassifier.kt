package com.dashstreamer.tv

import android.net.Uri
import androidx.media3.common.MimeTypes

enum class StreamType(val label: String, val mimeType: String?) {
    HLS("HLS", MimeTypes.APPLICATION_M3U8),
    DASH("DASH", MimeTypes.APPLICATION_MPD),
    MP4("MP4", null)
}

object StreamClassifier {

    fun classify(rawUrl: String): StreamType {
        val path = try {
            Uri.parse(rawUrl).path?.lowercase().orEmpty()
        } catch (_: Exception) {
            rawUrl.substringBefore('?').substringBefore('#').lowercase()
        }

        return when {
            path.endsWith(".m3u8") || path.contains(".m3u8/") -> StreamType.HLS
            path.endsWith(".mpd") || path.contains(".mpd/") -> StreamType.DASH
            else -> StreamType.MP4
        }
    }

    fun isValidHttpUrl(rawUrl: String): Boolean {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return false
        return try {
            val uri = Uri.parse(trimmed)
            val scheme = uri.scheme?.lowercase()
            (scheme == "http" || scheme == "https") && !uri.host.isNullOrBlank()
        } catch (_: Exception) {
            false
        }
    }
}
