package com.jdx.videoplayer.data

import androidx.core.content.edit
import com.jdx.videoplayer.core.App
import org.json.JSONArray
import org.json.JSONObject

/**
 * Per-file playback bookmarks — exact position resumes, plus optional
 * named bookmarks within a file ("jump to scene X").
 *
 * Stored as a JSON-serialised list in SharedPreferences under
 * `bookmarks`. One entry per (uri, position) pair.
 */
object BookmarkManager {

    data class Bookmark(
        val uri: String,
        val title: String,
        val position: Long,    // seconds
        val label: String? = null,
        val createdAt: Long = System.currentTimeMillis()
    )

    private const val KEY = "bookmarks"

    fun all(): List<Bookmark> {
        val raw = App.prefs.getString(KEY, "[]") ?: "[]"
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                Bookmark(
                    uri = o.getString("uri"),
                    title = o.optString("title", ""),
                    position = o.optLong("position", 0L),
                    label = o.optString("label", null),
                    createdAt = o.optLong("createdAt", System.currentTimeMillis())
                )
            }
        } catch (_: Exception) { emptyList() }
    }

    /** Get the most-recent auto-bookmark (resume position) for a URI, or 0. */
    fun resumePosition(uri: String): Long {
        return all().filter { it.uri == uri && it.label == null }
            .maxByOrNull { it.createdAt }?.position ?: 0L
    }

    /** Save the current playback position for [uri] (auto-bookmark). */
    fun saveResume(uri: String, title: String, position: Long) {
        if (position < 5) return
        val list = all().filterNot { it.uri == uri && it.label == null }.toMutableList()
        list += Bookmark(uri = uri, title = title, position = position)
        save(list)
    }

    /** Add a named bookmark at the current position. */
    fun addNamed(uri: String, title: String, position: Long, label: String) {
        val list = all().toMutableList()
        list += Bookmark(uri = uri, title = title, position = position, label = label)
        save(list)
    }

    fun remove(b: Bookmark) {
        save(all().filterNot { it == b })
    }

    fun clear() { save(emptyList()) }

    private fun save(list: List<Bookmark>) {
        val arr = JSONArray()
        list.forEach { b ->
            arr.put(JSONObject().apply {
                put("uri", b.uri)
                put("title", b.title)
                put("position", b.position)
                if (b.label != null) put("label", b.label)
                put("createdAt", b.createdAt)
            })
        }
        App.prefs.edit { putString(KEY, arr.toString()) }
    }
}
