/**
 * Mixora Project (C) 2026
 * Author : Gayan Chinthaka
 * Company: Pokerlanka
 */

package com.pokerlanka.mixora.utils

import com.pokerlanka.innertube.YouTube
import com.pokerlanka.innertube.models.SongItem
import com.pokerlanka.innertube.models.WatchEndpoint
import com.pokerlanka.innertube.models.YouTubeLocale
import com.pokerlanka.innertube.pages.BrowseResult
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration.Companion.hours
import kotlin.time.TimeSource

/**
 * The charts, shared by Explore and the Charts page. They are large and change once a day, so they
 * are kept for an hour instead of being fetched again for every page.
 */
@Singleton
class ChartsCache
@Inject
constructor() {
    private class Entry<T>(
        val value: T,
        val key: String,
    ) {
        private val locale: YouTubeLocale = YouTube.locale
        private val storedAt = TimeSource.Monotonic.markNow()

        fun isFresh(key: String) = this.key == key && locale == YouTube.locale && storedAt.elapsedNow() < MaxAge
    }

    private val chartsMutex = Mutex()
    private val songsMutex = Mutex()

    @Volatile
    private var charts: Entry<BrowseResult>? = null

    @Volatile
    private var songs: Entry<List<SongItem>>? = null

    /** What is here already, without a request. */
    val current: BrowseResult?
        get() = charts?.takeIf { it.isFresh(BROWSE_ID) }?.value

    suspend fun charts(): Result<BrowseResult> =
        chartsMutex.withLock {
            current?.let { return@withLock Result.success(it) }
            YouTube.browse(BROWSE_ID, params = null).onSuccess { charts = Entry(it, BROWSE_ID) }
        }

    /**
     * The first 50 songs of a chart in order. They come as a play queue, which is less than half
     * the size of the playlist page.
     */
    suspend fun songs(playlistId: String): Result<List<SongItem>> =
        songsMutex.withLock {
            songs?.takeIf { it.isFresh(playlistId) }?.let { return@withLock Result.success(it.value) }
            YouTube
                .next(WatchEndpoint(playlistId = playlistId))
                .map { it.items.distinctBy(SongItem::id) }
                .onSuccess { if (it.isNotEmpty()) songs = Entry(it, playlistId) }
        }

    private companion object {
        const val BROWSE_ID = "FEmusic_charts"
        val MaxAge = 1.hours
    }
}
