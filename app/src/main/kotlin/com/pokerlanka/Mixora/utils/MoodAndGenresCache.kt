/**
 * Mixora Project (C) 2026
 * Author : Gayan Chinthaka
 * Company: Pokerlanka
 */

package com.pokerlanka.mixora.utils

import com.pokerlanka.innertube.YouTube
import com.pokerlanka.innertube.models.YouTubeLocale
import com.pokerlanka.innertube.pages.MoodAndGenres
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The moods and genres hardly ever change, so they are fetched once per app run and language.
 * Explore asks for them ahead of time, and the page itself then opens without waiting.
 */
@Singleton
class MoodAndGenresCache
@Inject
constructor() {
    private class Entry(
        val locale: YouTubeLocale,
        val moods: List<MoodAndGenres>,
    )

    private val mutex = Mutex()

    @Volatile
    private var entry: Entry? = null

    /** What is here already, without a request. */
    val current: List<MoodAndGenres>?
        get() = entry?.takeIf { it.locale == YouTube.locale }?.moods

    /** Callers that come while a request is under way wait for that one. */
    suspend fun load(): Result<List<MoodAndGenres>> =
        mutex.withLock {
            current?.let { return@withLock Result.success(it) }
            val locale = YouTube.locale
            YouTube.moodAndGenres().onSuccess {
                if (it.isNotEmpty()) entry = Entry(locale, it)
            }
        }
}
