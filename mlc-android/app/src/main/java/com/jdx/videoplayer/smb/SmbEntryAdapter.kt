package com.jdx.videoplayer.smb

import com.jdx.videoplayer.smb.SmbEntry

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.jdx.videoplayer.databinding.ItemSmbEntryBinding

class SmbEntryAdapter(
    private val onClick: (SmbEntry) -> Unit
) : ListAdapter<SmbEntry, SmbEntryAdapter.VH>(DIFF) {

    fun submit(items: List<SmbEntry>) { submitList(items) }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val b = ItemSmbEntryBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return VH(b)
    }
    override fun onBindViewHolder(h: VH, pos: Int) = h.bind(getItem(pos))

    inner class VH(private val b: ItemSmbEntryBinding) : RecyclerView.ViewHolder(b.root) {
        fun bind(e: SmbEntry) {
            b.name.text = e.name
            b.icon.text = if (e.isDirectory) "📁" else "🎬"
            b.size.text = if (e.isDirectory) "" else formatSize(e.size)
            b.root.setOnClickListener { onClick(e) }
        }
        private fun formatSize(bytes: Long): String =
            when {
                bytes < 1024 -> "$bytes B"
                bytes < 1024 * 1024 -> "${bytes / 1024} KB"
                bytes < 1024 * 1024 * 1024 -> "${bytes / (1024 * 1024)} MB"
                else -> "%.2f GB".format(bytes / (1024.0 * 1024 * 1024))
            }
    }

    companion object {
        val DIFF = object : DiffUtil.ItemCallback<SmbEntry>() {
            override fun areItemsTheSame(a: SmbEntry, b: SmbEntry) = a.name == b.name
            override fun areContentsTheSame(a: SmbEntry, b: SmbEntry) = a == b
        }
    }
}
