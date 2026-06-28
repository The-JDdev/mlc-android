package com.jdx.videoplayer.ui

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.jdx.videoplayer.databinding.ItemTrackBinding

/**
 * Tiny adapter for [TrackListDialog] — one row per mpv track.
 */
class TrackListAdapter(
    private val rows: List<TrackListDialog.TrackRow>,
    private val onClick: (TrackListDialog.TrackRow) -> Unit
) : RecyclerView.Adapter<TrackListAdapter.VH>() {

    inner class VH(val binding: ItemTrackBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val b = ItemTrackBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return VH(b)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        val row = rows[position]
        with(holder.binding) {
            title.text = row.displayName
            subtitle.text = buildString {
                if (row.codec.isNotBlank()) append("[${row.codec}] ")
                if (row.isExternal) append("external ")
                if (row.isSelected) append("• selected")
            }
            radio.isChecked = row.isSelected
            root.setOnClickListener { onClick(row) }
        }
    }

    override fun getItemCount(): Int = rows.size
}
