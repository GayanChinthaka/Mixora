/**
 * Mixora Project (C) 2026
 * Author : Gayan Chinthaka
 * Company: Pokerlanka
 */

package com.pokerlanka.mixora.lyrics

import android.content.Context
import com.pokerlanka.lrclib.LrcLib
import com.pokerlanka.mixora.constants.EnableLrcLibKey
import com.pokerlanka.mixora.utils.dataStore
import com.pokerlanka.mixora.utils.get

object LrcLibLyricsProvider : LyricsProvider {
    override val name = "LrcLib"
    override val hasReliableTiming = true

    override fun isEnabled(context: Context): Boolean = context.dataStore[EnableLrcLibKey] ?: true

    override suspend fun getLyrics(
        context: Context,
        id: String,
        title: String,
        artist: String,
        duration: Int,
        album: String?,
    ): Result<String> = LrcLib.getLyrics(title, artist, duration, album)
}
