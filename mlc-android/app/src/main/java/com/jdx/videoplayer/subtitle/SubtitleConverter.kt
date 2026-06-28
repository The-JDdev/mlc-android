package com.jdx.videoplayer.subtitle

import android.util.Log
import com.jdx.videoplayer.util.L
import java.io.BufferedReader
import java.io.StringReader
import java.io.StringWriter
import java.util.regex.Pattern

/**
 * Pure-Kotlin subtitle format converter. Supports the three most common
 * formats: SRT, VTT (WebVTT), and ASS (Advanced SubStation Alpha).
 *
 * Original jdx code used native (JNI) conversion — but for the standard
 * three formats pure Kotlin is plenty fast and avoids the GPL/native
 * coupling. Each format's parser produces a list of [Cue] records;
 * each writer serialises them back out.
 *
 * Usage:
 *   val cues = SubtitleConverter.parse(srtText, Format.SRT)
 *   val vtt  = SubtitleConverter.write(cues, Format.VTT)
 */
object SubtitleConverter {

    enum class Format { SRT, VTT, ASS }

    data class Cue(
        val startMs: Long,
        val endMs: Long,
        val text: String,
        val style: String? = null
    )

    fun parse(input: String, format: Format): List<Cue> = when (format) {
        Format.SRT -> parseSrt(input)
        Format.VTT -> parseVtt(input)
        Format.ASS -> parseAss(input)
    }

    fun write(cues: List<Cue>, format: Format): String = when (format) {
        Format.SRT -> writeSrt(cues)
        Format.VTT -> writeVtt(cues)
        Format.ASS -> writeAss(cues)
    }

    fun convert(input: String, from: Format, to: Format): String =
        write(parse(input, from), to)

    // --- SRT ---------------------------------------------------------------

    private val TIME_SRT = Pattern.compile("(\\d{2}):(\\d{2}):(\\d{2}),(\\d{3})")

    private fun parseSrt(input: String): List<Cue> {
        val out = ArrayList<Cue>()
        val blocks = input.trim().replace("\r\n", "\n").split("\n\n")
        for (block in blocks) {
            val lines = block.lines()
            if (lines.size < 2) continue
            val timeLine = lines.firstOrNull { it.contains("-->") } ?: continue
            val m = TIME_SRT.matcher(timeLine)
            if (!m.find()) continue
            val start = (m.group(1)!!.toLong() * 3_600_000L +
                    m.group(2)!!.toLong() * 60_000L +
                    m.group(3)!!.toLong() * 1000L +
                    m.group(4)!!.toLong())
            if (!m.find()) continue
            val end = (m.group(1)!!.toLong() * 3_600_000L +
                    m.group(2)!!.toLong() * 60_000L +
                    m.group(3)!!.toLong() * 1000L +
                    m.group(4)!!.toLong())
            // Body = lines after the time line
            val body = lines.dropWhile { !it.contains("-->") }.drop(1).joinToString("\n")
            if (body.isNotBlank()) out += Cue(start, end, body)
        }
        return out
    }

    private fun writeSrt(cues: List<Cue>): String {
        val sb = StringBuilder()
        cues.forEachIndexed { i, c ->
            sb.append(i + 1).append('\n')
            sb.append(formatSrtTime(c.startMs)).append(" --> ").append(formatSrtTime(c.endMs)).append('\n')
            sb.append(c.text).append("\n\n")
        }
        return sb.toString()
    }

    private fun formatSrtTime(ms: Long): String {
        val h = ms / 3_600_000
        val m = (ms % 3_600_000) / 60_000
        val s = (ms % 60_000) / 1000
        val mm = ms % 1000
        return String.format("%02d:%02d:%02d,%03d", h, m, s, mm)
    }

    // --- VTT ---------------------------------------------------------------

    private val TIME_VTT = Pattern.compile("(\\d{2}):(\\d{2}):(\\d{2})\\.(\\d{3})")

    private fun parseVtt(input: String): List<Cue> {
        val out = ArrayList<Cue>()
        // Drop the WEBVTT header line
        val cleaned = input.trim().replace("\r\n", "\n")
            .lines().dropWhile { it.startsWith("WEBVTT") }.joinToString("\n")
        val blocks = cleaned.split("\n\n")
        for (block in blocks) {
            val lines = block.lines()
            val timeLine = lines.firstOrNull { it.contains("-->") } ?: continue
            val m = TIME_VTT.matcher(timeLine)
            if (!m.find()) continue
            val start = (m.group(1)!!.toLong() * 3_600_000L +
                    m.group(2)!!.toLong() * 60_000L +
                    m.group(3)!!.toLong() * 1000L +
                    m.group(4)!!.toLong())
            if (!m.find()) continue
            val end = (m.group(1)!!.toLong() * 3_600_000L +
                    m.group(2)!!.toLong() * 60_000L +
                    m.group(3)!!.toLong() * 1000L +
                    m.group(4)!!.toLong())
            val body = lines.dropWhile { !it.contains("-->") }.drop(1).joinToString("\n")
            if (body.isNotBlank()) out += Cue(start, end, body)
        }
        return out
    }

    private fun writeVtt(cues: List<Cue>): String {
        val sb = StringBuilder("WEBVTT\n\n")
        cues.forEachIndexed { i, c ->
            sb.append(i + 1).append('\n')
            sb.append(formatVttTime(c.startMs)).append(" --> ").append(formatVttTime(c.endMs)).append('\n')
            sb.append(c.text).append("\n\n")
        }
        return sb.toString()
    }

    private fun formatVttTime(ms: Long): String {
        val h = ms / 3_600_000
        val m = (ms % 3_600_000) / 60_000
        val s = (ms % 60_000) / 1000
        val mm = ms % 1000
        return String.format("%02d:%02d:%02d.%03d", h, m, s, mm)
    }

    // --- ASS ---------------------------------------------------------------

    private val TIME_ASS = Pattern.compile("(\\d):(\\d{2}):(\\d{2})\\.(\\d{2})")

    private fun parseAss(input: String): List<Cue> {
        val out = ArrayList<Cue>()
        val reader = BufferedReader(StringReader(input))
        var inEvents = false
        var fmtCols = listOf("Layer", "Start", "End", "Style", "Name", "MarginL", "MarginR", "MarginV", "Effect", "Text")
        reader.forEachLine { line ->
            if (line.startsWith("[Events]")) inEvents = true
            if (!inEvents) return@forEachLine
            if (line.startsWith("Format:")) {
                fmtCols = line.removePrefix("Format:").split(",").map { it.trim() }
                return@forEachLine
            }
            if (line.startsWith("Dialogue:")) {
                val raw = line.removePrefix("Dialogue:").trim()
                // Split into fmtCols.size-1 + 1 (the last field Text may contain commas)
                val parts = raw.split(",").let {
                    if (it.size > fmtCols.size) it.subList(0, fmtCols.size - 1) + listOf(it.drop(fmtCols.size - 1).joinToString(","))
                    else it
                }
                val map = fmtCols.zip(parts).toMap()
                val start = parseAssTime(map["Start"] ?: return@forEachLine)
                val end   = parseAssTime(map["End"] ?: return@forEachLine)
                val text  = (map["Text"] ?: "").replace("\\N", "\n").replace("\\n", "\n")
                    .replace(Regex("\\{[^}]*}"), "")
                out += Cue(start, end, text, style = map["Style"])
            }
        }
        return out
    }

    private fun parseAssTime(t: String): Long {
        val m = TIME_ASS.matcher(t)
        if (!m.find()) return 0
        // ASS centiseconds → ms
        return (m.group(1)!!.toLong() * 3_600_000L +
                m.group(2)!!.toLong() * 60_000L +
                m.group(3)!!.toLong() * 1000L +
                m.group(4)!!.toLong() * 10)
    }

    private fun writeAss(cues: List<Cue>): String {
        val sb = StringBuilder()
        sb.append("[Script Info]\n")
        sb.append("ScriptType: v4.00+\n")
        sb.append("PlayResX: 1920\nPlayResY: 1080\n\n")
        sb.append("[V4+ Styles]\n")
        sb.append("Format: Name, Fontname, Fontsize, PrimaryColour, SecondaryColour, ")
        sb.append("OutlineColour, BackColour, Bold, Italic, Underline, StrikeOut, ")
        sb.append("ScaleX, ScaleY, Spacing, Angle, BorderStyle, Outline, Shadow, ")
        sb.append("Alignment, MarginL, MarginR, MarginV, Encoding\n")
        sb.append("Style: Default,Arial,55,&H00FFFFFF,&H000000FF,&H00000000,&H64000000,")
        sb.append("0,0,0,0,100,100,0,0,1,2,1,2,10,10,30,1\n\n")
        sb.append("[Events]\n")
        sb.append("Format: Layer, Start, End, Style, Name, MarginL, MarginR, MarginV, Effect, Text\n")
        for (c in cues) {
            val text = c.text.replace("\n", "\\N")
            sb.append("Dialogue: 0,")
            sb.append(formatAssTime(c.startMs)).append(",")
            sb.append(formatAssTime(c.endMs)).append(",")
            sb.append("Default,,0,0,0,,")
            sb.append(text).append('\n')
        }
        return sb.toString()
    }

    private fun formatAssTime(ms: Long): String {
        val h = ms / 3_600_000
        val m = (ms % 3_600_000) / 60_000
        val s = (ms % 60_000) / 1000
        val cs = (ms % 1000) / 10
        return String.format("%d:%02d:%02d.%02d", h, m, s, cs)
    }
}
