package com.jdx.videoplayer.ui

import android.app.Dialog
import android.os.Bundle
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.DialogFragment
import androidx.recyclerview.widget.LinearLayoutManager
import com.jdx.videoplayer.databinding.DialogTrackListBinding
import com.jdx.videoplayer.player.MPVLib
import com.jdx.videoplayer.subtitle.SubtitleManager

/**
 * Bottom-style dialog showing every audio / subtitle track the current
 * file exposes (read via `track-list/N/...` mpv properties) plus the
 * standard off / auto entries. Tapping a row applies the change via
 * `aid` / `sid`.
 *
 * Usage:
 *   TrackListDialog.newInstance(TrackListDialog.Kind.AUDIO)
 *       .show(supportFragmentManager, "tracks")
 */
class TrackListDialog : DialogFragment() {

    enum class Kind { AUDIO, SUBTITLE }

    private var _binding: DialogTrackListBinding? = null
    private val binding get() = _binding!!

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        _binding = DialogTrackListBinding.inflate(layoutInflater)
        val kind = Kind.valueOf(requireArguments().getString(ARG_KIND) ?: Kind.AUDIO.name)
        binding.title.text = when (kind) {
            Kind.AUDIO    -> "Audio tracks"
            Kind.SUBTITLE -> "Subtitle tracks"
        }
        binding.recycler.layoutManager = LinearLayoutManager(requireContext())
        binding.recycler.adapter = TrackListAdapter(buildRows(kind)) { row ->
            onSelect(kind, row)
            dismiss()
        }
        return AlertDialog.Builder(requireContext())
            .setView(binding.root)
            .create()
    }

    override fun onDestroyView() {
        super.onDestroyView(); _binding = null
    }

    private fun buildRows(kind: Kind): List<TrackRow> {
        val count = MPVLib.getInt("track-list/count", 0)
        val rows  = ArrayList<TrackRow>(count + 2)
        val currentId = when (kind) {
            Kind.AUDIO    -> MPVLib.getInt("aid", 0)
            Kind.SUBTITLE -> MPVLib.getInt("sid", 0)
        }

        // "Off" row
        rows += TrackRow(
            id = 0,
            title = when (kind) {
                Kind.AUDIO    -> "Off"
                Kind.SUBTITLE -> "Off"
            },
            lang = "",
            isSelected = currentId == 0,
            isExternal = false,
            codec = ""
        )

        for (i in 0 until count) {
            val type = MPVLib.getString("track-list/$i/type", "")
            if (type != (if (kind == Kind.AUDIO) "audio" else "sub")) continue
            rows += TrackRow(
                id         = MPVLib.getInt("track-list/$i/id", -1),
                title      = MPVLib.getString("track-list/$i/title",   ""),
                lang       = MPVLib.getString("track-list/$i/lang",    ""),
                isSelected = MPVLib.getBool("track-list/$i/selected",  false),
                isExternal = MPVLib.getBool("track-list/$i/external",  false),
                codec      = MPVLib.getString("track-list/$i/codec",   "")
            )
        }
        return rows
    }

    private fun onSelect(kind: Kind, row: TrackRow) {
        when (kind) {
            Kind.AUDIO    -> MPVLib.setInt("aid", row.id)
            Kind.SUBTITLE -> {
                MPVLib.setInt("sid", row.id)
                if (row.id != 0) SubtitleManager.setVisibility(true)
            }
        }
    }

    data class TrackRow(
        val id: Int,
        val title: String,
        val lang: String,
        val isSelected: Boolean,
        val isExternal: Boolean,
        val codec: String
    ) {
        val displayName: String
            get() = when {
                title.isNotBlank() && lang.isNotBlank() -> "$title ($lang)"
                title.isNotBlank() -> title
                lang.isNotBlank()  -> lang.uppercase()
                isExternal -> "External #$id"
                else -> "Track #$id"
            }
    }

    companion object {
        private const val ARG_KIND = "kind"
        fun newInstance(kind: Kind) = TrackListDialog().apply {
            arguments = Bundle().apply { putString(ARG_KIND, kind.name) }
        }
    }
}
