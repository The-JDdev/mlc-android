package com.jdx.videoplayer.media

import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import android.util.Log
import com.jdx.videoplayer.util.L
import java.io.File
import java.io.Serializable

/**
 * A single media file (video or audio) discovered via MediaStore or by
 * walking the filesystem. Mirrors the design of the decompiled
 * `com.jdx.media.directory.MediaFile` class but in idiomatic Kotlin.
 */
data class MediaFile(
    val path: String,
    val title: String,
    val duration: Long,
    val size: Long,
    val mimeType: String,
    val width: Int,
    val height: Int,
    val lastModified: Long,
    val isVideo: Boolean = true
) : Serializable {

    /** The display name shown in lists. Falls back to filename if title is blank. */
    val displayName: String
        get() = title.ifBlank { path.substringAfterLast('/').substringAfterLast('%') }

    /** Directory this file lives in (display-friendly). */
    val parentName: String
        get() = File(path).parentFile?.name ?: "Unknown"

    /** File extension (no leading dot). */
    val extension: String
        get() = path.substringAfterLast('.', "").lowercase()

    val uri: Uri
        get() = if (path.startsWith("/")) Uri.fromFile(File(path))
                else Uri.parse(path)

    companion object {
        private const val serialVersionUID = 1L
    }
}

/**
 * Media discovery. Queries MediaStore for video files (API 24+) and
 * exposes them as a list of [MediaFile]. Cached for the session.
 *
 * Also provides folder enumeration for the FileBrowserActivity —
 * returns MediaFiles grouped by parent directory.
 */
object MediaScanner {

    private const val TAG = "MediaScanner"

    @Volatile private var cache: List<MediaFile>? = null
    @Volatile private var lastScanAt: Long = 0

    /** Hard-coded set of supported video extensions (matches decompiled MediaExtensions). */
    val VIDEO_EXTENSIONS = setOf(
        "mp4", "mkv", "avi", "mov", "flv", "wmv", "webm", "3gp", "3g2", "m4v",
        "mpg", "mpeg", "ts", "m2ts", "mts", "vob", "ogv", "rm", "rmvb",
        "asf", "f4v", "m2v", "m4p", "divx", "xvid"
    )

    val AUDIO_EXTENSIONS = setOf(
        "mp3", "aac", "flac", "ogg", "wav", "m4a", "wma", "opus", "amr"
    )

    /** Scan MediaStore for video files. Returns cached list if scanned within [maxAgeMs]. */
    fun scanVideos(context: Context, maxAgeMs: Long = 60_000): List<MediaFile> {
        cache?.let { cached ->
            if (System.currentTimeMillis() - lastScanAt < maxAgeMs) return cached
        }
        val results = ArrayList<MediaFile>()
        val collection = if (android.os.Build.VERSION.SDK_INT >= 29) {
            MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        }
        val projection = arrayOf(
            MediaStore.Video.Media._ID,
            MediaStore.Video.Media.DATA,
            MediaStore.Video.Media.DISPLAY_NAME,
            MediaStore.Video.Media.TITLE,
            MediaStore.Video.Media.DURATION,
            MediaStore.Video.Media.SIZE,
            MediaStore.Video.Media.MIME_TYPE,
            MediaStore.Video.Media.WIDTH,
            MediaStore.Video.Media.HEIGHT,
            MediaStore.Video.Media.DATE_MODIFIED
        )
        try {
            context.contentResolver.query(collection, projection, null, null,
                "${MediaStore.Video.Media.DATE_MODIFIED} DESC")?.use { c ->
                val idCol = c.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
                val dataCol = c.getColumnIndexOrThrow(MediaStore.Video.Media.DATA)
                val nameCol = c.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
                val titleCol = c.getColumnIndexOrThrow(MediaStore.Video.Media.TITLE)
                val durCol = c.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
                val sizeCol = c.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE)
                val mimeCol = c.getColumnIndexOrThrow(MediaStore.Video.Media.MIME_TYPE)
                val wCol = c.getColumnIndexOrThrow(MediaStore.Video.Media.WIDTH)
                val hCol = c.getColumnIndexOrThrow(MediaStore.Video.Media.HEIGHT)
                val modCol = c.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_MODIFIED)

                while (c.moveToNext()) {
                    val data = c.getString(dataCol) ?: continue
                    val id = c.getLong(idCol)
                    val uri = Uri.withAppendedPath(collection, id.toString())
                    val path = if (data.isNotBlank()) data else uri.toString()
                    results += MediaFile(
                        path = path,
                        title = c.getString(titleCol)?.ifBlank { c.getString(nameCol) ?: "" } ?: "",
                        duration = c.getLong(durCol),
                        size = c.getLong(sizeCol),
                        mimeType = c.getString(mimeCol) ?: "video/*",
                        width = c.getInt(wCol),
                        height = c.getInt(hCol),
                        lastModified = c.getLong(modCol) * 1000,
                        isVideo = true
                    )
                }
            }
        } catch (e: SecurityException) {
            L.w(TAG, "MediaStore access denied", e)
        } catch (e: Exception) {
            L.e(TAG, "MediaStore query failed", e)
        }

        cache = results
        lastScanAt = System.currentTimeMillis()
        L.i(TAG, "Scanned ${results.size} videos")
        return results
    }

    /** Group videos by their parent directory for the folder browser. */
    fun groupByFolder(files: List<MediaFile>): Map<String, List<MediaFile>> {
        return files.groupBy { it.parentName }
            .toList()
            .sortedBy { it.first.lowercase() }
            .toMap()
    }

    /** Force a fresh scan on next call. */
    fun invalidate() { cache = null }

    /** Walk a directory tree manually (used for SAF / USB OTG roots). */
    fun walkDirectory(root: File, maxDepth: Int = 5): List<MediaFile> {
        if (!root.exists() || !root.isDirectory) return emptyList()
        val out = ArrayList<MediaFile>()
        fun walk(dir: File, depth: Int) {
            if (depth > maxDepth) return
            dir.listFiles()?.forEach { f ->
                if (f.isDirectory) walk(f, depth + 1)
                else if (f.extension.lowercase() in VIDEO_EXTENSIONS) {
                    out += MediaFile(
                        path = f.absolutePath,
                        title = f.nameWithoutExtension,
                        duration = 0,
                        size = f.length(),
                        mimeType = "video/${f.extension}",
                        width = 0, height = 0,
                        lastModified = f.lastModified(),
                        isVideo = true
                    )
                }
            }
        }
        walk(root, 0)
        return out
    }
}
