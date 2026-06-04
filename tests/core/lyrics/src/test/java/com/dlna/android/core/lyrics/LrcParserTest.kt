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
}
