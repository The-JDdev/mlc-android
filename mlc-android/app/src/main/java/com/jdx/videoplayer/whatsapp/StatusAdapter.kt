package com.jdx.videoplayer.whatsapp

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.jdx.videoplayer.databinding.ItemStatusBinding
import java.io.File

class StatusAdapter(
    private val onClick: (File) -> Unit,
    private val onLongClick: (File) -> Unit
) : ListAdapter<File, StatusAdapter.VH>(DIFF) {

    fun submit(items: List<File>) { submitList(items) }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val b = ItemStatusBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return VH(b)
    }
    override fun onBindViewHolder(h: VH, pos: Int) = h.bind(getItem(pos))

    inner class VH(private val b: ItemStatusBinding) : RecyclerView.ViewHolder(b.root) {
        fun bind(f: File) {
            b.name.text = f.name
            b.icon.text = if (f.extension.lowercase() in VIDEO_EXT) "🎬" else "🖼️"
            b.root.setOnClickListener { onClick(f) }
            b.root.setOnLongClickListener { onLongClick(f); true }
        }
    }

    companion object {
        val DIFF = object : DiffUtil.ItemCallback<File>() {
            override fun areItemsTheSame(a: File, b: File) = a.absolutePath == b.absolutePath
            override fun areContentsTheSame(a: File, b: File) = a == b
        }
        private val VIDEO_EXT = setOf("mp4", "mov", "3gp", "mkv")
    }
}
