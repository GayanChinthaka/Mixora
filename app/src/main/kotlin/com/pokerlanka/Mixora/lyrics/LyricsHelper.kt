/**
 * Mixora Project (C) 2026
 * Author : Gayan Chinthaka
 * Company: Pokerlanka
 */

package com.pokerlanka.mixora.lyrics

import android.content.Context
import android.os.SystemClock
import android.util.LruCache
import androidx.datastore.preferences.core.edit
import com.pokerlanka.mixora.constants.LyricsProviderOrderKey
import com.pokerlanka.mixora.constants.PinnedLyricsIdsKey
import com.pokerlanka.mixora.db.entities.LyricsEntity
import com.pokerlanka.mixora.db.entities.LyricsEntity.Companion.LYRICS_NOT_FOUND
import com.pokerlanka.mixora.db.entities.LyricsEntity.Companion.PROVIDER_MANUAL
import com.pokerlanka.mixora.models.MediaMetadata
import com.pokerlanka.mixora.utils.NetworkConnectivityObserver
import com.pokerlanka.mixora.utils.dataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withTimeoutOrNull
import timber.log.Timber
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.coroutineContext

/**
 * Hard backstop for one track's whole fan-out. Providers are staggered rather than run strictly one
 * after another, so the worst case is
 * `(providerCount - 1) * PROVIDER_STAGGER_MS + PER_PROVIDER_TIMEOUT_MS`, which stays comfortably
 * inside this budget. Previously the per-provider timeouts could add up to roughly twice this value,
 * and the providers at the bottom of the user's order were never reached at all.
 */
private const val PER_PROVIDER_TIMEOUT_MS = 12000L
private const val PROVIDER_STAGGER_MS = 5000L
private const val SINGLE_PROVIDER_TIMEOUT_MS = 20000L
private const val PROVIDER_NONE = ""

/** How much longer to look for a synced version once plain lyrics have been found. */
private const val SYNCED_WAIT_MS = 8000L

@Singleton
class LyricsHelper
@Inject
constructor(
    @ApplicationContext private val context: Context,
    private val networkConnectivity: NetworkConnectivityObserver,
) {
    /**
     * The fetches currently running, keyed by track id, with the provider each one is waiting on
     * (null until the first provider is reached).
     *
     * This used to be a pair of global `isFetching` / `currentSearchingProvider` flags. With two
     * tracks in flight - which happens on every skip, and whenever a refetch overlaps the automatic
     * fetch - whichever finished first cleared the flag for both, and the provider label could name
     * a provider that belonged to a different song.
     */
    private val _activeFetches = MutableStateFlow<Map<String, String?>>(emptyMap())
    val activeFetches: StateFlow<Map<String, String?>> = _activeFetches.asStateFlow()

    /** Marks [mediaId] as fetching so the UI can show a spinner before the fetch actually starts. */
    fun startFetching(mediaId: String, providerName: String? = null) {
        _activeFetches.update { it + (mediaId to providerName) }
    }

    private fun setSearchingProvider(mediaId: String, providerName: String?) {
        _activeFetches.update { current ->
            if (current.containsKey(mediaId)) current + (mediaId to providerName) else current
        }
    }

    /**
     * Clears the fetching marker for [mediaId]. Every fetch entry point already does this in a
     * finally block; callers that call [startFetching] themselves use this as a safety net for
     * failures that happen before the fetch takes over.
     */
    fun clearFetching(mediaId: String) {
        _activeFetches.update { it - mediaId }
    }

    private fun finishFetching(mediaId: String) = clearFetching(mediaId)

    private val cache = LruCache<String, List<LyricsResult>>(MAX_CACHE_SIZE)

    /** Songs already checked for a synced version in this app session. */
    private val syncedChecks: MutableSet<String> = ConcurrentHashMap.newKeySet()

    /** Track id -> the fetch already running for it, so duplicate callers share one round trip. */
    private val inFlight = ConcurrentHashMap<String, Deferred<LyricsWithProvider>>()

    /**
     * Shared scope for lyrics fetch operations. Uses SupervisorJob so individual
     * provider failures don't cancel sibling providers. This scope lives for the
     * lifetime of the LyricsHelper singleton (Hilt @Singleton) instead of creating
     * a new throwaway CoroutineScope per fetch.
     */
    private val fetchScope = CoroutineScope(SupervisorJob() + kotlinx.coroutines.Dispatchers.IO)

    fun clearCache(mediaId: String? = null) {
        if (mediaId != null) {
            cache.remove(mediaId)
            inFlight.remove(mediaId)?.cancel()
        } else {
            cache.evictAll()
            inFlight.values.forEach { it.cancel() }
            inFlight.clear()
        }
    }

    /**
     * Drops the fetches belonging to tracks that are no longer being displayed.
     *
     * Fetches run on the singleton [fetchScope], so a track change cancels the caller's coroutine
     * but not the work: skipping quickly through a queue used to leave one full provider fan-out
     * running per skipped song, all competing for the network with the track actually playing.
     */
    private fun cancelFetchesOtherThan(mediaId: String) {
        inFlight.keys.filter { it != mediaId }.forEach { staleId ->
            inFlight.remove(staleId)?.cancel()
        }
    }

    /**
     * Resolves lyrics for one track, preferring the highest-priority provider that has them.
     *
     * Concurrent callers for the same track share one fetch, so the player UI re-subscribing (for
     * example toggling between the artwork and the lyrics pane) does not start a second fan-out.
     */
    suspend fun getLyrics(mediaMetadata: MediaMetadata, skipCache: Boolean = false): LyricsWithProvider {
        cancelFetchesOtherThan(mediaMetadata.id)

        if (!skipCache) {
            val cached = cache.get(mediaMetadata.id)?.firstOrNull()
            if (cached != null) {
                finishFetching(mediaMetadata.id)
                return LyricsWithProvider(cached.lyrics, cached.providerName)
            }
        } else {
            cache.remove(mediaMetadata.id)
            inFlight.remove(mediaMetadata.id)?.cancel()
        }

        val deferred =
            inFlight.computeIfAbsent(mediaMetadata.id) { id ->
                fetchScope.async { fetchLyrics(mediaMetadata) }.also { started ->
                    started.invokeOnCompletion { inFlight.remove(id, started) }
                }
            }

        return try {
            deferred.await()
        } catch (e: CancellationException) {
            // The shared fetch was dropped (track change, refetch). Only treat that as our own
            // cancellation when this coroutine really was cancelled too.
            coroutineContext.ensureActive()
            LyricsWithProvider(LYRICS_NOT_FOUND, PROVIDER_NONE)
        }
    }

    private suspend fun fetchLyrics(mediaMetadata: MediaMetadata): LyricsWithProvider {
        startFetching(mediaMetadata.id)
        try {
            val orderedProviders = context.dataStore.data
                .map { preferences -> resolveLyricsProviders(preferences) }
                .first()

            val isNetworkAvailable = try {
                networkConnectivity.isCurrentlyConnected()
            } catch (e: Exception) {
                true
            }

            // Offline is not the same as "this song has no lyrics", so this result is deliberately
            // never cached - neither here nor by the callers that persist to Room.
            if (!isNetworkAvailable) {
                return LyricsWithProvider(LYRICS_NOT_FOUND, PROVIDER_NONE)
            }

            val rawArtists = mediaMetadata.artists.joinToString { it.name }
            val (cleanedTitle, artists) = LyricsUtils.cleanTitleAndArtist(mediaMetadata.title, rawArtists)
            val enabledProviders = orderedProviders.filter { it.isEnabled(context) }

            Timber.tag(TAG).d("Starting fetch for: $cleanedTitle by $artists")
            Timber.tag(TAG).d("Enabled providers in order: ${enabledProviders.joinToString { it.name }}")

            if (enabledProviders.isEmpty()) {
                return LyricsWithProvider(LYRICS_NOT_FOUND, PROVIDER_NONE)
            }

            val result = coroutineScope {
                val startSignals = List(enabledProviders.size) { CompletableDeferred<Unit>() }
                startSignals[0].complete(Unit)

                val attempts = enabledProviders.mapIndexed { index, provider ->
                    provider to async {
                        // Wait until our turn: either previous provider finished (error/not found)
                        // OR PROVIDER_STAGGER_MS elapsed while previous was still running.
                        startSignals[index].await()
                        Timber.tag(TAG).d("Trying provider: ${provider.name}")

                        // Stagger the next provider after PROVIDER_STAGGER_MS if we are still running
                        val nextTriggerJob = if (index + 1 < enabledProviders.size) {
                            launch {
                                delay(PROVIDER_STAGGER_MS)
                                startSignals[index + 1].complete(Unit)
                            }
                        } else null

                        try {
                            withTimeoutOrNull(PER_PROVIDER_TIMEOUT_MS) {
                                provider.getLyricsWithSource(
                                    context,
                                    mediaMetadata.id,
                                    cleanedTitle,
                                    artists,
                                    mediaMetadata.duration,
                                    mediaMetadata.album?.title,
                                )
                            }
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            Timber.tag(TAG).w("${provider.name} threw: ${e.message}")
                            null
                        } finally {
                            nextTriggerJob?.cancel()
                            if (index + 1 < enabledProviders.size) {
                                startSignals[index + 1].complete(Unit)
                            }
                        }
                    }
                }

                // The first plain lyrics found. They are only used if no provider has synced ones.
                var plain: LyricsWithProvider? = null
                var plainFoundAt = 0L

                try {
                    // Results are consumed in the user's priority order. The search provider UI
                    // indicator only moves to the next provider once the current one gives an
                    // error, not found, or times out.
                    for ((provider, attempt) in attempts) {
                        if (plain != null && !provider.hasReliableTiming) continue
                        setSearchingProvider(mediaMetadata.id, provider.name)
                        val providerResult = if (plain == null) {
                            attempt.await()
                        } else {
                            val waited = SystemClock.elapsedRealtime() - plainFoundAt
                            withTimeoutOrNull(SYNCED_WAIT_MS - waited) { attempt.await() }
                        }
                        val lyricsWithSource = providerResult?.getOrNull()
                        val lyrics = lyricsWithSource?.lyrics
                        val source = lyricsWithSource?.sourceName ?: provider.name
                        if (providerResult != null && providerResult.isSuccess && !lyrics.isNullOrBlank()) {
                            val synced = lyricsHaveTimestamps(lyrics)
                            Timber.tag(TAG).i("Got lyrics from $source, synced=$synced")
                            val found = LyricsWithProvider(LyricsUtils.filterLyricsCreditLines(lyrics), source)
                            if (synced) return@coroutineScope found
                            if (plain == null) {
                                plain = found
                                plainFoundAt = SystemClock.elapsedRealtime()
                                // Ask everyone who may have a synced version now, and drop the rest.
                                attempts.forEachIndexed { index, (other, otherAttempt) ->
                                    if (other.hasReliableTiming) {
                                        startSignals[index].complete(Unit)
                                    } else {
                                        otherAttempt.cancel()
                                    }
                                }
                            }
                            continue
                        }
                        val errorMsg = providerResult?.exceptionOrNull()?.message ?: "timeout or not found"
                        Timber.tag(TAG).w("${provider.name} failed: $errorMsg")
                    }

                    if (plain == null) Timber.tag(TAG).w("No lyrics found after checking all providers")
                    plain ?: LyricsWithProvider(LYRICS_NOT_FOUND, PROVIDER_NONE)
                } finally {
                    // Stop whatever is still in flight before coroutineScope exits.
                    attempts.forEach { (_, attempt) -> attempt.cancel() }
                    setSearchingProvider(mediaMetadata.id, null)
                }
            }

            if (result.lyrics != LYRICS_NOT_FOUND) {
                cache.put(mediaMetadata.id, listOf(LyricsResult(result.provider, result.lyrics)))
                // This fetch already looked for a synced version.
                syncedChecks.add(mediaMetadata.id)
            } else {
                // Cache negative result in session cache to prevent infinite refetching on every UI visit
                cache.put(mediaMetadata.id, listOf(LyricsResult(PROVIDER_NONE, LYRICS_NOT_FOUND)))
            }
            return result
        } finally {
            finishFetching(mediaMetadata.id)
        }
    }

    /**
     * Looks for a synced version of plain lyrics that were saved earlier, since one is often added
     * later. Runs once per song per app session, and never for lyrics the user edited or picked.
     */
    suspend fun findSyncedVersion(mediaMetadata: MediaMetadata, saved: LyricsEntity): LyricsWithProvider? {
        val id = mediaMetadata.id
        if (saved.provider == PROVIDER_MANUAL || lyricsHaveTimestamps(saved.lyrics) || id in syncedChecks) return null

        val preferences = context.dataStore.data.first()
        if (id in preferences[PinnedLyricsIdsKey].orEmpty()) return null
        if (!networkConnectivity.isCurrentlyConnected()) return null

        val rawArtists = mediaMetadata.artists.joinToString { it.name }
        val (cleanedTitle, artists) = LyricsUtils.cleanTitleAndArtist(mediaMetadata.title, rawArtists)
        val providers = resolveLyricsProviders(preferences).filter { it.hasReliableTiming && it.isEnabled(context) }

        for (provider in providers) {
            val result = withTimeoutOrNull(PER_PROVIDER_TIMEOUT_MS) {
                provider.getLyricsWithSource(
                    context,
                    id,
                    cleanedTitle,
                    artists,
                    mediaMetadata.duration,
                    mediaMetadata.album?.title,
                )
            }?.getOrNull()
            // Providers can swallow a cancellation, so do not count a cancelled check as done.
            coroutineContext.ensureActive()

            if (result != null && lyricsHaveTimestamps(result.lyrics)) {
                val lyrics = LyricsUtils.filterLyricsCreditLines(result.lyrics)
                Timber.tag(TAG).i("Found synced lyrics on ${result.sourceName} for saved plain lyrics")
                cache.put(id, listOf(LyricsResult(result.sourceName, lyrics)))
                return LyricsWithProvider(lyrics, result.sourceName)
            }
        }
        syncedChecks.add(id)
        return null
    }

    /** Remembers whether the user picked the provider of this song's lyrics themselves. */
    suspend fun setPinned(mediaId: String, pinned: Boolean) {
        context.dataStore.edit { preferences ->
            val ids = preferences[PinnedLyricsIdsKey].orEmpty()
            preferences[PinnedLyricsIdsKey] = if (pinned) ids + mediaId else ids - mediaId
        }
    }

    suspend fun getLyricsFromProvider(mediaMetadata: MediaMetadata, providerName: String): LyricsWithProvider {
        cancelFetchesOtherThan(mediaMetadata.id)
        clearCache(mediaMetadata.id)

        // Everything below runs inside this try so that the early returns cannot leave the track
        // marked as fetching. They previously sat above the try/finally, which is why refetching
        // while offline left the spinner and the "Searching lyrics on ..." label up for good.
        try {
            val provider = LyricsProviderRegistry.getProviderByName(providerName)
                ?: return LyricsWithProvider(LYRICS_NOT_FOUND, providerName)

            val isNetworkAvailable = try {
                networkConnectivity.isCurrentlyConnected()
            } catch (e: Exception) {
                true
            }

            if (!isNetworkAvailable) {
                return LyricsWithProvider(LYRICS_NOT_FOUND, providerName)
            }

            startFetching(mediaMetadata.id, provider.name)

            val rawArtists = mediaMetadata.artists.joinToString { it.name }
            val (cleanedTitle, artists) = LyricsUtils.cleanTitleAndArtist(mediaMetadata.title, rawArtists)
            Timber.tag(TAG).d("Fetching from specific provider: ${provider.name} for $cleanedTitle by $artists")

            val providerResult = try {
                withTimeoutOrNull(SINGLE_PROVIDER_TIMEOUT_MS) {
                    provider.getLyricsWithSource(
                        context,
                        mediaMetadata.id,
                        cleanedTitle,
                        artists,
                        mediaMetadata.duration,
                        mediaMetadata.album?.title,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.tag(TAG).w("${provider.name} threw: ${e.message}")
                null
            }

            if (providerResult != null && providerResult.isSuccess) {
                val lyricsWithSource = providerResult.getOrNull()
                val rawLyrics = lyricsWithSource?.lyrics
                val source = lyricsWithSource?.sourceName ?: provider.name
                if (!rawLyrics.isNullOrBlank()) {
                    Timber.tag(TAG).i("Got lyrics from $source")
                    val filtered = LyricsUtils.filterLyricsCreditLines(rawLyrics)
                    cache.put(mediaMetadata.id, listOf(LyricsResult(source, filtered)))
                    return LyricsWithProvider(filtered, source)
                }
            }
            Timber.tag(TAG).w("No lyrics found from ${provider.name}")
            return LyricsWithProvider(LYRICS_NOT_FOUND, provider.name)
        } finally {
            finishFetching(mediaMetadata.id)
        }
    }

    private fun resolveLyricsProviders(preferences: androidx.datastore.preferences.core.Preferences): List<LyricsProvider> {
        val providerOrder = preferences[LyricsProviderOrderKey].orEmpty()
        if (providerOrder.isNotBlank()) {
            return LyricsProviderRegistry.getOrderedProviders(providerOrder)
        }

        return LyricsProviderRegistry.getDefaultProviderOrder()
            .mapNotNull { LyricsProviderRegistry.getProviderByName(it) }
    }

    companion object {
        private const val TAG = "LyricsHelper"

        // Lyrics are a few KB of text each; three entries meant re-fetching after skipping
        // back two tracks. The Room LyricsEntity table is still the durable cache.
        private const val MAX_CACHE_SIZE = 30
    }
}

data class LyricsResult(
    val providerName: String,
    val lyrics: String,
)

data class LyricsWithProvider(
    val lyrics: String,
    val provider: String,
)
