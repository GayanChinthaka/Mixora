/**
 * Mixora Project (C) 2026
 * Author : Gayan Chinthaka
 * Company: Pokerlanka
 */

package com.pokerlanka.mixora.lyrics

private val LRC_LINE_TIMESTAMP = Regex("""\[\d{1,2}:\d{2}\.\d{2,3}\]""")

/**
 * Whether the lyrics carry real line timestamps. Stricter than [lyricsTextLooksSynced], which also
 * accepts plain lyrics that open with a section header such as `[Chorus]`.
 */
fun lyricsHaveTimestamps(lyrics: String): Boolean = LRC_LINE_TIMESTAMP.containsMatchIn(lyrics)

private val LRC_TIMESTAMP_HINT = Regex("""\[\d{1,2}:\d{2}""")

/**
 * Whether raw lyrics text appears to be time-synced (LRC-style), including when a BOM or
 * leading blank lines precede the first `[mm:ss.xx]` tag.
 */
fun lyricsTextLooksSynced(lyrics: String?): Boolean {
    if (lyrics.isNullOrBlank()) return false
    val t = lyrics.trim().removePrefix("\uFEFF").trimStart()
    if (t.startsWith('[')) return true
    return LRC_TIMESTAMP_HINT.containsMatchIn(t.take(4096))
}
