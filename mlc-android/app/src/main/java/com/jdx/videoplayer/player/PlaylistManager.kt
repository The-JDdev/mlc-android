package com.jdx.videoplayer.player

import android.net.Uri
import android.util.Log
import androidx.core.content.edit
import com.jdx.videoplayer.core.App

/**
 * Playlist queue. Holds the list of files queued for sequential
 * playback by [com.jdx.videoplayer.ui.PlayerActivity]. Persisted in
 * SharedPreferences as a CSV so it survives process death.
 *
 * Driven by MPV's built-in playlist commands (`playlist-next`,
 * `playlist-prev`, `playlist-pos`). We mirror the queue here for UI.
 */
object PlaylistManager {

    private const val KEY = "playlist_queue"
    private const val KEY_POS = "playlist_pos"

    data class Entry(val uri: String, val title: String)

    fun load(): List<Entry> {
        val raw = App.prefs.getString(KEY, "").orEmpty()
        if (raw.isBlank()) return emptyList()
        return raw.split('\n').mapNotNull { line ->
            val parts = line.split("\u0001", limit = 2)
            if (parts.size == 2) Entry(parts[0], parts[1]) else null
        }
    }

    fun save(entries: List<Entry>) {
        App.prefs.edit {
            putString(KEY, entries.joinToString("\n") { "${it.uri}\u0001${it.title}" })
        }
    }

    fun setQueue(uris: List<Pair<Uri, String>>) {
        save(uris.map { Entry(it.first.toString(), it.second) })
        App.prefs.edit { putInt(KEY_POS, 0) }
    }

    fun append(entry: Entry) {
        val list = load().toMutableList()
        list.add(entry)
        save(list)
    }

    fun clear() {
        App.prefs.edit { remove(KEY); remove(KEY_POS) }
    }

    fun setIndex(i: Int) {
        App.prefs.edit { putInt(KEY_POS, i) }
    }

    fun currentIndex(): Int = App.prefs.getInt(KEY_POS, 0)
}
