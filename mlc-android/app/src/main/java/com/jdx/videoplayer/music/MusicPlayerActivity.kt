package com.jdx.videoplayer.music

import android.os.Bundle
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.jdx.videoplayer.databinding.ActivityMusicBinding
import com.jdx.videoplayer.media.MediaFile
import com.jdx.videoplayer.media.MediaScanner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Music player activity. Lists all audio files discovered via
 * MediaStore.Audio, plays them via the same [MusicService].
 *
 * Uses MPV as the audio engine (no surface attached) — same JNI bridge
 * as video, just no SurfaceView.
 */
class MusicPlayerActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMusicBinding
    private val adapter = MusicAdapter { track -> playTrack(track) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setTheme(com.jdx.videoplayer.util.ThemeManager.themeResId())
        binding = ActivityMusicBinding.inflate(layoutInflater)
        setContentView(binding.root)
        setSupportActionBar(binding.toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.title = "Music"

        binding.recycler.layoutManager = LinearLayoutManager(this)
        binding.recycler.adapter = adapter

        loadTracks()

        binding.playPauseBtn.setOnClickListener {
            com.jdx.videoplayer.player.MPVLib.togglePause()
        }
        binding.nextBtn.setOnClickListener {
            com.jdx.videoplayer.player.MPVLib.command("playlist-next")
        }
        binding.prevBtn.setOnClickListener {
            com.jdx.videoplayer.player.MPVLib.command("playlist-prev")
        }
        binding.loopBtn.setOnClickListener {
            // Cycle: off → loop-file → loop-playlist → off
            com.jdx.videoplayer.player.MPVLib.command("cycle-values", "loop-playlist", "inf", "no")
            android.widget.Toast.makeText(this,
                "Loop: ${com.jdx.videoplayer.player.MPVLib.getString("loop-playlist")}",
                android.widget.Toast.LENGTH_SHORT).show()
        }
        binding.shuffleBtn.setOnClickListener {
            com.jdx.videoplayer.player.MPVLib.command("playlist-shuffle")
            android.widget.Toast.makeText(this, "Shuffled", android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    private fun loadTracks() {
        binding.loading.visibility = View.VISIBLE
        lifecycleScope.launch {
            val tracks = withContext(Dispatchers.IO) { scanAudio() }
            adapter.submit(tracks)
            binding.loading.visibility = View.GONE
            binding.emptyState.visibility = if (tracks.isEmpty()) View.VISIBLE else View.GONE
        }
    }

    private fun scanAudio(): List<MediaFile> {
        val cols = arrayOf(
            android.provider.MediaStore.Audio.Media._ID,
            android.provider.MediaStore.Audio.Media.DATA,
            android.provider.MediaStore.Audio.Media.TITLE,
            android.provider.MediaStore.Audio.Media.ARTIST,
            android.provider.MediaStore.Audio.Media.DURATION,
            android.provider.MediaStore.Audio.Media.SIZE,
            android.provider.MediaStore.Audio.Media.MIME_TYPE,
            android.provider.MediaStore.Audio.Media.DATE_MODIFIED
        )
        val results = ArrayList<MediaFile>()
        try {
            contentResolver.query(
                android.provider.MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                cols,
                "${android.provider.MediaStore.Audio.Media.IS_MUSIC} = 1",
                null,
                "${android.provider.MediaStore.Audio.Media.TITLE} ASC"
            )?.use { c ->
                while (c.moveToNext()) {
                    val data = c.getString(1) ?: continue
                    results += MediaFile(
                        path = data,
                        title = c.getString(2) ?: "",
                        duration = c.getLong(4),
                        size = c.getLong(5),
                        mimeType = c.getString(6) ?: "audio/*",
                        width = 0, height = 0,
                        lastModified = c.getLong(7) * 1000,
                        isVideo = false
                    )
                }
            }
        } catch (e: Exception) {
            com.jdx.videoplayer.util.L.e("Music", "scan failed", e)
        }
        return results
    }

    private fun playTrack(track: MediaFile) {
        // Start the music service for background play, then load the file.
        val intent = android.content.Intent(this, MusicService::class.java)
        startService(intent)
        com.jdx.videoplayer.player.MPVLib.loadFile(track.path)
        binding.nowPlayingText.text = track.displayName
    }

    override fun onSupportNavigateUp(): Boolean {
        onBackPressedDispatcher.onBackPressed(); return true
    }
}
