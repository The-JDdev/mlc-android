package com.jdx.videoplayer.privatefolder

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.jdx.videoplayer.databinding.ItemPrivateFileBinding
import java.io.File

class PrivateFileAdapter(
    private val onClick: (File) -> Unit,
    private val onLongClick: (File) -> Unit
) : ListAdapter<File, PrivateFileAdapter.VH>(DIFF) {

    fun submit(items: List<File>) { submitList(items) }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val b = ItemPrivateFileBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return VH(b)
    }
    override fun onBindViewHolder(h: VH, pos: Int) = h.bind(getItem(pos))

    inner class VH(private val b: ItemPrivateFileBinding) : RecyclerView.ViewHolder(b.root) {
        fun bind(f: File) {
            b.name.text = f.name
            b.size.text = formatSize(f.length())
            b.root.setOnClickListener { onClick(f) }
            b.root.setOnLongClickListener { onLongClick(f); true }
        }
        private fun formatSize(bytes: Long): String =
            when {
                bytes < 1024 -> "$bytes B"
                bytes < 1024 * 1024 -> "${bytes / 1024} KB"
                bytes < 1024L * 1024 * 1024 -> "${bytes / (1024 * 1024)} MB"
                else -> "%.2f GB".format(bytes / (1024.0 * 1024 * 1024))
            }
    }

    companion object {
        val DIFF = object : DiffUtil.ItemCallback<File>() {
            override fun areItemsTheSame(a: File, b: File) = a.absolutePath == b.absolutePath
            override fun areContentsTheSame(a: File, b: File) = a == b
        }
    }
}
