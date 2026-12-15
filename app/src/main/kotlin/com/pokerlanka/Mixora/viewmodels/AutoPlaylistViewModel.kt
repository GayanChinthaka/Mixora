/**
 * Mixora Project (C) 2026
 * Author : Gayan Chinthaka
 * Company: Pokerlanka
 */

package com.pokerlanka.mixora.viewmodels

import android.content.Context
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pokerlanka.mixora.constants.HideExplicitKey
import com.pokerlanka.mixora.constants.HideVideoSongsKey
import com.pokerlanka.mixora.constants.SongSortDescendingKey
import com.pokerlanka.mixora.constants.SongSortType
import com.pokerlanka.mixora.constants.SongSortTypeKey
import com.pokerlanka.mixora.db.MusicDatabase
import com.pokerlanka.mixora.db.entities.Song
import com.pokerlanka.mixora.extensions.filterExplicit
import com.pokerlanka.mixora.extensions.filterVideoSongs
import com.pokerlanka.mixora.extensions.toEnum
import com.pokerlanka.mixora.utils.SyncUtils
import com.pokerlanka.mixora.utils.dataStore
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class AutoPlaylistViewModel
@Inject
constructor(
    @ApplicationContext context: Context,
    private val database: MusicDatabase,
    savedStateHandle: SavedStateHandle,
    private val syncUtils: SyncUtils,
) : ViewModel() {
    val playlist = savedStateHandle.get<String>("playlist")!!

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing = _isRefreshing.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val likedSongs =
        context.dataStore.data
            .map {
                Triple(
                    it[SongSortTypeKey].toEnum(SongSortType.CREATE_DATE) to (it[SongSortDescendingKey]
                        ?: true),
                    it[HideExplicitKey] ?: false,
                    it[HideVideoSongsKey] ?: false
                )
            }
            .distinctUntilChanged()
            .flatMapLatest { (sortDesc, hideExplicit, hideVideoSongs) ->
                val (sortType, descending) = sortDesc
                when (playlist) {
                    "liked" -> database.likedSongs(sortType, descending)
                        .map { it.filterExplicit(hideExplicit).filterVideoSongs(hideVideoSongs) }

                    "downloaded" -> database.downloadedSongs(sortType, descending)
                        .map { it.filterExplicit(hideExplicit).filterVideoSongs(hideVideoSongs) }

                    "uploaded" -> database.uploadedSongs(sortType, descending)
                        .map { it.filterExplicit(hideExplicit).filterVideoSongs(hideVideoSongs) }

                    else -> kotlinx.coroutines.flow.flowOf(emptyList())
                }
            }
            .stateIn(viewModelScope, kotlinx.coroutines.flow.SharingStarted.Lazily, emptyList())

    fun syncLikedSongs() {
        viewModelScope.launch(Dispatchers.IO) { syncUtils.syncLikedSongs() }
    }

    fun trySyncLikedSongs() {
        syncUtils.trySyncLikedSongs()
    }

    fun syncUploadedSongs() {
        viewModelScope.launch(Dispatchers.IO) { syncUtils.syncUploadedSongs() }
    }

    fun trySyncUploadedSongs() {
        syncUtils.trySyncUploadedSongs()
    }

    fun removeSong(song: Song, context: Context) {
        viewModelScope.launch(Dispatchers.IO) {
            when (playlist) {
                "liked" -> {
                    val s = song.song.toggleLike()
                    database.query { update(s) }
                    syncUtils.likeSong(s)
                }
                "downloaded" -> {
                    androidx.media3.exoplayer.offline.DownloadService.sendRemoveDownload(
                        context,
                        com.pokerlanka.mixora.playback.ExoDownloadService::class.java,
                        song.song.id,
                        false,
                    )
                }
            }
        }
    }

    fun removeSongs(songs: List<Song>, context: Context) {
        viewModelScope.launch(Dispatchers.IO) {
            when (playlist) {
                "liked" -> {
                    database.query {
                        songs.forEach { song ->
                            val s = song.song.toggleLike()
                            update(s)
                            syncUtils.likeSong(s)
                        }
                    }
                }
                "downloaded" -> {
                    songs.forEach { song ->
                        androidx.media3.exoplayer.offline.DownloadService.sendRemoveDownload(
                            context,
                            com.pokerlanka.mixora.playback.ExoDownloadService::class.java,
                            song.song.id,
                            false,
                        )
                    }
                }
            }
        }
    }

    fun refresh() {
        viewModelScope.launch(Dispatchers.IO) {
            _isRefreshing.value = true
            when (playlist) {
                "liked" -> syncUtils.syncLikedSongsSuspend()
                "uploaded" -> syncUtils.syncUploadedSongsSuspend()
            }
            _isRefreshing.value = false
        }
    }
}
