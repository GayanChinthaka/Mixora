/**
 * Mixora Project (C) 2026
 * Author : Gayan Chinthaka
 * Company: Pokerlanka
 */

package com.pokerlanka.mixora.lyrics

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LyricsFormatTest {

    @Test
    fun `lyrics with line timestamps are synced`() {
        assertTrue(lyricsHaveTimestamps("[00:12.34] Wanna be free"))
        assertTrue(lyricsHaveTimestamps("[ti:Freedom]\n[00:12.345]v1: Wanna be free"))
    }

    @Test
    fun `plain lyrics with section headers are not synced`() {
        assertFalse(lyricsHaveTimestamps("[Chorus]\nWanna be free"))
        assertFalse(lyricsHaveTimestamps("Meet me at 10:30"))
    }
}
