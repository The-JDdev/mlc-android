package com.jdx.videoplayer.player

import android.content.Context
import android.net.Uri
import com.jdx.videoplayer.util.L
import fi.iki.elonen.NanoHTTPD
import java.io.InputStream
import java.util.concurrent.ConcurrentHashMap

/**
 * Local HTTP proxy that streams Android content:// URIs and remote SMB
 * files to MPV without forcing a full download to cache first.
 *
 * MPV supports HTTP range requests natively, so we expose a tiny HTTP
 * server on localhost that:
 *   1. Accepts requests like `http://127.0.0.1:8765/<token>`
 *   2. Looks up the original [Uri] for that token
 *   3. Opens a content:// stream (or SMB stream) with optional byte
 *      range and forwards it back to MPV.
 *
 * This means MPV can seek freely in any SAF/SMB-backed video without
 * downloading the whole file first.
 */
class LocalHttpProxy(
    private val context: Context,
    port: Int = 8765
) : NanoHTTPD("127.0.0.1", port) {

    private val sources = ConcurrentHashMap<String, Source>()

    sealed class Source {
        data class Content(val uri: Uri, val mimeType: String, val size: Long) : Source()
        data class Smb(val streamProvider: () -> InputStream?, val size: Long) : Source()
    }

    fun registerContent(uri: Uri, mimeType: String = "video/*", size: Long = -1L): String {
        val token = "content-${System.nanoTime()}-${uri.hashCode()}"
        sources[token] = Source.Content(uri, mimeType, size)
        return urlFor(token)
    }

    fun registerSmb(provider: () -> InputStream?, size: Long = -1L): String {
        val token = "smb-${System.nanoTime()}"
        sources[token] = Source.Smb(provider, size)
        return urlFor(token)
    }

    fun unregister(token: String) {
        sources.remove(token.substringAfterLast('/'))
    }

    fun urlFor(token: String): String = "http://127.0.0.1:$listeningPort/$token"

    override fun serve(session: IHTTPSession): Response {
        val token = session.uri.trimStart('/')
        val src = sources[token] ?: return newFixedLengthResponse(
            Response.Status.NOT_FOUND, "text/plain", "Unknown token"
        )
        val range = session.headers["range"]
        return when (src) {
            is Source.Content -> serveContent(src, range)
            is Source.Smb     -> serveSmb(src, range)
        }
    }

    private fun serveContent(src: Source.Content, range: String?): Response {
        val totalSize = if (src.size > 0) src.size else {
            // Best-effort size lookup via ContentResolver
            try {
                context.contentResolver.openAssetFileDescriptor(src.uri, "r")?.use { it.length }
            } catch (e: Exception) { -1L } ?: -1L
        }
        return try {
            val (start, end) = parseRange(range, totalSize)
            val input = context.contentResolver.openInputStream(src.uri) ?: return notFound()
            // Skip to start (content:// doesn't always support range; we skip)
            var skipped = 0L
            while (skipped < start) {
                val s = input.skip(start - skipped)
                if (s <= 0) break
                skipped += s
            }
            val length = end - start + 1
            val resp = newChunkedResponse(Response.Status.PARTIAL_CONTENT, src.mimeType, input)
            resp.addHeader("Content-Length", length.toString())
            resp.addHeader("Content-Range", "bytes $start-$end/$totalSize")
            resp.addHeader("Accept-Ranges", "bytes")
            L.i(TAG, TAG)
            resp
        } catch (e: Exception) {
            L.e(TAG, "serveContent failed", e)
            newFixedLengthResponse(Response.Status.INTERNAL_ERROR, "text/plain", "I/O error")
        }
    }

    private fun serveSmb(src: Source.Smb, range: String?): Response {
        val (start, end) = parseRange(range, src.size)
        val input = src.streamProvider() ?: return notFound()
        var skipped = 0L
        while (skipped < start) {
            val s = input.skip(start - skipped)
            if (s <= 0) break
            skipped += s
        }
        val length = end - start + 1
        val resp = newChunkedResponse(Response.Status.PARTIAL_CONTENT, "video/*", input)
        resp.addHeader("Content-Length", length.toString())
        resp.addHeader("Content-Range", "bytes $start-$end/${src.size}")
        resp.addHeader("Accept-Ranges", "bytes")
        return resp
    }

    private fun parseRange(range: String?, totalSize: Long): Pair<Long, Long> {
        if (range == null || !range.startsWith("bytes=")) {
            return 0L to (if (totalSize > 0) totalSize - 1 else Long.MAX_VALUE - 1)
        }
        val spec = range.removePrefix("bytes=").substringBefore(",")
        val parts = spec.split("-", limit = 2)
        val start = parts[0].toLongOrNull() ?: 0L
        val end = parts.getOrNull(1)?.toLongOrNull() ?: (if (totalSize > 0) totalSize - 1 else Long.MAX_VALUE - 1)
        return start to end
    }

    private fun notFound() =
        newFixedLengthResponse(Response.Status.NOT_FOUND, "text/plain", "Not found")

    companion object {
        private const val TAG = "LocalHttpProxy"
    }
}
