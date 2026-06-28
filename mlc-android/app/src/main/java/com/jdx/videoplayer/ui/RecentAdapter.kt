package com.jdx.videoplayer.ui

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.jdx.videoplayer.core.RecentItems
import com.jdx.videoplayer.databinding.ItemRecentBinding
import com.jdx.videoplayer.util.Ui

/**
 * RecyclerView adapter for the recent-items list on the launcher screen.
 */
class RecentAdapter(
    private val onClick: (RecentItems.Item) -> Unit
) : ListAdapter<RecentItems.Item, RecentAdapter.VH>(DIFF) {

    fun submit(items: List<RecentItems.Item>) {
        submitList(items)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val binding = ItemRecentBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return VH(binding)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        holder.bind(getItem(position))
    }

    inner class VH(private val binding: ItemRecentBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(item: RecentItems.Item) {
            binding.titleText.text = item.title.ifBlank { item.uri }
            binding.subtitleText.text = "Last position: ${Ui.formatTime(item.position)}"
            binding.root.setOnClickListener { onClick(item) }
        }
    }

    companion object {
        val DIFF = object : DiffUtil.ItemCallback<RecentItems.Item>() {
            override fun areItemsTheSame(a: RecentItems.Item, b: RecentItems.Item) = a.uri == b.uri
            override fun areContentsTheSame(a: RecentItems.Item, b: RecentItems.Item) = a == b
        }
    }
}
