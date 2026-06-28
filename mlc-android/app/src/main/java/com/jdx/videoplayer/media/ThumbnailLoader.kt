package com.jdx.videoplayer.media

import kotlinx.coroutines.DelicateCoroutinesApi
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.launch

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.util.LruCache
import com.jdx.videoplayer.util.L
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * In-memory thumbnail cache backed by [LruCache] + a coroutine-based
 * [MediaMetadataRetriever] fetch.
 *
 * Maximum cache size is ~16 MB (about 64 256x256 ARGB_8888 bitmaps).
 *
 * Usage from an Activity/Fragment:
 *   ThumbnailLoader.load(path) { bmp -> imageView.setImageBitmap(bmp) }
 *
 * The callback fires on the main thread. If the path is invalid or
 * extraction fails, the callback fires with null and the caller is
 * expected to fall back to a placeholder.
 */
object ThumbnailLoader {

    private const val MAX_BYTES = 16 * 1024 * 1024
    private val cache = object : LruCache<String, Bitmap>(MAX_BYTES) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }
    private val inFlight = mutableMapOf<String, MutableList<(Bitmap?) -> Unit>>()
    private val lock = Any()

    /** Get a thumbnail for [path]. Always calls back on the main thread. */
    fun load(context: Context, path: String, callback: (Bitmap?) -> Unit) {
        cache.get(path)?.let { callback(it); return }
        synchronized(lock) {
            // Already fetching? Append to listeners.
            inFlight[path]?.let {
                it.add(callback); return
            }
            inFlight[path] = mutableListOf(callback)
        }

        kotlinx.coroutines.GlobalScope.launch(Dispatchers.Main) {
            val bmp = withContext(Dispatchers.IO) { extract(context, path) }
            if (bmp != null) cache.put(path, bmp)
            val listeners = synchronized(lock) {
                inFlight.remove(path)
            } ?: listOf(callback)
            listeners.forEach { it(bmp) }
        }
    }

    private fun extract(context: Context, path: String): Bitmap? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(path)
            retriever.getFrameAtTime(0, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?.let { full ->
                    // Downscale to 256x144 (16:9) to keep memory small.
                    val targetW = 256
                    val targetH = 144
                    val ratio = minOf(targetW.toFloat() / full.width,
                                       targetH.toFloat() / full.height)
                    val w = (full.width * ratio).toInt().coerceAtLeast(1)
                    val h = (full.height * ratio).toInt().coerceAtLeast(1)
                    Bitmap.createScaledBitmap(full, w, h, true).also { full.recycle() }
                }
        } catch (e: Exception) {
            L.w("ThumbnailLoader", "extract failed for $path", e)
            null
        } finally {
            try { retriever.release() } catch (_: Throwable) {}
        }
    }

    fun clear() = cache.evictAll()
}
