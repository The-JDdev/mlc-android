package com.jdx.videoplayer.usb

import android.net.Uri
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.jdx.videoplayer.databinding.ItemUsbFileBinding

class UsbFileAdapter(
    private val onClick: (UsbBrowserActivity.UsbFileEntry) -> Unit
) : ListAdapter<UsbBrowserActivity.UsbFileEntry, UsbFileAdapter.VH>(DIFF) {

    fun submit(items: List<UsbBrowserActivity.UsbFileEntry>) { submitList(items) }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val b = ItemUsbFileBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return VH(b)
    }
    override fun onBindViewHolder(h: VH, pos: Int) = h.bind(getItem(pos))

    inner class VH(private val b: ItemUsbFileBinding) : RecyclerView.ViewHolder(b.root) {
        fun bind(e: UsbBrowserActivity.UsbFileEntry) {
            b.name.text = e.name
            b.size.text = formatSize(e.size)
            b.root.setOnClickListener { onClick(e) }
        }
        private fun formatSize(bytes: Long): String = when {
            bytes < 1024 -> "$bytes B"
            bytes < 1024 * 1024 -> "${bytes / 1024} KB"
            bytes < 1024L * 1024 * 1024 -> "${bytes / (1024 * 1024)} MB"
            else -> "%.2f GB".format(bytes / (1024.0 * 1024 * 1024))
        }
    }

    companion object {
        val DIFF = object : DiffUtil.ItemCallback<UsbBrowserActivity.UsbFileEntry>() {
            override fun areItemsTheSame(a: UsbBrowserActivity.UsbFileEntry, b: UsbBrowserActivity.UsbFileEntry) = a.uri == b.uri
            override fun areContentsTheSame(a: UsbBrowserActivity.UsbFileEntry, b: UsbBrowserActivity.UsbFileEntry) = a == b
        }
    }
}
