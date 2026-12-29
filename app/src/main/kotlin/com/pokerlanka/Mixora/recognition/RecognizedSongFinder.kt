/**
 * Mixora Project (C) 2026
 * Author : Gayan Chinthaka
 * Company: Pokerlanka
 */

package com.pokerlanka.mixora.recognition

import com.pokerlanka.innertube.YouTube
import com.pokerlanka.innertube.YouTube.SearchFilter.Companion.FILTER_SONG
import com.pokerlanka.innertube.models.SongItem
import com.pokerlanka.innertube.models.filterVideoSongs
import com.pokerlanka.mixora.playback.VoiceSearchMatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

/** Finds the song that was recognized on YouTube Music, so that it can be played at once. */
object RecognizedSongFinder {
    private const val MIN_TITLE_SCORE = 0.6

    // A version in brackets, such as "(Live)", ranks just below the plain title.
    private const val WITHOUT_BRACKETS_FACTOR = 0.95

    private val BRACKETS_REGEX = Regex("""\([^)]*\)|\[[^]]*]""")
    private val JOINING_WORDS = setOf("and", "feat", "ft", "featuring", "with", "the", "x")

    /**
     * @return the best match, null inside a success when nothing is close enough, or a failure
     * when YouTube Music could not be reached.
     */
    suspend fun find(
        title: String,
        artist: String,
        hideVideoSongs: Boolean,
    ): Result<SongItem?> =
        coroutineScope {
            val query = "$title $artist"
            val songSearch = async { YouTube.search(query, FILTER_SONG) }
            // The right song is at times only in the top result, and not in the list of songs.
            val summarySearch = async { YouTube.searchSummary(query) }
            val songs = songSearch.await()
            val summary = summarySearch.await()

            if (songs.isFailure && summary.isFailure) {
                return@coroutineScope Result.failure(songs.exceptionOrNull()!!)
            }

            val candidates =
                songs.getOrNull()?.items.orEmpty() +
                    summary.getOrNull()?.summaries.orEmpty().flatMap { it.items }

            Result.success(
                pickBest(
                    title = title,
                    artist = artist,
                    candidates = candidates.filterIsInstance<SongItem>().filterVideoSongs(hideVideoSongs),
                ),
            )
        }

    /** The candidate by the same artist with the closest title. The first one wins a tie. */
    internal fun pickBest(
        title: String,
        artist: String,
        candidates: List<SongItem>,
    ): SongItem? =
        candidates
            .filter { candidate -> isSameArtist(artist, candidate.artists.map { it.name }) }
            .map { candidate -> candidate to titleScore(title, candidate.title) }
            .filter { (_, score) -> score >= MIN_TITLE_SCORE }
            .maxByOrNull { (_, score) -> score }
            ?.first

    private fun titleScore(
        wanted: String,
        found: String,
    ): Double =
        maxOf(
            overlap(wanted, found),
            overlap(withoutBrackets(wanted), withoutBrackets(found)) * WITHOUT_BRACKETS_FACTOR,
        )

    private fun withoutBrackets(text: String): String = BRACKETS_REGEX.replace(text, " ")

    /** How much two titles share: 1.0 for the same words, 0.0 for none. */
    private fun overlap(
        first: String,
        second: String,
    ): Double {
        val firstTokens = VoiceSearchMatcher.tokenize(first)
        val secondTokens = VoiceSearchMatcher.tokenize(second)
        if (firstTokens.isEmpty() || secondTokens.isEmpty()) return 0.0
        val shared =
            firstTokens.count { it.isLike(secondTokens) } + secondTokens.count { it.isLike(firstTokens) }
        return shared.toDouble() / (firstTokens.size + secondTokens.size)
    }

    private fun isSameArtist(
        wanted: String,
        found: List<String>,
    ): Boolean {
        val foundTokens = VoiceSearchMatcher.tokenize(found.joinToString(" ")) - JOINING_WORDS
        return (VoiceSearchMatcher.tokenize(wanted) - JOINING_WORDS).any { it.isLike(foundTokens) }
    }

    private fun String.isLike(others: Set<String>): Boolean =
        others.any { it == this || VoiceSearchMatcher.jaroWinkler(this, it) >= VoiceSearchMatcher.FUZZY_THRESHOLD }
}
