package com.dlna.android.core.lyrics

class LrcParser {
    private val pattern = Regex("""\[(\d+):(\d+(?:\.\d+)?)](.*)""")

    fun parse(lrcText: String): List<LyricLine> {
        if (lrcText.isBlank()) return emptyList()
        return lrcText.lines()
            .mapNotNull { line ->
                pattern.matchEntire(line.trim())?.let { m ->
                    val (min, sec, text) = m.destructured
                    val time = min.toInt() * 60 + sec.toFloat()
                    val content = text.trim()
                    if (content.isEmpty()) null else LyricLine(time, content)
                }
            }
            .sortedBy { it.time }
    }
}
