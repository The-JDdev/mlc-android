package com.jdx.videoplayer.core

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import com.jdx.videoplayer.player.LocalHttpProxy
import com.jdx.videoplayer.util.L
import java.io.File
import java.io.FileOutputStream

/**
 * Storage helpers — converting SAF content:// URIs into playable URLs
 * for MPV.
 *
 * Two strategies:
 *   1. If the URI is `file://`, `http://`, `https://`, or a `content://`
 *      URI backed by a real filesystem path, return the path/URL as-is.
 *   2. Otherwise, register the URI with [LocalHttpProxy] and return the
 *      resulting `http://127.0.0.1:<port>/<token>` URL. MPV streams via
 *      HTTP range requests — no full download needed, seeks work.
 *
 * The proxy is owned by [App] and lives for the app's lifetime.
 */
object Storage {

    private const val TAG = "Storage"

    @Volatile private var proxy: LocalHttpProxy? = null

    fun ensureProxy(context: Context): LocalHttpProxy {
        return proxy ?: synchronized(this) {
            proxy ?: LocalHttpProxy(context).also {
                it.start()
                proxy = it
            }
        }
    }

    /** Try to resolve a content/file URI to a path/URL mpv can open. */
    fun resolvePlayablePath(context: Context, uri: Uri): String? {
        when (uri.scheme?.lowercase()) {
            "file" -> return uri.path
            "http", "https", "rtmp", "rtsp", "udp", "rtp" -> return uri.toString()
            "content" -> {
                // Best case: the content URI is backed by a real file we can read directly.
                uri.path?.let { p ->
                    if (p.startsWith("/storage/") || p.startsWith("/sdcard/")) return p
                }
                // Otherwise stream through the local HTTP proxy.
                return try {
                    val p = ensureProxy(context)
                    val mimeType = context.contentResolver.getType(uri) ?: "video/*"
                    p.registerContent(uri, mimeType)
                } catch (e: Exception) {
                    L.e(TAG, "Proxy registration failed; falling back to cache copy", e)
                    copyToCache(context, uri)?.absolutePath
                }
            }
        }
        return null
    }

    fun displayName(context: Context, uri: Uri): String {
        if (uri.scheme == "content") {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { c ->
                    if (c.moveToFirst()) return c.getString(0) ?: uri.lastPathSegment ?: "Unknown"
                }
        }
        return uri.lastPathSegment ?: uri.toString()
    }

    private fun copyToCache(context: Context, uri: Uri): File? {
        return try {
            val name = displayName(context, uri).ifBlank { "playback.tmp" }
            val out = File(context.cacheDir, "play_${System.currentTimeMillis()}_$name")
            context.contentResolver.openInputStream(uri).use { input ->
                FileOutputStream(out).use { output -> input?.copyTo(output) }
            }
            out
        } catch (e: Exception) {
            Log.e(TAG, "copyToCache failed for $uri", e)
            null
        }
    }
}

/**
 * Lightweight recent-history manager. Stored as a single CSV string in
 * SharedPreferences — good enough for a few hundred entries; switch to
 * Room if we ever need to query by tag/last-played-position.
 */
object RecentItems {

    private const val KEY = "recent_items"
    private const val MAX = 50

    data class Item(val uri: String, val title: String, val position: Long)

    fun load(): List<Item> {
        val raw = App.prefs.getString(KEY, "").orEmpty()
        if (raw.isBlank()) return emptyList()
        return raw.split('\n').mapNotNull { line ->
            val parts = line.split("\u0001", limit = 3)
            if (parts.size == 3) Item(parts[0], parts[1], parts[2].toLongOrNull() ?: 0L) else null
        }
    }

    fun add(item: Item) {
        val list = load().filterNot { it.uri == item.uri }.toMutableList()
        list.add(0, item)
        if (list.size > MAX) list.subList(MAX, list.size).clear()
        save(list)
    }

    fun clear() = save(emptyList())

    fun savePosition(uri: String, position: Long) {
        val list = load().map { if (it.uri == uri) it.copy(position = position) else it }
        save(list)
    }

    private fun save(list: List<Item>) {
        App.prefs.edit().putString(KEY,
            list.joinToString("\n") { "${it.uri}\u0001${it.title}\u0001${it.position}" }
        ).apply()
    }
}
