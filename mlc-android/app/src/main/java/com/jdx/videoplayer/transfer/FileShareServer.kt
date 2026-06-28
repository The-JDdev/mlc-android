package com.jdx.videoplayer.transfer

import android.content.Context
import android.net.wifi.WifiManager
import android.util.Log
import com.jdx.videoplayer.util.L
import fi.iki.elonen.NanoHTTPD
import java.io.File
import java.io.FileInputStream
import java.net.InetAddress
import java.net.NetworkInterface

/**
 * HTTP file server for MX Transfer-style wireless sharing.
 *
 * Starts a NanoHTTPD server on port 8765 that exposes a directory of
 * files. Other devices on the same Wi-Fi can browse to
 *   http://<this-device-ip>:8765/
 * and download files via a browser.
 *
 * For two-way transfer (push files to other devices) we'd implement an
 * HTTP client + manual mDNS discovery — left as a TODO for v2.
 */
class FileShareServer(
    private val context: Context,
    private val port: Int = 8765
) : NanoHTTPD(port) {

    private val shareDir: File by lazy {
        File(context.getExternalFilesDir(null), "shared").apply { mkdirs() }
    }

    override fun start() {
        try {
            start(SOCKET_READ_TIMEOUT, )
            L.i(TAG, "Share server started on port $port — http://${localIpAddress()}:$port/")
        } catch (e: Exception) {
            L.e(TAG, "Failed to start server", e)
        }
    }

    fun shareFile(file: File) {
        // Symlink or copy to shareDir.
        val target = File(shareDir, file.name)
        if (!target.exists()) {
            file.copyTo(target, overwrite = false)
        }
    }

    override fun serve(session: IHTTPSession): Response {
        val uri = session.uri.trimStart('/')
        return when {
            uri.isEmpty() || uri == "index.html" -> serveIndex()
            else -> serveFile(uri)
        }
    }

    private fun serveIndex(): Response {
        val files = shareDir.listFiles()?.sortedBy { it.name } ?: emptyList()
        val html = buildString {
            append("<!DOCTYPE html><html><head><meta charset='utf-8'>")
            append("<title>MLC Transfer</title>")
            append("<style>body{font-family:sans-serif;max-width:600px;margin:2em auto;padding:1em}")
            append("a{display:block;padding:10px;border-bottom:1px solid #eee;text-decoration:none;color:#1565C0}")
            append("a:hover{background:#f5f5f5}</style></head><body>")
            append("<h1>MLC Transfer</h1>")
            if (files.isEmpty()) {
                append("<p>No files shared yet.</p>")
            } else {
                files.forEach { f ->
                    val size = formatSize(f.length())
                    append("<a href='/${f.name}'>${f.name} ($size)</a>")
                }
            }
            append("</body></html>")
        }
        return newFixedLengthResponse(Response.Status.OK, "text/html", html)
    }

    private fun serveFile(name: String): Response {
        val file = File(shareDir, name)
        if (!file.exists() || !file.isFile) {
            return newFixedLengthResponse(Response.Status.NOT_FOUND, "text/plain", "Not found")
        }
        val fis = FileInputStream(file)
        val mime = getMimeTypeForFile(name)
        val response = newChunkedResponse(Response.Status.OK, mime, fis)
        response.addHeader("Content-Length", file.length().toString())
        response.addHeader("Content-Disposition", "attachment; filename=\"$name\"")
        return response
    }

    private fun formatSize(bytes: Long): String = when {
        bytes < 1024 -> "$bytes B"
        bytes < 1024 * 1024 -> "${bytes / 1024} KB"
        bytes < 1024L * 1024 * 1024 -> "${bytes / (1024 * 1024)} MB"
        else -> "%.2f GB".format(bytes / (1024.0 * 1024 * 1024))
    }

    companion object {
        private const val TAG = "FileShareServer"

        /** Get the device's LAN IPv4 address (or null if not on Wi-Fi). */
        fun localIpAddress(): String? {
            try {
                val interfaces = NetworkInterface.getNetworkInterfaces() ?: return null
                for (intf in interfaces) {
                    if (!intf.isUp || intf.isLoopback) continue
                    if (!intf.displayName.contains("wlan", ignoreCase = true)) continue
                    for (addr in intf.inetAddresses) {
                        if (!addr.isLoopbackAddress && addr is InetAddress &&
                            addr.hostAddress?.contains(':') == false) {
                            return addr.hostAddress
                        }
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to get local IP", e)
            }
            return null
        }
    }
}
