package com.dlna.android.core.lyrics

import org.junit.Assert.assertEquals
import org.junit.Test

class LrcParserTest {
    @Test
    fun parse_empty_text_returns_empty_list() {
        val parser = LrcParser()
        val result = parser.parse("")
        assertEquals(emptyList<LyricLine>(), result)
    }

    @Test
    fun parse_valid_lrc_returns_ordered_lines() {
        val parser = LrcParser()
        val lrc = "[00:01.00]A\n[00:00.00]B"
        val result = parser.parse(lrc)
        assertEquals(listOf("B", "A"), result.map { it.text })
    }
}