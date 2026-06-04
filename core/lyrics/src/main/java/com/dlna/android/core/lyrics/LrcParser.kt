package com.dlna.android.core.lyrics

class LrcParser {
    private val pattern = Regex("""\[(\d+):(\d+\.\d+)](.*)""")

    fun parse(lrcText: String): List<LyricLine> {
        if (lrcText.isBlank()) return emptyList()
        return lrcText.lines()
            .mapNotNull { line ->
                pattern.matchEntire(line.trim())?.let { m ->
                    val (min, sec, text) = m.destructured
                    LyricLine(min.toInt() * 60 + sec.toFloat(), text.trim())
                }
            }
            .filter { it.text.isNotEmpty() }
            .sortedBy { it.time }
    }
}
