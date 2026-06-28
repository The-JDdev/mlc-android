package com.jdx.videoplayer.tv

import android.content.Intent
import android.os.Bundle
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.leanback.app.BrowseSupportFragment
import androidx.leanback.widget.ArrayObjectAdapter
import androidx.leanback.widget.HeaderItem
import androidx.leanback.widget.ListRow
import androidx.leanback.widget.ListRowPresenter
import androidx.leanback.widget.OnItemViewClickedListener
import androidx.leanback.widget.Presenter
import androidx.leanback.widget.Row
import androidx.leanback.widget.RowPresenter
import com.jdx.videoplayer.media.MediaFile
import com.jdx.videoplayer.media.MediaScanner
import com.jdx.videoplayer.util.L

/**
 * Android TV launcher activity. Uses Leanback BrowseSupportFragment to
 * show a grid of videos grouped by folder — D-pad navigable for remote
 * control use.
 *
 * Declared in the manifest with LEANBACK_LAUNCHER intent-filter so it
 * appears as the home-screen entry point on TV devices.
 */
class TVMainActivity : FragmentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) {
            supportFragmentManager.beginTransaction()
                .replace(android.R.id.content, TVBrowseFragment())
                .commit()
        }
    }

    class TVBrowseFragment : BrowseSupportFragment() {

        private val rowsAdapter = ArrayObjectAdapter(ListRowPresenter())

        override fun onActivityCreated(savedInstanceState: Bundle?) {
            super.onActivityCreated(savedInstanceState)
            title = "MLC Player"
            headersState = HEADERS_ENABLED
            adapter = rowsAdapter

            Thread {
                val videos = MediaScanner.scanVideos(requireContext(), maxAgeMs = 0)
                val byFolder = MediaScanner.groupByFolder(videos)
                activity?.runOnUiThread { populateRows(byFolder) }
            }.start()

            onItemViewClickedListener = OnItemViewClickedListener { _, item, _, _ ->
                (item as? MediaFile)?.let { mf ->
                    startActivity(Intent(requireContext(), TVPlayerActivity::class.java).apply {
                        setDataAndType(mf.uri, "video/*")
                    })
                }
            }
        }

        private fun populateRows(byFolder: Map<String, List<MediaFile>>) {
            rowsAdapter.clear()
            byFolder.forEach { (folder, files) ->
                val rowAdapter = ArrayObjectAdapter(MediaPresenter())
                files.forEach { rowAdapter.add(it) }
                rowsAdapter.add(ListRow(HeaderItem(folder), rowAdapter))
            }
        }
    }

    /** Minimal presenter that renders a MediaFile as a card with title. */
    private class MediaPresenter : Presenter() {
        override fun onCreateViewHolder(parent: ViewGroup): androidx.leanback.widget.Presenter.ViewHolder {
            val tv = android.widget.TextView(parent.context).apply {
                width = 320
                height = 180
                setTextColor(android.graphics.Color.WHITE)
                setBackgroundColor(0xFF1E88E5.toInt())
                setPadding(16, 16, 16, 16)
                maxLines = 3
            }
            return ViewHolder(tv)
        }
        override fun onBindViewHolder(vh: ViewHolder, item: Any) {
            (vh.view as android.widget.TextView).text = (item as MediaFile).displayName
        }
        override fun onUnbindViewHolder(vh: ViewHolder) {}
    }
}
