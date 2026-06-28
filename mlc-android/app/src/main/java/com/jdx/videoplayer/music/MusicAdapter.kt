package com.jdx.videoplayer.music

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.jdx.videoplayer.databinding.ItemMusicTrackBinding
import com.jdx.videoplayer.media.MediaFile
import com.jdx.videoplayer.util.Ui

class MusicAdapter(
    private val onClick: (MediaFile) -> Unit
) : ListAdapter<MediaFile, MusicAdapter.VH>(DIFF) {

    fun submit(items: List<MediaFile>) { submitList(items) }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val b = ItemMusicTrackBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return VH(b)
    }
    override fun onBindViewHolder(h: VH, pos: Int) = h.bind(getItem(pos))

    inner class VH(private val b: ItemMusicTrackBinding) : RecyclerView.ViewHolder(b.root) {
        fun bind(t: MediaFile) {
            b.title.text = t.displayName
            b.subtitle.text = Ui.formatTime(t.duration / 1000)
            b.root.setOnClickListener { onClick(t) }
        }
    }

    companion object {
        val DIFF = object : DiffUtil.ItemCallback<MediaFile>() {
            override fun areItemsTheSame(a: MediaFile, b: MediaFile) = a.path == b.path
            override fun areContentsTheSame(a: MediaFile, b: MediaFile) = a == b
        }
    }
}
