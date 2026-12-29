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
import com.pokerlanka.innertube.models.PlaylistItem
import com.pokerlanka.innertube.models.SongItem
import com.pokerlanka.innertube.models.filterExplicit
import com.pokerlanka.innertube.models.filterVideoSongs
import com.pokerlanka.innertube.pages.BrowseResult
import com.pokerlanka.mixora.constants.HideExplicitKey
import com.pokerlanka.mixora.constants.HideVideoSongsKey
import com.pokerlanka.mixora.constants.HideYoutubeShortsKey
import com.pokerlanka.mixora.utils.ChartsCache
import com.pokerlanka.mixora.utils.dataStore
import com.pokerlanka.mixora.utils.get
import com.pokerlanka.mixora.utils.reportException
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** A song with its place in the chart, which it keeps when songs above it are hidden. */
data class RankedSong(
    val rank: Int,
    val song: SongItem,
)

/** [topSongs] are the songs of [topChart], and null while they load. */
data class ChartsContent(
    val topChart: PlaylistItem?,
    val topSongs: List<RankedSong>?,
    private val allShelves: List<BrowseResult.Item>,
) {
    val showsTopSongs = topChart != null && (topSongs == null || topSongs.isNotEmpty())

    /** The other charts. The top chart is among them only when its songs are not shown. */
    val shelves: List<BrowseResult.Item> =
        if (showsTopSongs) {
            allShelves
                .map { shelf -> shelf.copy(items = shelf.items.filterNot { it.id == topChart?.id }) }
                .filter { it.items.isNotEmpty() }
        } else {
            allShelves
        }
}

@HiltViewModel
class ChartsViewModel
@Inject
constructor(
    @ApplicationContext private val context: Context,
    private val chartsCache: ChartsCache,
) : ViewModel() {
    private val _content = MutableStateFlow(chartsCache.current?.let(::contentOf))
    val content = _content.asStateFlow()

    private val _loadFailed = MutableStateFlow(false)
    val loadFailed = _loadFailed.asStateFlow()

    init {
        load()
    }

    fun load() {
        _loadFailed.value = false
        viewModelScope.launch {
            val content =
                chartsCache
                    .charts()
                    .onFailure(::reportException)
                    .getOrNull()
                    ?.let(::contentOf)
            if (content == null) {
                _loadFailed.value = true
                return@launch
            }
            _content.value = content

            val topChart = content.topChart ?: return@launch
            val hideExplicit = context.dataStore.get(HideExplicitKey, false)
            val hideVideoSongs = context.dataStore.get(HideVideoSongsKey, false)
            val songs =
                chartsCache
                    .songs(topChart.id)
                    .onFailure(::reportException)
                    .getOrNull()
                    .orEmpty()
            val visibleIds =
                songs
                    .filterExplicit(hideExplicit)
                    .filterVideoSongs(hideVideoSongs)
                    .mapTo(HashSet()) { it.id }
            _content.value =
                content.copy(
                    topSongs =
                        songs
                            .mapIndexed { index, song -> RankedSong(index + 1, song) }
                            .filter { it.song.id in visibleIds },
                )
        }
    }

    private fun contentOf(charts: BrowseResult): ChartsContent {
        val shelves = charts.visibleShelves(context)
        val playlists =
            shelves
                .map { it.items.filterIsInstance<PlaylistItem>() }
                .firstOrNull { it.isNotEmpty() }
                .orEmpty()
        // YouTube ends this shelf with the chart of the day and then the one of the week, in every country.
        val topChart = playlists.getOrNull(playlists.size - 2) ?: playlists.lastOrNull()
        return ChartsContent(topChart = topChart, topSongs = null, allShelves = shelves)
    }
}

/** The shelves that have something left after the content settings. */
private fun BrowseResult.visibleShelves(context: Context): List<BrowseResult.Item> =
    filterExplicit(context.dataStore.get(HideExplicitKey, false))
        .filterVideoSongs(context.dataStore.get(HideVideoSongsKey, false))
        .filterYoutubeShorts(context.dataStore.get(HideYoutubeShortsKey, false))
        .items
        .filter { it.items.isNotEmpty() }
