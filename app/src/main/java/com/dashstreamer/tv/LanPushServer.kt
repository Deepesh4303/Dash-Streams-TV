package com.dashstreamer.tv

import android.os.Handler
import android.os.Looper
import java.io.BufferedInputStream
import java.io.OutputStream
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Lightweight foreground-only HTTP server so you can paste a long .m3u8 / .mpd URL
 * from a phone or PC on the same Wi-Fi network instead of typing it with a TV remote.
 */
class LanPushServer(
    private val port: Int = 8080,
    private val onUrlReceived: (String) -> Unit
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val running = AtomicBoolean(false)
    private var serverSocket: ServerSocket? = null
    private var acceptThread: Thread? = null

    fun start(): String? {
        if (running.get()) return getDisplayAddress()
        val ip = getLocalIpv4Address() ?: return null

        return try {
            val socket = ServerSocket(port)
            socket.reuseAddress = true
            serverSocket = socket
            running.set(true)

            acceptThread = Thread({
                while (running.get()) {
                    try {
                        val client = socket.accept()
                        handleClient(client)
                    } catch (_: Exception) {
                        if (!running.get()) break
                    }
                }
            }, "LanPushServer").apply {
                isDaemon = true
                start()
            }
            "http://$ip:$port"
        } catch (_: Exception) {
            stop()
            null
        }
    }

    fun stop() {
        running.set(false)
        try {
            serverSocket?.close()
        } catch (_: Exception) {
        }
        serverSocket = null
        acceptThread = null
    }

    fun getDisplayAddress(): String? {
        val ip = getLocalIpv4Address() ?: return null
        return "http://$ip:$port"
    }

    private fun handleClient(client: Socket) {
        client.use { socket ->
            socket.soTimeout = 4000
            val input = BufferedInputStream(socket.getInputStream())
            val output = socket.getOutputStream()

            val headerBytes = readUntilHeaderEnd(input) ?: return
            val headerText = String(headerBytes, StandardCharsets.US_ASCII)
            val lines = headerText.split("\r\n")
            val requestLine = lines.firstOrNull().orEmpty()
            val parts = requestLine.split(" ")
            if (parts.size < 2) return

            val method = parts[0].uppercase()
            val path = parts[1].substringBefore('?')

            if (method == "GET" && (path == "/" || path == "/index.html")) {
                writeHtml(output, 200, buildFormPage(status = null))
                return
            }

            if (method == "POST" && path == "/play") {
                val contentLength = lines
                    .firstOrNull { it.startsWith("Content-Length:", ignoreCase = true) }
                    ?.substringAfter(':')
                    ?.trim()
                    ?.toIntOrNull()
                    ?.coerceIn(0, MAX_BODY_BYTES) ?: 0

                val body = ByteArray(contentLength)
                var read = 0
                while (read < contentLength) {
                    val count = input.read(body, read, contentLength - read)
                    if (count == -1) break
                    read += count
                }

                val bodyText = String(body, 0, read, StandardCharsets.UTF_8)
                val url = parseFormField(bodyText, "url")?.trim().orEmpty()

                if (StreamClassifier.isValidHttpUrl(url)) {
                    writeHtml(output, 200, buildFormPage("Sent to TV! Check your screen."))
                    mainHandler.post { onUrlReceived(url) }
                } else {
                    writeHtml(
                        output,
                        400,
                        buildFormPage("Invalid URL. Please enter a valid http:// or https:// stream URL.")
                    )
                }
                return
            }

            writeHtml(output, 404, "<html><body>Not found</body></html>")
        }
    }

    private fun readUntilHeaderEnd(input: BufferedInputStream): ByteArray? {
        val buffer = ArrayList<Byte>(512)
        var state = 0
        while (buffer.size < MAX_HEADER_BYTES) {
            val b = input.read()
            if (b == -1) return null
            buffer.add(b.toByte())
            state = when (state) {
                0 -> if (b == '\r'.code) 1 else 0
                1 -> if (b == '\n'.code) 2 else if (b == '\r'.code) 1 else 0
                2 -> if (b == '\r'.code) 3 else 0
                3 -> if (b == '\n'.code) return buffer.toByteArray() else 0
                else -> 0
            }
        }
        return null
    }

    private fun parseFormField(formBody: String, key: String): String? {
        for (pair in formBody.split('&')) {
            val k = pair.substringBefore('=')
            if (k == key) {
                val rawValue = pair.substringAfter('=', "")
                return URLDecoder.decode(rawValue, "UTF-8")
            }
        }
        return null
    }

    private fun writeHtml(output: OutputStream, statusCode: Int, html: String) {
        val bodyBytes = html.toByteArray(StandardCharsets.UTF_8)
        val reason = when (statusCode) {
            200 -> "OK"
            400 -> "Bad Request"
            else -> "Not Found"
        }
        val headers = buildString {
            append("HTTP/1.1 $statusCode $reason\r\n")
            append("Content-Type: text/html; charset=utf-8\r\n")
            append("Content-Length: ${bodyBytes.size}\r\n")
            append("Connection: close\r\n\r\n")
        }
        output.write(headers.toByteArray(StandardCharsets.US_ASCII))
        output.write(bodyBytes)
        output.flush()
    }

    private fun buildFormPage(status: String?): String {
        val statusBlock = if (status != null) {
            "<p class=\"status\">${escapeHtml(status)}</p>"
        } else {
            ""
        }
        return """
            <!doctype html>
            <html lang="en">
            <head>
              <meta charset="utf-8">
              <meta name="viewport" content="width=device-width,initial-scale=1">
              <title>Dash Streamer TV</title>
              <style>
                body { font-family: system-ui, sans-serif; background:#0b0f17; color:#f8fafc; margin:0; padding:24px; }
                .card { max-width:520px; margin:24px auto; background:#151c28; border:1px solid #2c3950; border-radius:14px; padding:24px; }
                h1 { margin:0 0 8px; font-size:22px; color:#38bdf8; }
                p { color:#94a3b8; font-size:14px; margin:0 0 18px; }
                input { width:100%; box-sizing:border-box; padding:14px; border-radius:10px; border:1px solid #2c3950; background:#0b0f17; color:#f8fafc; font-size:15px; }
                button { margin-top:14px; width:100%; padding:14px; border:none; border-radius:10px; background:#0284c7; color:#fff; font-size:16px; font-weight:600; cursor:pointer; }
                .status { color:#7dd3fc; font-weight:600; margin-top:14px; margin-bottom:0; }
              </style>
            </head>
            <body>
              <div class="card">
                <h1>Dash Streamer TV</h1>
                <p>Paste an authorized HLS (.m3u8), MPEG-DASH (.mpd), or MP4 URL to play it on your Mi TV 5X.</p>
                <form method="POST" action="/play">
                  <input type="url" name="url" placeholder="https://example.com/stream/index.m3u8" required autofocus>
                  <button type="submit">Play on TV</button>
                </form>
                $statusBlock
              </div>
            </body>
            </html>
        """.trimIndent()
    }

    private fun escapeHtml(text: String): String =
        text.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")

    private fun getLocalIpv4Address(): String? {
        return try {
            val interfaces = NetworkInterface.getNetworkInterfaces() ?: return null
            for (nif in interfaces) {
                if (!nif.isUp || nif.isLoopback) continue
                for (addr in nif.inetAddresses) {
                    if (!addr.isLoopbackAddress && addr is Inet4Address) {
                        val host = addr.hostAddress
                        if (!host.isNullOrBlank()) return host
                    }
                }
            }
            null
        } catch (_: Exception) {
            null
        }
    }

    companion object {
        private const val MAX_HEADER_BYTES = 8192
        private const val MAX_BODY_BYTES = 8192
    }
}
