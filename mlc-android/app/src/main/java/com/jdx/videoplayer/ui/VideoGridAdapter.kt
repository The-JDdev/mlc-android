package com.jdx.videoplayer.ui

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.jdx.videoplayer.databinding.ItemVideoGridBinding
import com.jdx.videoplayer.media.MediaFile
import com.jdx.videoplayer.media.ThumbnailLoader
import com.jdx.videoplayer.util.Ui

/**
 * Grid adapter for [FileBrowserActivity] — shows each video with a
 * real thumbnail (via [ThumbnailLoader]), title, duration and folder.
 */
class VideoGridAdapter(
    private val onClick: (MediaFile) -> Unit
) : ListAdapter<MediaFile, VideoGridAdapter.VH>(DIFF) {

    fun submit(items: List<MediaFile>) { submitList(items) }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val binding = ItemVideoGridBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return VH(binding)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        holder.bind(getItem(position))
    }

    override fun onViewRecycled(holder: VH) {
        holder.recycle()
        super.onViewRecycled(holder)
    }

    inner class VH(private val binding: ItemVideoGridBinding) :
        RecyclerView.ViewHolder(binding.root) {

        private var currentPath: String? = null

        fun bind(item: MediaFile) {
            currentPath = item.path
            binding.titleText.text = item.displayName
            binding.subtitleText.text = buildString {
                append(Ui.formatTime(item.duration / 1000))
                if (item.width > 0 && item.height > 0) {
                    append(" • ${item.width}x${item.height}")
                }
                append(" • ${item.parentName}")
            }
            // Reset to placeholder while loading
            binding.thumbnail.setImageResource(android.R.drawable.ic_media_play)
            binding.thumbnail.alpha = 0.4f
            // Fetch real thumbnail
            ThumbnailLoader.load(itemView.context, item.path) { bmp ->
                if (bmp != null && currentPath == item.path) {
                    binding.thumbnail.setImageBitmap(bmp)
                    binding.thumbnail.alpha = 1f
                }
            }
            binding.root.setOnClickListener { onClick(item) }
        }

        fun recycle() {
            currentPath = null
            binding.thumbnail.setImageResource(android.R.drawable.ic_media_play)
            binding.thumbnail.alpha = 0.4f
        }
    }

    companion object {
        val DIFF = object : DiffUtil.ItemCallback<MediaFile>() {
            override fun areItemsTheSame(a: MediaFile, b: MediaFile) = a.path == b.path
            override fun areContentsTheSame(a: MediaFile, b: MediaFile) = a == b
        }
    }
}
