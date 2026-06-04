package com.dlna.android.core.lyrics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LrcParserTest {
    private val parser = LrcParser()

    @Test
    fun parse_empty_text_returns_empty_list() {
        val result = parser.parse("")
        assertEquals(emptyList<LyricLine>(), result)
    }

    @Test
    fun parse_valid_lrc_returns_ordered_lines() {
        val lrc = "[00:01.00]A\n[00:00.00]B"
        val result = parser.parse(lrc)
        assertEquals(listOf("B", "A"), result.map { it.text })
    }

    @Test
    fun parse_lrc_without_fractional_seconds() {
        val lrc = "[00:02]B\n[00:01]A"
        val result = parser.parse(lrc)
        assertEquals(listOf("A", "B"), result.map { it.text })
        assertEquals(1f, result.first().time)
        assertEquals(2f, result.last().time)
    }

    @Test
    fun parse_blank_lyric_text_is_filtered() {
        val lrc = "[00:01.00]   \n[00:00.00]OK"
        val result = parser.parse(lrc)
        assertEquals(listOf("OK"), result.map { it.text })
    }

    @Test
    fun parse_metadata_like_line_is_kept_if_matched() {
        val lrc = "[00:01.00]Real"
        val result = parser.parse(lrc)
        assertEquals(listOf("Real"), result.map { it.text })
    }

    @Test
    fun parse_malformed_line_is_ignored() {
        val lrc = "[abc]text\n[00:00.00]OK"
        val result = parser.parse(lrc)
        assertEquals(listOf("OK"), result.map { it.text })
    }

    @Test
    fun parse_time_precision_is_respected() {
        val lrc = "[01:59.99]NearTwo"
        val result = parser.parse(lrc)
        assertTrue(result.isNotEmpty())
        val expected = 1 * 60 + 59.99f
        assertEquals(expected, result.first().time)
    }
}
