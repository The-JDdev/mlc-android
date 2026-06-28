package com.jdx.videoplayer.ui

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import android.view.View
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.GridLayoutManager
import com.jdx.videoplayer.R
import com.jdx.videoplayer.databinding.ActivityFileBrowserBinding
import com.jdx.videoplayer.media.MediaFile
import com.jdx.videoplayer.media.MediaScanner
import com.jdx.videoplayer.util.L
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * File browser / video library. Shows all videos discovered via
 * MediaStore in a grid. Sort options (name / size / date / folder)
 * available in the toolbar.
 *
 * Mirrors the design of the decompiled `ActivityMediaList` /
 * `MediaListFragment` classes.
 */
class FileBrowserActivity : AppCompatActivity() {

    private lateinit var binding: ActivityFileBrowserBinding
    private val videoAdapter = VideoGridAdapter { file -> playFile(file) }
    private var allFiles: List<MediaFile> = emptyList()
    private var sortMode: SortMode = SortMode.DATE_DESC

    enum class SortMode(val label: String) {
        NAME_ASC("Name (A→Z)"),
        NAME_DESC("Name (Z→A)"),
        SIZE_DESC("Largest first"),
        DATE_DESC("Newest first"),
        FOLDER("By folder")
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setTheme(com.jdx.videoplayer.util.ThemeManager.themeResId())
        binding = ActivityFileBrowserBinding.inflate(layoutInflater)
        setContentView(binding.root)
        setSupportActionBar(binding.toolbar)
        supportActionBar?.apply {
            setDisplayHomeAsUpEnabled(true)
            title = getString(R.string.library_title)
        }

        binding.videoGrid.layoutManager = GridLayoutManager(this, 3)
        binding.videoGrid.adapter = videoAdapter

        binding.swipeRefresh.setOnRefreshListener { reload() }
        reload()
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.browser, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean = when (item.itemId) {
        R.id.action_refresh -> { reload(); true }
        R.id.action_sort    -> { showSortMenu(); true }
        R.id.action_open_url -> { showUrlDialog(); true }
        android.R.id.home   -> { finish(); true }
        else -> super.onOptionsItemSelected(item)
    }

    private fun showSortMenu() {
        val modes = SortMode.entries.map { it.label }.toTypedArray()
        val currentIdx = SortMode.entries.indexOf(sortMode)
        AlertDialog.Builder(this)
            .setTitle("Sort by")
            .setSingleChoiceItems(modes, currentIdx) { dialog, which ->
                sortMode = SortMode.entries[which]
                applySort()
                dialog.dismiss()
            }
            .show()
    }

    private fun showUrlDialog() {
        val input = android.widget.EditText(this).apply {
            inputType = android.text.InputType.TYPE_TEXT_VARIATION_URI
            hint = "http:// or https:// or rtsp://"
        }
        AlertDialog.Builder(this)
            .setTitle("Open network stream")
            .setView(input)
            .setPositiveButton("Open") { _, _ ->
                val url = input.text.toString().trim()
                if (url.isNotBlank()) {
                    startActivity(PlayerActivity.launchIntent(this, Uri.parse(url)))
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun reload() {
        binding.swipeRefresh.isRefreshing = true
        lifecycleScope.launch {
            allFiles = withContext(Dispatchers.IO) {
                MediaScanner.scanVideos(this@FileBrowserActivity, maxAgeMs = 0)
            }
            applySort()
            binding.swipeRefresh.isRefreshing = false
        }
    }

    private fun applySort() {
        val sorted = when (sortMode) {
            SortMode.NAME_ASC   -> allFiles.sortedBy { it.displayName.lowercase() }
            SortMode.NAME_DESC  -> allFiles.sortedByDescending { it.displayName.lowercase() }
            SortMode.SIZE_DESC  -> allFiles.sortedByDescending { it.size }
            SortMode.DATE_DESC  -> allFiles.sortedByDescending { it.lastModified }
            SortMode.FOLDER     -> allFiles.sortedBy { it.parentName.lowercase() }
        }
        videoAdapter.submit(sorted)
        binding.emptyState.visibility =
            if (sorted.isEmpty()) View.VISIBLE else View.GONE
    }

    private fun playFile(file: MediaFile) {
        L.d(TAG, "play: ${file.path}")
        startActivity(PlayerActivity.launchIntent(this, file.uri))
    }

    companion object { private const val TAG = "FileBrowserActivity" }
}
