/**
 * Mixora Project (C) 2026
 * Author : Gayan Chinthaka
 * Company: Pokerlanka
 */

package com.pokerlanka.mixora.viewmodels

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pokerlanka.innertube.YouTube
import com.pokerlanka.innertube.models.AlbumItem
import com.pokerlanka.innertube.models.ArtistItem
import com.pokerlanka.innertube.models.PlaylistItem
import com.pokerlanka.innertube.models.SearchSuggestions
import com.pokerlanka.innertube.models.SongItem
import com.pokerlanka.innertube.models.WatchEndpoint
import com.pokerlanka.innertube.models.YTItem
import com.pokerlanka.innertube.models.filterExplicit
import com.pokerlanka.innertube.models.filterVideoSongs
import com.pokerlanka.innertube.utils.YouTubeUrlParser
import com.pokerlanka.mixora.constants.HideExplicitKey
import com.pokerlanka.mixora.constants.HideVideoSongsKey
import com.pokerlanka.mixora.constants.IncognitoModeKey
import com.pokerlanka.mixora.db.MusicDatabase
import com.pokerlanka.mixora.db.entities.SearchHistory
import com.pokerlanka.mixora.db.entities.Song
import com.pokerlanka.mixora.extensions.filterExplicit
import com.pokerlanka.mixora.extensions.filterVideoSongs
import com.pokerlanka.mixora.utils.dataStore
import com.pokerlanka.mixora.utils.get
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class OnlineSearchSuggestionViewModel
    @Inject
    constructor(
        @ApplicationContext val context: Context,
        database: MusicDatabase,
    ) : ViewModel() {
        val query = MutableStateFlow("")
        private val _viewState = MutableStateFlow(SearchSuggestionViewState())
        val viewState = _viewState.asStateFlow()

        init {
            viewModelScope.launch {
                query
                    .flatMapLatest { query ->
                        val isIncognito = context.dataStore.get(IncognitoModeKey, false)
                        val hideExplicit = context.dataStore.get(HideExplicitKey, false)
                        val hideVideoSongs = context.dataStore.get(HideVideoSongsKey, false)
                        if (query.isEmpty()) {
                            combine(
                                if (isIncognito) flowOf(emptyList<SearchHistory>()) else database.searchHistory(),
                                database.recentlyPlayedSongs(RECENT_SONGS_QUERY_LIMIT),
                            ) { history, recentSongs ->
                                SearchSuggestionViewState(
                                    history = history,
                                    recentSongs =
                                        recentSongs
                                            .filterExplicit(hideExplicit)
                                            .filterVideoSongs(hideVideoSongs)
                                            .take(RECENT_SONGS_SHOWN),
                                    isStart = true,
                                )
                            }
                        } else {
                            // Check if query is a YouTube URL
                            val parsedUrl = YouTubeUrlParser.parse(query)
                            if (parsedUrl != null) {
                                // Fetch content from YouTube URL
                                val parsedItem = fetchParsedUrlItem(parsedUrl)
                                if (isIncognito) {
                                    flowOf(
                                        SearchSuggestionViewState(
                                            history = emptyList(),
                                            suggestions = emptyList(),
                                            items = parsedItem?.let { listOf(it) } ?: emptyList(),
                                            parsedUrlItem = parsedItem,
                                            isUrlQuery = true,
                                        )
                                    )
                                } else {
                                    database
                                        .searchHistory(query)
                                        .map { it.take(3) }
                                        .map { history ->
                                            SearchSuggestionViewState(
                                                history = history,
                                                suggestions = emptyList(),
                                                items = parsedItem?.let { listOf(it) } ?: emptyList(),
                                                parsedUrlItem = parsedItem,
                                                isUrlQuery = true,
                                            )
                                        }
                                }
                            } else {
                                // Matches from the library need no network, so they show at once.
                                // The previous online results stay until the new ones arrive.
                                val previous = _viewState.value.takeUnless { it.isUrlQuery }
                                val online =
                                    flow {
                                        emit(
                                            SearchSuggestions(
                                                queries = previous?.suggestions.orEmpty(),
                                                recommendedItems = previous?.items.orEmpty(),
                                            ),
                                        )
                                        emit(
                                            YouTube.searchSuggestions(query).getOrNull()
                                                ?: SearchSuggestions(emptyList(), emptyList()),
                                        )
                                    }

                                combine(
                                    if (isIncognito) flowOf(emptyList<SearchHistory>()) else database.searchHistory(query),
                                    database.searchKeptSongs(query.trim(), LIBRARY_SONGS_QUERY_LIMIT),
                                    online,
                                ) { allHistory, keptSongs, result ->
                                    val history = allHistory.take(3)
                                    val librarySongs =
                                        keptSongs
                                            .filterExplicit(hideExplicit)
                                            .filterVideoSongs(hideVideoSongs)
                                            .take(LIBRARY_SONGS_SHOWN)
                                    SearchSuggestionViewState(
                                        history = history,
                                        suggestions =
                                            result.queries.filter { suggestionQuery ->
                                                history.none { it.query == suggestionQuery }
                                            },
                                        items =
                                            result.recommendedItems
                                                .distinctBy { it.id }
                                                .filterExplicit(hideExplicit)
                                                .filterVideoSongs(hideVideoSongs)
                                                .filter { item -> librarySongs.none { it.id == item.id } },
                                        librarySongs = librarySongs,
                                    )
                                }
                            }
                        }
                    }.collect {
                        _viewState.value = it
                    }
            }
        }

        private suspend fun fetchParsedUrlItem(parsedUrl: YouTubeUrlParser.ParsedUrl): YTItem? =
            when (parsedUrl) {
                is YouTubeUrlParser.ParsedUrl.Video -> {
                    // Use next() to get the song details from a video ID
                    YouTube
                        .next(WatchEndpoint(videoId = parsedUrl.id))
                        .getOrNull()
                        ?.items
                        ?.firstOrNull()
                }

                is YouTubeUrlParser.ParsedUrl.Playlist -> {
                    // Fetch playlist details
                    YouTube
                        .playlist(parsedUrl.id)
                        .getOrNull()
                        ?.playlist
                }

                is YouTubeUrlParser.ParsedUrl.Album -> {
                    // For albums, we need to get the browseId from the playlist
                    // First, try to get the album page
                    val albumResult = YouTube.album("MPREb_${parsedUrl.id}")
                    if (albumResult.isSuccess) {
                        albumResult.getOrNull()?.album
                    } else {
                        // If that fails, treat it as a playlist
                        YouTube
                            .playlist(parsedUrl.id)
                            .getOrNull()
                            ?.playlist
                    }
                }

                is YouTubeUrlParser.ParsedUrl.Artist -> {
                    // Fetch artist details
                    if (parsedUrl.id.startsWith("MPRE")) {
                        // It's a browse ID
                        YouTube
                            .artist(parsedUrl.id)
                            .getOrNull()
                            ?.artist
                    } else {
                        // It's a channel ID, we need to find the browse ID
                        // For now, try using the channel ID as browse ID
                        YouTube
                            .artist(parsedUrl.id)
                            .getOrNull()
                            ?.artist
                    }
                }
            }

        private companion object {
            const val RECENT_SONGS_SHOWN = 12
            const val LIBRARY_SONGS_SHOWN = 3

            // Larger than what is shown, because explicit and video songs can be filtered out after.
            const val RECENT_SONGS_QUERY_LIMIT = 40
            const val LIBRARY_SONGS_QUERY_LIMIT = 20
        }
    }

data class SearchSuggestionViewState(
    val history: List<SearchHistory> = emptyList(),
    val suggestions: List<String> = emptyList(),
    val items: List<YTItem> = emptyList(),
    val parsedUrlItem: YTItem? = null,
    val isUrlQuery: Boolean = false,
    val recentSongs: List<Song> = emptyList(),
    val librarySongs: List<Song> = emptyList(),
    /** True before the first letter is typed. */
    val isStart: Boolean = false,
)
