/**
 * Mixora Project (C) 2026
 * OuterTune Project Copyright (C) 2025
 * Author : Gayan Chinthaka
 * Company: Pokerlanka
 */

package com.pokerlanka.mixora.utils

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import com.pokerlanka.innertube.YouTube
import com.pokerlanka.innertube.models.AlbumItem
import com.pokerlanka.innertube.models.ArtistItem
import com.pokerlanka.innertube.models.PlaylistItem
import com.pokerlanka.innertube.models.PodcastItem
import com.pokerlanka.innertube.models.SongItem
import com.pokerlanka.innertube.utils.completed
import com.pokerlanka.innertube.utils.parseCookieString
import com.pokerlanka.mixora.constants.AccountChannelHandleKey
import com.pokerlanka.mixora.constants.AccountEmailKey
import com.pokerlanka.mixora.constants.AccountNameKey
import com.pokerlanka.mixora.constants.DataSyncIdKey
import com.pokerlanka.mixora.constants.IncognitoModeKey
import com.pokerlanka.mixora.constants.InnerTubeCookieKey
import com.pokerlanka.mixora.constants.LastFullSyncKey
import com.pokerlanka.mixora.constants.LastSyncedAccountKey
import com.pokerlanka.mixora.constants.SYNC_COOLDOWN
import com.pokerlanka.mixora.constants.YtmSyncKey
import com.pokerlanka.mixora.db.MusicDatabase
import com.pokerlanka.mixora.db.entities.AlbumEntity
import com.pokerlanka.mixora.db.entities.ArtistEntity
import com.pokerlanka.mixora.db.entities.PendingSyncEntity
import com.pokerlanka.mixora.db.entities.PendingSyncType
import com.pokerlanka.mixora.db.entities.PlaylistEntity
import com.pokerlanka.mixora.db.entities.PlaylistSongMap
import com.pokerlanka.mixora.db.entities.PodcastEntity
import com.pokerlanka.mixora.db.entities.SetVideoIdEntity
import com.pokerlanka.mixora.db.entities.SongEntity
import com.pokerlanka.mixora.extensions.collectLatest
import com.pokerlanka.mixora.extensions.isInternetConnected
import com.pokerlanka.mixora.extensions.isSyncEnabled
import com.pokerlanka.mixora.models.toMediaMetadata
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.time.LocalDateTime
import java.time.ZoneOffset
import javax.inject.Inject
import javax.inject.Singleton
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

sealed class SyncOperation {
    data object FullSync : SyncOperation()
    data object FlushPending : SyncOperation()
    data object LikedSongs : SyncOperation()
    data object LibrarySongs : SyncOperation()
    data object UploadedSongs : SyncOperation()
    data object LikedAlbums : SyncOperation()
    data object UploadedAlbums : SyncOperation()
    data object ArtistsSubscriptions : SyncOperation()
    data object PodcastSubscriptions : SyncOperation()
    data object EpisodesForLater : SyncOperation()
    data object SavedPlaylists : SyncOperation()
    data object AutoSyncPlaylists : SyncOperation()
    data class SinglePlaylist(val browseId: String, val playlistId: String) : SyncOperation()
    data class LikeSong(val song: SongEntity) : SyncOperation()
    data class SetSongInLibrary(val songId: String, val addToLibrary: Boolean, val feedbackToken: String? = null) : SyncOperation()
    data class LikeAlbum(val album: AlbumEntity) : SyncOperation()
    data class SubscribeArtist(val artist: ArtistEntity) : SyncOperation()
    data class LikePlaylist(val playlist: PlaylistEntity) : SyncOperation()
    data class SubscribeChannel(val channelId: String, val subscribe: Boolean) : SyncOperation()
    data class SavePodcast(val podcastId: String, val save: Boolean) : SyncOperation()
    data class SaveEpisode(val episodeId: String, val save: Boolean, val setVideoId: String?) : SyncOperation()
    data object CleanupDuplicates : SyncOperation()
    data object ClearAllSynced : SyncOperation()
    data object ClearPodcastData : SyncOperation()
}

sealed class SyncStatus {
    data object Idle : SyncStatus()
    data object Syncing : SyncStatus()
    data class Error(val message: String) : SyncStatus()
    data object Completed : SyncStatus()
}

data class SyncState(
    val overallStatus: SyncStatus = SyncStatus.Idle,
    val likedSongs: SyncStatus = SyncStatus.Idle,
    val librarySongs: SyncStatus = SyncStatus.Idle,
    val uploadedSongs: SyncStatus = SyncStatus.Idle,
    val likedAlbums: SyncStatus = SyncStatus.Idle,
    val uploadedAlbums: SyncStatus = SyncStatus.Idle,
    val artists: SyncStatus = SyncStatus.Idle,
    val playlists: SyncStatus = SyncStatus.Idle,
    val currentOperation: String = ""
)

@Singleton
class SyncUtils @Inject constructor(
    @ApplicationContext private val context: Context,
    private val database: MusicDatabase,
) {
    private val exceptionHandler = CoroutineExceptionHandler { _, throwable ->
        if (throwable !is CancellationException) {
            Timber.e(throwable, "Sync coroutine exception")
        }
    }

    private val syncJob = SupervisorJob()
    private val syncScope = CoroutineScope(Dispatchers.IO + syncJob + exceptionHandler)

    private val syncChannel = Channel<SyncOperation>(Channel.BUFFERED)
    private var processingJob: Job? = null
    private val syncExecutionMutex = Mutex()
    private val queuedOperationKeys = ConcurrentHashMap.newKeySet<String>()

    private val _syncState = MutableStateFlow(SyncState())
    val syncState: StateFlow<SyncState> = _syncState.asStateFlow()

    @Volatile private var cachedLastSyncEpoch: Long = 0L
    private val lastCategorySyncAtMs = ConcurrentHashMap<String, Long>()
    private val pendingMutationMutex = Mutex()
    private val playlistsBeingModified = ConcurrentHashMap<String, AtomicInteger>()
    private val playlistEditMutex = Mutex()
    private var lastPlaylistEditAtMs = 0L

    companion object {
        private const val MAX_RETRIES = 3
        private const val INITIAL_RETRY_DELAY_MS = 1000L
        private const val DB_OPERATION_DELAY_MS = 50L
        private const val PLAYLIST_EDIT_THROTTLE_MS = 500L
        private const val CATEGORY_SYNC_COOLDOWN_MS = 5 * 60 * 1000L
    }
    private fun markPlaylistModifying(playlistId: String) {
        playlistsBeingModified.getOrPut(playlistId) { AtomicInteger(0) }.incrementAndGet()
    }

    private fun unmarkPlaylistModifying(playlistId: String) {
        playlistsBeingModified[playlistId]?.let { counter ->
            if (counter.decrementAndGet() <= 0) playlistsBeingModified.remove(playlistId)
        }
    }

    private fun isPlaylistBeingModified(playlistId: String): Boolean =
        (playlistsBeingModified[playlistId]?.get() ?: 0) > 0

    private suspend fun runQueuedPlaylistEdit(block: suspend () -> Unit) {
        playlistEditMutex.withLock {
            val remainingDelay = PLAYLIST_EDIT_THROTTLE_MS -
                (System.currentTimeMillis() - lastPlaylistEditAtMs)
            if (remainingDelay > 0) delay(remainingDelay)
            try {
                block()
            } finally {
                lastPlaylistEditAtMs = System.currentTimeMillis()
            }
        }
    }

    init {
        syncScope.launch {
            val loaded = context.dataStore.get(LastFullSyncKey, 0L)
            cachedLastSyncEpoch = maxOf(cachedLastSyncEpoch, loaded)
        }

        registerConnectivityCallback()
        startProcessingQueue()
    }

    private fun registerConnectivityCallback() {
        runCatching {
            val connectivityManager =
                context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
            val request = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            connectivityManager.registerNetworkCallback(
                request,
                object : ConnectivityManager.NetworkCallback() {
                    override fun onAvailable(network: Network) {
                        syncScope.launch {
                            if (isAutoSyncEnabled() && database.pendingSyncDao.count() > 0) {
                                enqueue(SyncOperation.FlushPending)
                            }
                        }
                    }
                },
            )
        }.onFailure { e ->
            Timber.w(e, "Could not register connectivity callback in SyncUtils")
        }
    }

    private fun startProcessingQueue() {
        processingJob = syncScope.launch {
            for (operation in syncChannel) {
                try {
                    if (operation.isCoveredByFullSync() && "full" in queuedOperationKeys) {
                        Timber.d("Skipping $operation because a full sync is queued or running")
                    } else {
                        syncExecutionMutex.withLock {
                            processOperation(operation)
                        }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Timber.e(e, "Error processing sync operation: $operation")
                } finally {
                    operation.coalescingKey()?.let(queuedOperationKeys::remove)
                }
            }
        }
    }

    private fun enqueue(operation: SyncOperation) {
        val key = operation.coalescingKey()
        if (key != null && !queuedOperationKeys.add(key)) {
            Timber.d("Skipping duplicate sync operation: $operation")
            return
        }
        syncScope.launch {
            try {
                syncChannel.send(operation)
            } catch (e: Exception) {
                key?.let(queuedOperationKeys::remove)
                throw e
            }
        }
    }

    private fun SyncOperation.coalescingKey(): String? = when (this) {
        SyncOperation.FullSync -> "full"
        SyncOperation.FlushPending -> "flushPending"
        SyncOperation.LikedSongs -> "likedSongs"
        SyncOperation.LibrarySongs -> "librarySongs"
        SyncOperation.UploadedSongs -> "uploadedSongs"
        SyncOperation.LikedAlbums -> "likedAlbums"
        SyncOperation.UploadedAlbums -> "uploadedAlbums"
        SyncOperation.ArtistsSubscriptions -> "artistsSubscriptions"
        SyncOperation.PodcastSubscriptions -> "podcastSubscriptions"
        SyncOperation.EpisodesForLater -> "episodesForLater"
        SyncOperation.SavedPlaylists -> "savedPlaylists"
        SyncOperation.AutoSyncPlaylists -> "autoSyncPlaylists"
        is SyncOperation.SinglePlaylist -> "playlist:$browseId"
        SyncOperation.CleanupDuplicates -> "cleanupDuplicates"
        SyncOperation.ClearAllSynced -> "clearAllSynced"
        SyncOperation.ClearPodcastData -> "clearPodcastData"
        is SyncOperation.LikeSong,
        is SyncOperation.SetSongInLibrary,
        is SyncOperation.LikeAlbum,
        is SyncOperation.SubscribeArtist,
        is SyncOperation.LikePlaylist,
        is SyncOperation.SubscribeChannel,
        is SyncOperation.SavePodcast,
        is SyncOperation.SaveEpisode,
        -> null
    }

    private fun SyncOperation.isCoveredByFullSync(): Boolean = when (this) {
        SyncOperation.LikedSongs,
        SyncOperation.LibrarySongs,
        SyncOperation.UploadedSongs,
        SyncOperation.LikedAlbums,
        SyncOperation.UploadedAlbums,
        SyncOperation.ArtistsSubscriptions,
        SyncOperation.PodcastSubscriptions,
        SyncOperation.EpisodesForLater,
        SyncOperation.SavedPlaylists,
        SyncOperation.AutoSyncPlaylists,
        is SyncOperation.SinglePlaylist,
        -> true
        else -> false
    }

    private suspend fun processOperation(operation: SyncOperation) {
        when (operation) {
            is SyncOperation.FullSync -> executeFullSync()
            is SyncOperation.FlushPending -> prepareBeforeSync()
            is SyncOperation.LikedSongs -> executeSyncLikedSongs()
            is SyncOperation.LibrarySongs -> executeSyncLibrarySongs()
            is SyncOperation.UploadedSongs -> executeSyncUploadedSongs()
            is SyncOperation.LikedAlbums -> executeSyncLikedAlbums()
            is SyncOperation.UploadedAlbums -> executeSyncUploadedAlbums()
            is SyncOperation.ArtistsSubscriptions -> executeSyncArtistsSubscriptions()
            is SyncOperation.PodcastSubscriptions -> executeSyncPodcastSubscriptions()
            is SyncOperation.EpisodesForLater -> executeSyncEpisodesForLater()
            is SyncOperation.SavedPlaylists -> executeSyncSavedPlaylists()
            is SyncOperation.AutoSyncPlaylists -> executeSyncAutoSyncPlaylists()
            is SyncOperation.SinglePlaylist -> executeSyncPlaylist(operation.browseId, operation.playlistId)
            is SyncOperation.LikeSong -> executeLikeSong(operation.song)
            is SyncOperation.SetSongInLibrary -> executeSetSongInLibrary(operation.songId, operation.addToLibrary, operation.feedbackToken)
            is SyncOperation.LikeAlbum -> executeLikeAlbum(operation.album)
            is SyncOperation.SubscribeArtist -> executeSubscribeArtist(operation.artist)
            is SyncOperation.LikePlaylist -> executeLikePlaylist(operation.playlist)
            is SyncOperation.SubscribeChannel -> executeSubscribeChannel(operation.channelId, operation.subscribe)
            is SyncOperation.SavePodcast -> executeSavePodcast(operation.podcastId, operation.save)
            is SyncOperation.SaveEpisode -> executeSaveEpisode(operation.episodeId, operation.save, operation.setVideoId)
            is SyncOperation.CleanupDuplicates -> executeCleanupDuplicatePlaylists()
            is SyncOperation.ClearAllSynced -> executeClearAllSyncedContent()
            is SyncOperation.ClearPodcastData -> executeClearPodcastData()
        }
    }

    private suspend fun isIncognito(): Boolean =
        try {
            context.dataStore.data.map { it[IncognitoModeKey] ?: false }.first()
        } catch (_: Exception) {
            false
        }

    private suspend fun isLoggedIn(): Boolean {
        if (isIncognito()) {
            return false
        }
        return try {
            val cookie = context.dataStore.data
                .map { it[InnerTubeCookieKey] }
                .first()
            cookie?.let { "SAPISID" in parseCookieString(it) } ?: false
        } catch (e: Exception) {
            Timber.e(e, "Error checking login status")
            false
        }
    }

    private suspend fun isAutoSyncPrefEnabled(): Boolean =
        try {
            context.dataStore.data.map { it[YtmSyncKey] ?: true }.first()
        } catch (e: Exception) {
            Timber.e(e, "Error checking auto-sync preference")
            false
        }

    private suspend fun isAutoSyncEnabled(): Boolean {
        if (!isLoggedIn()) return false
        return isAutoSyncPrefEnabled()
    }

    private fun recordPendingAndEnqueue(
        entityType: String,
        entityId: String,
        targetState: Boolean,
        extraParam: String? = null,
        operation: SyncOperation,
    ) {
        syncScope.launch {
            if (isIncognito()) return@launch
            val loggedIn = isLoggedIn()
            if (loggedIn && !isAutoSyncPrefEnabled()) return@launch

            pendingMutationMutex.withLock {
                database.pendingSyncDao.upsert(
                    PendingSyncEntity(
                        entityType = entityType,
                        entityId = entityId,
                        targetState = targetState,
                        extraParam = extraParam,
                    ),
                )
            }

            if (loggedIn && context.isInternetConnected()) {
                enqueue(operation)
            }
        }
    }

    private suspend fun <T> withRetry(
        maxRetries: Int = MAX_RETRIES,
        initialDelay: Long = INITIAL_RETRY_DELAY_MS,
        block: suspend () -> T
    ): Result<T> {
        var currentDelay = initialDelay
        repeat(maxRetries) { attempt ->
            try {
                return Result.success(block())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.w(e, "Attempt ${attempt + 1}/$maxRetries failed")
                if (attempt == maxRetries - 1) {
                    return Result.failure(e)
                }
                delay(currentDelay)
                currentDelay *= 2
            }
        }
        return Result.failure(Exception("Max retries exceeded"))
    }

    private fun updateState(update: SyncState.() -> SyncState) {
        _syncState.value = _syncState.value.update()
    }

    // Public API methods - Queue operations

    fun performFullSync() {
        enqueue(SyncOperation.FullSync)
    }

    suspend fun performFullSyncSuspend() {
        if (!isLoggedIn()) {
            Timber.w("Skipping full sync - user not logged in")
            return
        }
        syncExecutionMutex.withLock { executeFullSync() }
    }

    fun tryAutoSync() {
        syncScope.launch {
            if (!isAutoSyncEnabled() || !context.isInternetConnected()) {
                Timber.d("Skipping auto sync - auto-sync disabled, offline, or user not logged in")
                return@launch
            }

            val lastSync = context.dataStore.get(LastFullSyncKey, 0L)
            val effectiveLastSync = maxOf(lastSync, cachedLastSyncEpoch)
            val currentTime = LocalDateTime.now().toEpochSecond(ZoneOffset.UTC)
            if (effectiveLastSync > 0 && (currentTime - effectiveLastSync) < SYNC_COOLDOWN) {
                return@launch
            }

            enqueue(SyncOperation.FullSync)
        }
    }

    private fun trySyncCategory(key: String, operation: SyncOperation) {
        syncScope.launch {
            if (!isAutoSyncEnabled() || !context.isInternetConnected()) return@launch
            val lastSyncMs = lastCategorySyncAtMs[key] ?: 0L
            if (System.currentTimeMillis() - lastSyncMs < CATEGORY_SYNC_COOLDOWN_MS) {
                return@launch
            }
            enqueue(operation)
        }
    }

    fun trySyncLikedSongs() = trySyncCategory("likedSongs", SyncOperation.LikedSongs)
    fun trySyncLibrarySongs() = trySyncCategory("librarySongs", SyncOperation.LibrarySongs)
    fun trySyncUploadedSongs() = trySyncCategory("uploadedSongs", SyncOperation.UploadedSongs)
    fun trySyncLikedAlbums() = trySyncCategory("likedAlbums", SyncOperation.LikedAlbums)
    fun trySyncArtistsSubscriptions() = trySyncCategory("artistsSubscriptions", SyncOperation.ArtistsSubscriptions)
    fun trySyncSavedPlaylists() = trySyncCategory("savedPlaylists", SyncOperation.SavedPlaylists)

    fun resetSyncCooldowns() {
        lastCategorySyncAtMs.clear()
        cachedLastSyncEpoch = 0L
        syncScope.launch {
            context.safeDataStoreEdit { settings ->
                settings.remove(LastFullSyncKey)
            }
        }
    }

    fun runAllSyncs() {
        performFullSync()
    }

    fun flushPendingSync() {
        enqueue(SyncOperation.FlushPending)
    }

    suspend fun flushPendingSyncSuspend() {
        if (!isLoggedIn()) return
        syncExecutionMutex.withLock {
            prepareBeforeSync()
        }
    }

    fun likeSong(s: SongEntity) {
        if (s.isLocal) return
        recordPendingAndEnqueue(
            entityType = PendingSyncType.SONG_LIKE,
            entityId = s.id,
            targetState = s.liked,
            operation = SyncOperation.LikeSong(s),
        )
    }

    fun setSongInLibrary(songId: String, addToLibrary: Boolean, feedbackToken: String? = null) {
        recordPendingAndEnqueue(
            entityType = PendingSyncType.SONG_LIBRARY,
            entityId = songId,
            targetState = addToLibrary,
            extraParam = feedbackToken,
            operation = SyncOperation.SetSongInLibrary(songId, addToLibrary, feedbackToken),
        )
    }

    fun likeAlbum(album: AlbumEntity) {
        if (album.isLocal || album.playlistId.isNullOrBlank()) return
        recordPendingAndEnqueue(
            entityType = PendingSyncType.ALBUM_LIKE,
            entityId = album.id,
            targetState = album.bookmarkedAt != null,
            extraParam = album.playlistId,
            operation = SyncOperation.LikeAlbum(album),
        )
    }

    fun subscribeArtist(artist: ArtistEntity) {
        if (artist.isLocal) return
        recordPendingAndEnqueue(
            entityType = PendingSyncType.ARTIST_SUBSCRIBE,
            entityId = artist.id,
            targetState = artist.bookmarkedAt != null,
            extraParam = artist.channelId,
            operation = SyncOperation.SubscribeArtist(artist),
        )
    }

    fun likePlaylist(playlist: PlaylistEntity) {
        val browseId = playlist.browseId
        if (playlist.isLocal || browseId.isNullOrBlank()) return
        recordPendingAndEnqueue(
            entityType = PendingSyncType.PLAYLIST_LIKE,
            entityId = browseId,
            targetState = playlist.bookmarkedAt != null,
            extraParam = browseId,
            operation = SyncOperation.LikePlaylist(playlist),
        )
    }

    fun subscribeChannel(channelId: String, subscribe: Boolean) {
        if (channelId.isBlank()) return
        recordPendingAndEnqueue(
            entityType = PendingSyncType.CHANNEL_SUBSCRIBE,
            entityId = channelId,
            targetState = subscribe,
            operation = SyncOperation.SubscribeChannel(channelId, subscribe),
        )
    }

    fun savePodcast(podcastId: String, save: Boolean) {
        Timber.d("[PODCAST_TOGGLE] SyncUtils.savePodcast called: podcastId=$podcastId, save=$save")
        recordPendingAndEnqueue(
            entityType = PendingSyncType.PODCAST_SAVE,
            entityId = podcastId,
            targetState = save,
            operation = SyncOperation.SavePodcast(podcastId, save),
        )
    }

    fun saveEpisode(episodeId: String, save: Boolean, setVideoId: String? = null) {
        recordPendingAndEnqueue(
            entityType = PendingSyncType.EPISODE_SAVE,
            entityId = episodeId,
            targetState = save,
            extraParam = setVideoId,
            operation = SyncOperation.SaveEpisode(episodeId, save, setVideoId),
        )
    }

    fun syncLikedSongs() {
        enqueue(SyncOperation.LikedSongs)
    }

    fun syncLibrarySongs() {
        enqueue(SyncOperation.LibrarySongs)
    }

    fun syncUploadedSongs() {
        enqueue(SyncOperation.UploadedSongs)
    }

    fun syncLikedAlbums() {
        enqueue(SyncOperation.LikedAlbums)
    }

    fun syncUploadedAlbums() {
        enqueue(SyncOperation.UploadedAlbums)
    }

    fun syncArtistsSubscriptions() {
        enqueue(SyncOperation.ArtistsSubscriptions)
    }

    fun syncSavedPlaylists() {
        enqueue(SyncOperation.SavedPlaylists)
    }

    fun syncAutoSyncPlaylists() {
        enqueue(SyncOperation.AutoSyncPlaylists)
    }

    fun syncAllAlbums() {
        enqueue(SyncOperation.LikedAlbums)
        enqueue(SyncOperation.UploadedAlbums)
    }

    fun syncAllArtists() {
        enqueue(SyncOperation.ArtistsSubscriptions)
    }

    fun syncPodcastSubscriptions() {
        enqueue(SyncOperation.PodcastSubscriptions)
    }

    fun syncEpisodesForLater() {
        enqueue(SyncOperation.EpisodesForLater)
    }

    fun cleanupDuplicatePlaylists() {
        enqueue(SyncOperation.CleanupDuplicates)
    }

    fun clearAllSyncedContent() {
        enqueue(SyncOperation.ClearAllSynced)
    }

    fun clearPodcastData() {
        enqueue(SyncOperation.ClearPodcastData)
    }

    // Suspend versions for direct calls

    suspend fun syncLikedSongsSuspend() = syncExecutionMutex.withLock { executeSyncLikedSongs() }
    suspend fun syncLibrarySongsSuspend() = syncExecutionMutex.withLock { executeSyncLibrarySongs() }
    suspend fun syncUploadedSongsSuspend() = syncExecutionMutex.withLock { executeSyncUploadedSongs() }
    suspend fun syncLikedAlbumsSuspend() = syncExecutionMutex.withLock { executeSyncLikedAlbums() }
    suspend fun syncUploadedAlbumsSuspend() = syncExecutionMutex.withLock { executeSyncUploadedAlbums() }
    suspend fun syncArtistsSubscriptionsSuspend() = syncExecutionMutex.withLock { executeSyncArtistsSubscriptions() }
    suspend fun syncPodcastSubscriptionsSuspend() = syncExecutionMutex.withLock { executeSyncPodcastSubscriptions() }
    suspend fun syncEpisodesForLaterSuspend() = syncExecutionMutex.withLock { executeSyncEpisodesForLater() }
    suspend fun syncSavedPlaylistsSuspend() = syncExecutionMutex.withLock { executeSyncSavedPlaylists() }
    suspend fun syncAutoSyncPlaylistsSuspend() = syncExecutionMutex.withLock { executeSyncAutoSyncPlaylists() }
    suspend fun cleanupDuplicatePlaylistsSuspend() = syncExecutionMutex.withLock { executeCleanupDuplicatePlaylists() }
    suspend fun clearAllSyncedContentSuspend() = syncExecutionMutex.withLock { executeClearAllSyncedContent() }

    suspend fun clearAllLibraryData() = withContext(Dispatchers.IO) {
        Timber.d("[LOGOUT_CLEAR] Starting complete library data cleanup")
        try {
            updateState {
                copy(
                    overallStatus = SyncStatus.Syncing,
                    currentOperation = "Clearing all library data"
                )
            }

            // Clear podcast data first (subscribed podcasts + saved episodes)
            Timber.d("[LOGOUT_CLEAR] Clearing podcast data")
            executeClearPodcastData()

            // Clear history
            Timber.d("[LOGOUT_CLEAR] Clearing listen history and search history")
            database.clearListenHistory()
            database.clearSearchHistory()

            // Clear all tables using Room's transaction layer to ensure proper
            // InvalidationTracker notifications and avoid direct SQLite access
            // that could bypass Room's connection management.
            database.withTransaction {
                // Get all user tables from the database (auto-detect)
                val allTables = getAllUserTables()
                Timber.d("[LOGOUT_CLEAR] Found ${allTables.size} tables: $allTables")

                // Tables to skip (system tables and tables we handle specially)
                val skipTables = setOf(
                    "android_metadata",
                    "room_master_table",
                    "sqlite_sequence",
                    "search_history",  // Already cleared above
                    "listen_history"   // Already cleared above
                )

                // Tables with foreign key references - delete these first (mapping tables)
                val mappingTables = listOf(
                    "playlist_song_map",
                    "song_album_map",
                    "song_artist_map",
                    "album_artist_map",
                    "related_song_map"
                )

                // Delete mapping tables first
                Timber.d("[LOGOUT_CLEAR] Deleting mapping tables")
                for (table in mappingTables) {
                    if (table in allTables) {
                        safeDeleteTable(table)
                    }
                }

                // Delete all other tables except song (handled specially to keep downloads)
                Timber.d("[LOGOUT_CLEAR] Deleting remaining tables")
                for (table in allTables) {
                    if (table in skipTables || table in mappingTables || table == "song") {
                        continue
                    }
                    safeDeleteTable(table)
                }

                // Finally, delete songs but keep downloaded ones
                if ("song" in allTables) {
                    Timber.d("[LOGOUT_CLEAR] Deleting songs (keeping downloaded)")
                    safeRawQuery("DELETE FROM song WHERE dateDownload IS NULL")
                }
            }

            updateState {
                copy(
                    overallStatus = SyncStatus.Idle,
                    currentOperation = ""
                )
            }

            Timber.d("[LOGOUT_CLEAR] All library data cleared successfully")
        } catch (e: Exception) {
            Timber.e(e, "[LOGOUT_CLEAR] Error clearing library data")
            throw e
        }
    }

    private fun getAllUserTables(): List<String> {
        val tables = mutableListOf<String>()
        try {
            database.openHelper.writableDatabase.query(
                "SELECT name FROM sqlite_master WHERE type='table' AND name NOT LIKE 'sqlite_%'"
            ).use { cursor ->
                while (cursor.moveToNext()) {
                    tables.add(cursor.getString(0))
                }
            }
        } catch (e: Exception) {
            Timber.e(e, "[LOGOUT_CLEAR] Error getting table list")
        }
        return tables
    }

    private fun safeDeleteTable(tableName: String) {
        try {
            database.raw(androidx.sqlite.db.SimpleSQLiteQuery("DELETE FROM $tableName"))
            Timber.d("[LOGOUT_CLEAR] Cleared table: $tableName")
        } catch (e: Exception) {
            Timber.w("[LOGOUT_CLEAR] Table $tableName error: ${e.message}")
        }
    }

    private fun safeRawQuery(query: String) {
        try {
            database.raw(androidx.sqlite.db.SimpleSQLiteQuery(query))
            Timber.d("[LOGOUT_CLEAR] Executed: $query")
        } catch (e: Exception) {
            Timber.w("[LOGOUT_CLEAR] Query failed: $query - ${e.message}")
        }
    }

    suspend fun syncAllAlbumsSuspend() {
        syncExecutionMutex.withLock {
            executeSyncLikedAlbums()
            executeSyncUploadedAlbums()
        }
    }

    suspend fun syncAllArtistsSuspend() {
        syncExecutionMutex.withLock { executeSyncArtistsSubscriptions() }
    }

    // Private execution methods

    private suspend fun resolveCurrentAccountId(): String? {
        val prefs = context.dataStore.data.first()
        val email = prefs[AccountEmailKey]?.trim()?.lowercase()?.takeIf { it.isNotBlank() }
        if (email != null) return email

        val handle = prefs[AccountChannelHandleKey]?.trim()?.lowercase()?.takeIf { it.isNotBlank() }
        if (handle != null) return handle

        val dataSyncId = prefs[DataSyncIdKey]?.trim()?.takeIf { it.isNotBlank() }
        if (dataSyncId != null) return dataSyncId

        val name = prefs[AccountNameKey]?.trim()?.takeIf { it.isNotBlank() }
        if (name != null) return name

        return YouTube.accountInfo().getOrNull()?.let { info ->
            val resolved =
                info.email?.trim()?.lowercase()?.takeIf { it.isNotBlank() }
                    ?: info.channelHandle?.trim()?.lowercase()?.takeIf { it.isNotBlank() }
                    ?: info.name.trim().takeIf { it.isNotBlank() }
            if (resolved != null) {
                context.safeDataStoreEdit { settings ->
                    if (!info.email.isNullOrBlank()) settings[AccountEmailKey] = info.email!!
                    if (!info.channelHandle.isNullOrBlank()) settings[AccountChannelHandleKey] = info.channelHandle!!
                    if (info.name.isNotBlank()) settings[AccountNameKey] = info.name
                }
            }
            resolved
        }
    }

    internal suspend fun seedPreLoginLibraryToPending() {
        val actions = mutableListOf<PendingSyncEntity>()

        database.likedSongEntitiesByNameAsc().forEach { song ->
            actions += PendingSyncEntity(
                entityType = PendingSyncType.SONG_LIKE,
                entityId = song.id,
                targetState = true,
            )
        }

        database.librarySongEntitiesByNameAsc()
            .filter { !it.liked }
            .forEach { song ->
                actions += PendingSyncEntity(
                    entityType = PendingSyncType.SONG_LIBRARY,
                    entityId = song.id,
                    targetState = true,
                    extraParam = song.libraryAddToken,
                )
            }

        database.likedAlbumEntitiesByNameAsc()
            .filter { !it.playlistId.isNullOrBlank() }
            .forEach { album ->
                actions += PendingSyncEntity(
                    entityType = PendingSyncType.ALBUM_LIKE,
                    entityId = album.id,
                    targetState = true,
                    extraParam = album.playlistId,
                )
            }

        database.bookmarkedArtistEntitiesByNameAsc().forEach { artist ->
            actions += PendingSyncEntity(
                entityType = PendingSyncType.ARTIST_SUBSCRIBE,
                entityId = artist.id,
                targetState = true,
                extraParam = artist.channelId,
            )
        }

        database.playlistEntitiesByNameAsc()
            .filter { !it.isLocal && !it.browseId.isNullOrBlank() && it.bookmarkedAt != null }
            .forEach { playlist ->
                actions += PendingSyncEntity(
                    entityType = PendingSyncType.PLAYLIST_LIKE,
                    entityId = playlist.browseId!!,
                    targetState = true,
                    extraParam = playlist.browseId,
                )
            }

        database.subscribedPodcasts().first().forEach { podcast ->
            actions += PendingSyncEntity(
                entityType = PendingSyncType.PODCAST_SAVE,
                entityId = podcast.id,
                targetState = true,
            )
        }

        database.savedEpisodeEntitiesByCreateDateAsc().forEach { episode ->
            actions += PendingSyncEntity(
                entityType = PendingSyncType.EPISODE_SAVE,
                entityId = episode.id,
                targetState = true,
            )
        }

        if (actions.isNotEmpty()) {
            database.pendingSyncDao.insertIfAbsent(actions)
            Timber.d("Seeded ${actions.size} pre-login items into pending sync queue")
        }
    }

    internal suspend fun prepareBeforeSync() = withContext(Dispatchers.IO) {
        if (!isAutoSyncEnabled() || !context.isInternetConnected()) return@withContext

        val currentAccount = resolveCurrentAccountId()
        val lastSyncedAccount = context.dataStore.get(LastSyncedAccountKey, "")

        pendingMutationMutex.withLock {
            when {
                lastSyncedAccount.isBlank() -> {
                    seedPreLoginLibraryToPending()
                    if (!currentAccount.isNullOrBlank()) {
                        context.safeDataStoreEdit { settings ->
                            settings[LastSyncedAccountKey] = currentAccount
                        }
                    }
                }
                !currentAccount.isNullOrBlank() && lastSyncedAccount != currentAccount -> {
                    // Switched Google accounts without clearing synced data: avoid pushing the
                    // previous account's queued mutations into the new account.
                    Timber.i("Account changed from $lastSyncedAccount to $currentAccount; skipping old account merge")
                    database.pendingSyncDao.clearAll()
                    context.safeDataStoreEdit { settings ->
                        settings[LastSyncedAccountKey] = currentAccount
                    }
                }
            }
        }

        flushPendingSyncActions()
    }

    private suspend fun flushPendingSyncActions() {
        val pendingActions = database.pendingSyncDao.getAll()
        if (pendingActions.isEmpty()) return

        Timber.d("Flushing ${pendingActions.size} pending sync actions to YouTube Music")
        for (action in pendingActions) {
            if (!isAutoSyncEnabled() || !context.isInternetConnected()) break
            val handled = executePendingAction(action)
            if (handled) {
                database.pendingSyncDao.deleteIfMatching(
                    entityType = action.entityType,
                    entityId = action.entityId,
                    targetState = action.targetState,
                )
            }
            delay(DB_OPERATION_DELAY_MS)
        }
    }

    private suspend fun executePendingAction(action: PendingSyncEntity): Boolean =
        when (action.entityType) {
            PendingSyncType.SONG_LIKE -> {
                if (database.songEntity(action.entityId)?.isLocal == true) {
                    true
                } else {
                    withRetry {
                        YouTube.likeVideo(action.entityId, action.targetState).getOrThrow()
                    }.isSuccess
                }
            }
            PendingSyncType.SONG_LIBRARY -> {
                if (database.songEntity(action.entityId)?.isLocal == true) {
                    true
                } else {
                    val token = action.extraParam
                    val usedFeedback =
                        if (!token.isNullOrBlank()) {
                            withRetry {
                                YouTube.feedback(listOf(token)).getOrThrow()
                            }.getOrElse { false }
                        } else {
                            false
                        }
                    if (usedFeedback) {
                        true
                    } else {
                        withRetry {
                            YouTube.toggleSongLibrary(action.entityId, action.targetState).getOrThrow()
                        }.isSuccess
                    }
                }
            }
            PendingSyncType.ALBUM_LIKE -> {
                val dbAlbum = database.albumEntity(action.entityId)
                if (dbAlbum?.isLocal == true) {
                    true
                } else {
                    val playlistId = action.extraParam ?: dbAlbum?.playlistId
                    if (playlistId.isNullOrBlank()) {
                        true
                    } else {
                        withRetry {
                            YouTube.likePlaylist(playlistId, action.targetState).getOrThrow()
                        }.isSuccess
                    }
                }
            }
            PendingSyncType.ARTIST_SUBSCRIBE -> {
                val dbArtist = database.artistEntity(action.entityId)
                if (dbArtist?.isLocal == true) {
                    true
                } else {
                    val targetChannelId = action.extraParam ?: dbArtist?.channelId ?: YouTube.getChannelId(action.entityId)
                    if (targetChannelId.isEmpty()) {
                        true
                    } else {
                        withRetry {
                            YouTube.subscribeChannel(targetChannelId, action.targetState).getOrThrow()
                        }.isSuccess
                    }
                }
            }
            PendingSyncType.CHANNEL_SUBSCRIBE -> {
                withRetry {
                    YouTube.subscribeChannel(action.entityId, action.targetState).getOrThrow()
                }.onSuccess {
                    PodcastRefreshTrigger.triggerRefresh()
                }.isSuccess
            }
            PendingSyncType.PLAYLIST_LIKE -> {
                val browseId = action.extraParam ?: action.entityId
                if (browseId.isBlank()) {
                    true
                } else {
                    withRetry {
                        YouTube.likePlaylist(browseId, action.targetState).getOrThrow()
                    }.isSuccess
                }
            }
            PendingSyncType.PODCAST_SAVE -> {
                withRetry {
                    YouTube.savePodcast(action.entityId, action.targetState).getOrThrow()
                }.isSuccess
            }
            PendingSyncType.EPISODE_SAVE -> {
                if (action.targetState) {
                    withRetry {
                        YouTube.addEpisodeToSavedEpisodes(action.entityId).getOrThrow()
                    }.isSuccess
                } else {
                    val setVideoId = action.extraParam ?: database.getSetVideoId(action.entityId)?.setVideoId
                    if (setVideoId == null) {
                        true
                    } else {
                        withRetry {
                            YouTube.removeEpisodeFromSavedEpisodes(action.entityId, setVideoId).getOrThrow()
                        }.isSuccess
                    }
                }
            }
            else -> true
        }

    private suspend fun executeFullSync() = withContext(Dispatchers.IO) {
        if (!isLoggedIn()) {
            Timber.w("Skipping full sync - user not logged in")
            return@withContext
        }

        updateState { copy(overallStatus = SyncStatus.Syncing, currentOperation = "Starting full sync") }

        try {
            prepareBeforeSync()

            // Sync in sequence to avoid overwhelming the API and database
            executeSyncLikedSongs(skipPrepare = true)
            delay(DB_OPERATION_DELAY_MS)

            executeSyncLibrarySongs(skipPrepare = true)
            delay(DB_OPERATION_DELAY_MS)

            executeSyncUploadedSongs()
            delay(DB_OPERATION_DELAY_MS)

            executeSyncLikedAlbums(skipPrepare = true)
            delay(DB_OPERATION_DELAY_MS)

            executeSyncUploadedAlbums()
            delay(DB_OPERATION_DELAY_MS)

            executeSyncArtistsSubscriptions(skipPrepare = true)
            delay(DB_OPERATION_DELAY_MS)

            executeSyncPodcastSubscriptions(skipPrepare = true)
            delay(DB_OPERATION_DELAY_MS)

            executeSyncEpisodesForLater(skipPrepare = true)
            delay(DB_OPERATION_DELAY_MS)

            executeSyncSavedPlaylists(skipPrepare = true)
            delay(DB_OPERATION_DELAY_MS)

            val state = _syncState.value
            val coreStatuses = listOf(state.likedSongs, state.librarySongs, state.likedAlbums, state.artists, state.playlists)
            val allCoreFailed = coreStatuses.all { it is SyncStatus.Error }
            if (allCoreFailed) {
                updateState { copy(overallStatus = SyncStatus.Error("Sync failed"), currentOperation = "") }
                Timber.w("Full sync finished with all core categories failing; not updating LastFullSyncKey")
            } else {
                val now = LocalDateTime.now().toEpochSecond(ZoneOffset.UTC)
                cachedLastSyncEpoch = now
                context.safeDataStoreEdit { settings ->
                    settings[LastFullSyncKey] = now
                }
                updateState { copy(overallStatus = SyncStatus.Completed, currentOperation = "") }
                Timber.d("Full sync completed successfully")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Error during full sync")
            updateState { copy(overallStatus = SyncStatus.Error(e.message ?: "Unknown error"), currentOperation = "") }
        }
    }

    private suspend fun executeLikeSong(s: SongEntity) = withContext(Dispatchers.IO) {
        if (!isAutoSyncEnabled()) {
            Timber.d("Skipping likeSong - auto-sync disabled or user not logged in")
            return@withContext
        }

        withRetry {
            YouTube.likeVideo(s.id, s.liked).getOrThrow()
        }.onSuccess {
            database.pendingSyncDao.deleteIfMatching(PendingSyncType.SONG_LIKE, s.id, s.liked)
        }.onFailure { e ->
            Timber.e(e, "Failed to like song on YouTube: ${s.id}")
        }
    }

    private suspend fun executeSetSongInLibrary(
        songId: String,
        addToLibrary: Boolean,
        feedbackToken: String?,
    ) = withContext(Dispatchers.IO) {
        if (!isAutoSyncEnabled()) {
            Timber.d("Skipping setSongInLibrary - auto-sync disabled or user not logged in")
            return@withContext
        }

        val usedFeedback =
            if (!feedbackToken.isNullOrBlank()) {
                withRetry {
                    YouTube.feedback(listOf(feedbackToken)).getOrThrow()
                }.getOrElse { false }
            } else {
                false
            }

        if (usedFeedback) {
            database.pendingSyncDao.deleteIfMatching(PendingSyncType.SONG_LIBRARY, songId, addToLibrary)
            return@withContext
        }

        withRetry {
            YouTube.toggleSongLibrary(songId, addToLibrary).getOrThrow()
        }.onSuccess {
            database.pendingSyncDao.deleteIfMatching(PendingSyncType.SONG_LIBRARY, songId, addToLibrary)
        }.onFailure { e ->
            Timber.e(e, "Failed to update library state on YouTube: $songId")
        }
    }

    private suspend fun executeLikeAlbum(album: AlbumEntity) = withContext(Dispatchers.IO) {
        val playlistId = album.playlistId ?: return@withContext
        if (!isAutoSyncEnabled()) {
            Timber.d("Skipping likeAlbum - auto-sync disabled or user not logged in")
            return@withContext
        }

        val liked = album.bookmarkedAt != null
        withRetry {
            YouTube.likePlaylist(playlistId, liked).getOrThrow()
        }.onSuccess {
            database.pendingSyncDao.deleteIfMatching(PendingSyncType.ALBUM_LIKE, album.id, liked)
        }.onFailure { e ->
            Timber.e(e, "Failed to like album on YouTube: ${album.id}")
        }
    }

    private suspend fun executeSubscribeArtist(artist: ArtistEntity) = withContext(Dispatchers.IO) {
        if (!isAutoSyncEnabled()) {
            Timber.d("Skipping subscribeArtist - auto-sync disabled or user not logged in")
            return@withContext
        }

        val targetChannelId = artist.channelId ?: YouTube.getChannelId(artist.id)
        if (targetChannelId.isEmpty()) return@withContext

        val subscribed = artist.bookmarkedAt != null
        withRetry {
            YouTube.subscribeChannel(targetChannelId, subscribed).getOrThrow()
        }.onSuccess {
            database.pendingSyncDao.deleteIfMatching(PendingSyncType.ARTIST_SUBSCRIBE, artist.id, subscribed)
        }.onFailure { e ->
            Timber.e(e, "Failed to subscribe artist on YouTube: ${artist.id}")
        }
    }

    private suspend fun executeLikePlaylist(playlist: PlaylistEntity) = withContext(Dispatchers.IO) {
        val browseId = playlist.browseId ?: return@withContext
        if (!isAutoSyncEnabled()) {
            Timber.d("Skipping likePlaylist - auto-sync disabled or user not logged in")
            return@withContext
        }

        val liked = playlist.bookmarkedAt != null
        withRetry {
            YouTube.likePlaylist(browseId, liked).getOrThrow()
        }.onSuccess {
            database.pendingSyncDao.deleteIfMatching(PendingSyncType.PLAYLIST_LIKE, browseId, liked)
        }.onFailure { e ->
            Timber.e(e, "Failed to like playlist on YouTube: ${playlist.id}")
        }
    }

    private suspend fun executeSubscribeChannel(channelId: String, subscribe: Boolean) = withContext(Dispatchers.IO) {
        Timber.d("[CHANNEL_TOGGLE] executeSubscribeChannel called: channelId=$channelId, subscribe=$subscribe")
        if (!isAutoSyncEnabled()) {
            Timber.d("[CHANNEL_TOGGLE] Skipping subscribeChannel - auto-sync disabled or user not logged in")
            return@withContext
        }

        Timber.d("[CHANNEL_TOGGLE] User is logged in, calling YouTube.subscribeChannel")
        withRetry {
            YouTube.subscribeChannel(channelId, subscribe).getOrThrow()
        }.onSuccess {
            Timber.d("[CHANNEL_TOGGLE] Successfully subscribed/unsubscribed channel: $channelId")
            database.pendingSyncDao.deleteIfMatching(PendingSyncType.CHANNEL_SUBSCRIBE, channelId, subscribe)
            PodcastRefreshTrigger.triggerRefresh()
        }.onFailure { e ->
            Timber.e(e, "[CHANNEL_TOGGLE] Failed to subscribe/unsubscribe channel: $channelId")
        }
    }

    private suspend fun executeSavePodcast(podcastId: String, save: Boolean) = withContext(Dispatchers.IO) {
        Timber.d("[PODCAST_TOGGLE] executeSavePodcast called: podcastId=$podcastId, save=$save")
        if (!isAutoSyncEnabled()) {
            Timber.d("[PODCAST_TOGGLE] Skipping savePodcast - auto-sync disabled or user not logged in")
            return@withContext
        }

        Timber.d("[PODCAST_TOGGLE] User is logged in, calling YouTube.savePodcast")
        withRetry {
            YouTube.savePodcast(podcastId, save).getOrThrow()
        }.onSuccess {
            Timber.d("[PODCAST_TOGGLE] Successfully saved/unsaved podcast: $podcastId")
            database.pendingSyncDao.deleteIfMatching(PendingSyncType.PODCAST_SAVE, podcastId, save)
        }.onFailure { e ->
            Timber.e(e, "[PODCAST_TOGGLE] Failed to save/unsave podcast: $podcastId")
        }
    }

    private suspend fun executeSaveEpisode(episodeId: String, save: Boolean, setVideoId: String?) = withContext(Dispatchers.IO) {
        if (!isAutoSyncEnabled()) {
            Timber.d("Skipping saveEpisode - auto-sync disabled or user not logged in")
            return@withContext
        }

        if (save) {
            withRetry {
                YouTube.addEpisodeToSavedEpisodes(episodeId).getOrThrow()
            }.onSuccess {
                database.pendingSyncDao.deleteIfMatching(PendingSyncType.EPISODE_SAVE, episodeId, true)
            }.onFailure { e ->
                Timber.e(e, "Failed to save episode: $episodeId")
            }
        } else {
            val resolvedSetVideoId = setVideoId ?: database.getSetVideoId(episodeId)?.setVideoId
            if (resolvedSetVideoId != null) {
                withRetry {
                    YouTube.removeEpisodeFromSavedEpisodes(episodeId, resolvedSetVideoId).getOrThrow()
                }.onSuccess {
                    database.pendingSyncDao.deleteIfMatching(PendingSyncType.EPISODE_SAVE, episodeId, false)
                }.onFailure { e ->
                    Timber.e(e, "Failed to remove episode: $episodeId")
                }
            }
        }
    }

    internal fun shouldCleanupMissingLocalItems(remoteIds: Set<String>, localCount: Int): Boolean =
        remoteIds.isNotEmpty() || localCount <= 1

    private suspend fun executeSyncLikedSongs(skipPrepare: Boolean = false) = withContext(Dispatchers.IO) {
        if (!isLoggedIn()) {
            Timber.w("Skipping syncLikedSongs - user not logged in")
            return@withContext
        }
        if (!skipPrepare) prepareBeforeSync()

        updateState { copy(likedSongs = SyncStatus.Syncing, currentOperation = "Syncing liked songs") }

        withRetry {
            YouTube.playlist("LM").completed().getOrThrow()
        }.onSuccess { page ->
            try {
                val remoteSongs = page.songs
                val remoteIds = remoteSongs.map { it.id }.toSet()
                val localSongs = database.likedSongEntitiesByNameAsc()
                val pendingById = database.pendingSyncDao.getByType(PendingSyncType.SONG_LIKE).associateBy { it.entityId }

                // Remove likes from songs not in remote (guard against empty parse glitches and pending local likes)
                if (shouldCleanupMissingLocalItems(remoteIds, localSongs.size)) {
                    localSongs
                        .filterNot { it.id in remoteIds || pendingById[it.id]?.targetState == true }
                        .forEach { song ->
                            try {
                                database.update(song.copy(liked = false, likedDate = null))
                                delay(DB_OPERATION_DELAY_MS)
                            } catch (e: Exception) {
                                Timber.e(e, "Failed to update song: ${song.id}")
                            }
                        }
                } else {
                    Timber.w("Skipping liked songs cleanup: remote list is empty while local has ${localSongs.size} items")
                }

                // Add/update songs from remote
                val now = LocalDateTime.now()
                remoteSongs.forEachIndexed { index, song ->
                    try {
                        if (pendingById[song.id]?.targetState == false) return@forEachIndexed
                        val dbSong = database.songEntity(song.id)
                        val timestamp = now.minusSeconds(index.toLong())
                        val isVideoSong = song.isVideoSong

                        database.withTransaction {
                            if (dbSong == null) {
                                insert(song.toMediaMetadata()) {
                                    it.copy(liked = true, likedDate = timestamp, isVideo = isVideoSong)
                                }
                            } else if (!dbSong.liked || dbSong.likedDate != timestamp || dbSong.isVideo != isVideoSong) {
                                update(dbSong.copy(liked = true, likedDate = timestamp, isVideo = isVideoSong))
                            }
                        }
                        delay(DB_OPERATION_DELAY_MS)
                    } catch (e: Exception) {
                        Timber.e(e, "Failed to process song: ${song.id}")
                    }
                }

                lastCategorySyncAtMs["likedSongs"] = System.currentTimeMillis()
                updateState { copy(likedSongs = SyncStatus.Completed) }
                Timber.d("Synced ${remoteSongs.size} liked songs")
            } catch (e: Exception) {
                Timber.e(e, "Error processing liked songs")
                updateState { copy(likedSongs = SyncStatus.Error(e.message ?: "Unknown error")) }
            }
        }.onFailure { e ->
            Timber.e(e, "Failed to sync liked songs after retries")
            updateState { copy(likedSongs = SyncStatus.Error(e.message ?: "Unknown error")) }
        }
    }

    private suspend fun executeSyncLibrarySongs(skipPrepare: Boolean = false) = withContext(Dispatchers.IO) {
        if (!isLoggedIn()) {
            Timber.w("Skipping syncLibrarySongs - user not logged in")
            return@withContext
        }
        if (!skipPrepare) prepareBeforeSync()

        updateState { copy(librarySongs = SyncStatus.Syncing, currentOperation = "Syncing library songs") }

        withRetry {
            YouTube.library("FEmusic_liked_videos").completed().getOrThrow()
        }.onSuccess { page ->
            try {
                val remoteSongs = page.items.filterIsInstance<SongItem>().reversed()
                val remoteIds = remoteSongs.map { it.id }.toSet()
                val localSongs = database.librarySongEntitiesByNameAsc()
                val pendingById = database.pendingSyncDao.getByType(PendingSyncType.SONG_LIBRARY).associateBy { it.entityId }

                if (shouldCleanupMissingLocalItems(remoteIds, localSongs.size)) {
                    localSongs
                        .filterNot { it.id in remoteIds || pendingById[it.id]?.targetState == true }
                        .forEach { song ->
                            try {
                                database.update(song.copy(inLibrary = null))
                                delay(DB_OPERATION_DELAY_MS)
                            } catch (e: Exception) {
                                Timber.e(e, "Failed to update song: ${song.id}")
                            }
                        }
                } else {
                    Timber.w("Skipping library songs cleanup: remote list is empty while local has ${localSongs.size} items")
                }

                remoteSongs.forEach { song ->
                    try {
                        if (pendingById[song.id]?.targetState == false) return@forEach
                        val dbSong = database.songEntity(song.id)
                        database.withTransaction {
                            if (dbSong == null) {
                                insert(song.toMediaMetadata()) { it.toggleLibrary() }
                            } else if (dbSong.inLibrary == null) {
                                update(dbSong.toggleLibrary())
                            }
                        }
                        delay(DB_OPERATION_DELAY_MS)
                    } catch (e: Exception) {
                        Timber.e(e, "Failed to process song: ${song.id}")
                    }
                }

                lastCategorySyncAtMs["librarySongs"] = System.currentTimeMillis()
                updateState { copy(librarySongs = SyncStatus.Completed) }
                Timber.d("Synced ${remoteSongs.size} library songs")
            } catch (e: Exception) {
                Timber.e(e, "Error processing library songs")
                updateState { copy(librarySongs = SyncStatus.Error(e.message ?: "Unknown error")) }
            }
        }.onFailure { e ->
            Timber.e(e, "Failed to sync library songs after retries")
            updateState { copy(librarySongs = SyncStatus.Error(e.message ?: "Unknown error")) }
        }
    }

    private suspend fun executeSyncUploadedSongs() = withContext(Dispatchers.IO) {
        if (!isLoggedIn()) {
            Timber.w("Skipping syncUploadedSongs - user not logged in")
            return@withContext
        }

        updateState { copy(uploadedSongs = SyncStatus.Syncing, currentOperation = "Syncing uploaded songs") }

        withRetry {
            // Uploaded songs are in Tab 1 ("Uploads"), not Tab 0 ("Library")
            YouTube.library("FEmusic_library_privately_owned_tracks", tabIndex = 1).completed().getOrThrow()
        }.onSuccess { page ->
            try {
                val remoteSongs = page.items.filterIsInstance<SongItem>().reversed()
                val remoteIds = remoteSongs.map { it.id }.toSet()
                val localSongs = database.uploadedSongEntitiesByNameAsc()

                // Remove uploaded flag from songs no longer in remote
                if (shouldCleanupMissingLocalItems(remoteIds, localSongs.size)) {
                    localSongs.filterNot { it.id in remoteIds }.forEach { song ->
                        try {
                            database.update(song.copy(isUploaded = false))
                            delay(DB_OPERATION_DELAY_MS)
                        } catch (e: Exception) {
                            Timber.e(e, "Failed to update song: ${song.id}")
                        }
                    }
                }

                // Sync remote songs to local database
                remoteSongs.forEach { song ->
                    try {
                        val dbSong = database.songEntity(song.id)
                        database.withTransaction {
                            if (dbSong == null) {
                                insert(song.toMediaMetadata()) { it.toggleUploaded() }
                            } else if (!dbSong.isUploaded) {
                                update(dbSong.copy(isUploaded = true, uploadEntityId = song.uploadEntityId))
                            } else if (dbSong.uploadEntityId != song.uploadEntityId && song.uploadEntityId != null) {
                                // Update uploadEntityId if it differs from remote
                                update(dbSong.copy(uploadEntityId = song.uploadEntityId))
                            }
                        }
                        delay(DB_OPERATION_DELAY_MS)
                    } catch (e: Exception) {
                        Timber.e(e, "Failed to process song: ${song.id}")
                    }
                }

                lastCategorySyncAtMs["uploadedSongs"] = System.currentTimeMillis()
                updateState { copy(uploadedSongs = SyncStatus.Completed) }
                Timber.d("Synced ${remoteSongs.size} uploaded songs")
            } catch (e: Exception) {
                Timber.e(e, "Error processing uploaded songs")
                updateState { copy(uploadedSongs = SyncStatus.Error(e.message ?: "Unknown error")) }
            }
        }.onFailure { e ->
            Timber.e(e, "Failed to sync uploaded songs after retries")
            updateState { copy(uploadedSongs = SyncStatus.Error(e.message ?: "Unknown error")) }
        }
    }

    private suspend fun executeSyncLikedAlbums(skipPrepare: Boolean = false) = withContext(Dispatchers.IO) {
        if (!isLoggedIn()) {
            Timber.w("Skipping syncLikedAlbums - user not logged in")
            return@withContext
        }
        if (!skipPrepare) prepareBeforeSync()

        updateState { copy(likedAlbums = SyncStatus.Syncing, currentOperation = "Syncing liked albums") }

        withRetry {
            YouTube.library("FEmusic_liked_albums").completed().getOrThrow()
        }.onSuccess { page ->
            try {
                val remoteAlbums = page.items.filterIsInstance<AlbumItem>().reversed()
                val remoteIds = remoteAlbums.map { it.id }.toSet()
                val localAlbums = database.likedAlbumEntitiesByNameAsc()
                val pendingById = database.pendingSyncDao.getByType(PendingSyncType.ALBUM_LIKE).associateBy { it.entityId }

                if (shouldCleanupMissingLocalItems(remoteIds, localAlbums.size)) {
                    localAlbums
                        .filterNot { it.id in remoteIds || pendingById[it.id]?.targetState == true }
                        .forEach { album ->
                            try {
                                database.update(album.copy(bookmarkedAt = null))
                                delay(DB_OPERATION_DELAY_MS)
                            } catch (e: Exception) {
                                Timber.e(e, "Failed to update album: ${album.id}")
                            }
                        }
                } else {
                    Timber.w("Skipping liked albums cleanup: remote list is empty while local has ${localAlbums.size} items")
                }

                remoteAlbums.forEach { album ->
                    try {
                        if (pendingById[album.id]?.targetState == false) return@forEach
                        val dbAlbum = database.albumEntity(album.id)
                        if (dbAlbum == null) {
                            YouTube.album(album.browseId).onSuccess { albumPage ->
                                database.insert(albumPage)
                                database.albumEntity(album.id)?.let { newDbAlbum ->
                                    database.update(newDbAlbum.copy(bookmarkedAt = LocalDateTime.now()))
                                }
                            }
                        } else if (dbAlbum.bookmarkedAt == null) {
                            database.update(dbAlbum.copy(bookmarkedAt = LocalDateTime.now()))
                        }
                        delay(DB_OPERATION_DELAY_MS)
                    } catch (e: Exception) {
                        Timber.e(e, "Failed to process album: ${album.id}")
                    }
                }

                lastCategorySyncAtMs["likedAlbums"] = System.currentTimeMillis()
                updateState { copy(likedAlbums = SyncStatus.Completed) }
                Timber.d("Synced ${remoteAlbums.size} liked albums")
            } catch (e: Exception) {
                Timber.e(e, "Error processing liked albums")
                updateState { copy(likedAlbums = SyncStatus.Error(e.message ?: "Unknown error")) }
            }
        }.onFailure { e ->
            Timber.e(e, "Failed to sync liked albums after retries")
            updateState { copy(likedAlbums = SyncStatus.Error(e.message ?: "Unknown error")) }
        }
    }

    private suspend fun executeSyncUploadedAlbums() = withContext(Dispatchers.IO) {
        if (!isLoggedIn()) {
            Timber.w("Skipping syncUploadedAlbums - user not logged in")
            return@withContext
        }

        updateState { copy(uploadedAlbums = SyncStatus.Syncing, currentOperation = "Syncing uploaded albums") }

        withRetry {
            YouTube.library("FEmusic_library_privately_owned_releases").completed().getOrThrow()
        }.onSuccess { page ->
            try {
                val remoteAlbums = page.items.filterIsInstance<AlbumItem>().reversed()
                val remoteIds = remoteAlbums.map { it.id }.toSet()
                val localAlbums = database.uploadedAlbumEntitiesByNameAsc()

                if (shouldCleanupMissingLocalItems(remoteIds, localAlbums.size)) {
                    localAlbums.filterNot { it.id in remoteIds }.forEach { album ->
                        try {
                            database.update(album.copy(isUploaded = false))
                            delay(DB_OPERATION_DELAY_MS)
                        } catch (e: Exception) {
                            Timber.e(e, "Failed to update album: ${album.id}")
                        }
                    }
                }

                remoteAlbums.forEach { album ->
                    try {
                        val dbAlbum = database.albumEntity(album.id)
                        if (dbAlbum == null) {
                            YouTube.album(album.browseId).onSuccess { albumPage ->
                                database.insert(albumPage)
                                database.albumEntity(album.id)?.let { newDbAlbum ->
                                    database.update(newDbAlbum.toggleUploaded())
                                }
                            }.onFailure { reportException(it) }
                        } else if (!dbAlbum.isUploaded) {
                            database.update(dbAlbum.toggleUploaded())
                        }
                        delay(DB_OPERATION_DELAY_MS)
                    } catch (e: Exception) {
                        Timber.e(e, "Failed to process album: ${album.id}")
                    }
                }

                updateState { copy(uploadedAlbums = SyncStatus.Completed) }
                Timber.d("Synced ${remoteAlbums.size} uploaded albums")
            } catch (e: Exception) {
                Timber.e(e, "Error processing uploaded albums")
                updateState { copy(uploadedAlbums = SyncStatus.Error(e.message ?: "Unknown error")) }
            }
        }.onFailure { e ->
            Timber.e(e, "Failed to sync uploaded albums after retries")
            updateState { copy(uploadedAlbums = SyncStatus.Error(e.message ?: "Unknown error")) }
        }
    }

    private suspend fun executeSyncArtistsSubscriptions(skipPrepare: Boolean = false) = withContext(Dispatchers.IO) {
        if (!isLoggedIn()) {
            Timber.w("Skipping syncArtistsSubscriptions - user not logged in")
            return@withContext
        }
        if (!skipPrepare) prepareBeforeSync()

        updateState { copy(artists = SyncStatus.Syncing, currentOperation = "Syncing artist subscriptions") }

        withRetry {
            YouTube.library("FEmusic_library_corpus_artists").completed().getOrThrow()
        }.onSuccess { page ->
            try {
                val remoteArtists = page.items.filterIsInstance<ArtistItem>()
                val remoteIds = remoteArtists.map { it.id }.toSet()
                val localArtists = database.bookmarkedArtistEntitiesByNameAsc()
                val pendingArtists = database.pendingSyncDao.getByType(PendingSyncType.ARTIST_SUBSCRIBE).associateBy { it.entityId }
                val pendingChannels = database.pendingSyncDao.getByType(PendingSyncType.CHANNEL_SUBSCRIBE).associateBy { it.entityId }

                if (shouldCleanupMissingLocalItems(remoteIds, localArtists.size)) {
                    localArtists
                        .filterNot { artist ->
                            artist.id in remoteIds ||
                                pendingArtists[artist.id]?.targetState == true ||
                                pendingChannels[artist.id]?.targetState == true ||
                                (artist.channelId != null && pendingChannels[artist.channelId]?.targetState == true)
                        }
                        .forEach { artist ->
                            try {
                                database.update(artist.copy(bookmarkedAt = null))
                                delay(DB_OPERATION_DELAY_MS)
                            } catch (e: Exception) {
                                Timber.e(e, "Failed to update artist: ${artist.id}")
                            }
                        }
                } else {
                    Timber.w("Skipping artist subscriptions cleanup: remote list is empty while local has ${localArtists.size} items")
                }

                remoteArtists.forEach { artist ->
                    try {
                        val channelId = artist.channelId ?: artist.id.takeIf { it.startsWith("UC") }
                        val pendingRemove =
                            pendingArtists[artist.id]?.targetState == false ||
                                pendingChannels[artist.id]?.targetState == false ||
                                (channelId != null && pendingChannels[channelId]?.targetState == false)
                        if (pendingRemove) return@forEach

                        val dbArtist = database.artistEntity(artist.id)

                        database.withTransaction {
                            if (dbArtist == null) {
                                insert(
                                    ArtistEntity(
                                        id = artist.id,
                                        name = artist.title,
                                        thumbnailUrl = artist.thumbnail,
                                        channelId = channelId,
                                        bookmarkedAt = LocalDateTime.now()
                                    )
                                )
                            } else {
                                val existing = dbArtist
                                val needsChannelIdUpdate = existing.channelId == null && channelId != null
                                if (existing.bookmarkedAt == null || needsChannelIdUpdate ||
                                    existing.name != artist.title || existing.thumbnailUrl != artist.thumbnail) {
                                    update(
                                        existing.copy(
                                            name = artist.title,
                                            thumbnailUrl = artist.thumbnail,
                                            channelId = channelId ?: existing.channelId,
                                            bookmarkedAt = existing.bookmarkedAt ?: LocalDateTime.now(),
                                            lastUpdateTime = LocalDateTime.now()
                                        )
                                    )
                                }
                            }
                        }
                        delay(DB_OPERATION_DELAY_MS)
                    } catch (e: Exception) {
                        Timber.e(e, "Failed to process artist: ${artist.id}")
                    }
                }

                lastCategorySyncAtMs["artistsSubscriptions"] = System.currentTimeMillis()
                updateState { copy(artists = SyncStatus.Completed) }
                Timber.d("Synced ${remoteArtists.size} artist subscriptions")
            } catch (e: Exception) {
                Timber.e(e, "Error processing artist subscriptions")
                updateState { copy(artists = SyncStatus.Error(e.message ?: "Unknown error")) }
            }
        }.onFailure { e ->
            Timber.e(e, "Failed to sync artist subscriptions after retries")
            updateState { copy(artists = SyncStatus.Error(e.message ?: "Unknown error")) }
        }
    }

    private suspend fun executeSyncPodcastSubscriptions(skipPrepare: Boolean = false) = withContext(Dispatchers.IO) {
        Timber.d("[PODCAST_SYNC] executeSyncPodcastSubscriptions() started")
        if (!isLoggedIn()) {
            Timber.w("[PODCAST_SYNC] Skipping syncPodcastSubscriptions - user not logged in")
            return@withContext
        }
        if (!skipPrepare) prepareBeforeSync()
        Timber.d("[PODCAST_SYNC] User is logged in, proceeding with sync")

        val pendingPodcasts = database.pendingSyncDao.getByType(PendingSyncType.PODCAST_SAVE).associateBy { it.entityId }
        updateState { copy(currentOperation = "Syncing podcast subscriptions") }
        val allRemoteIds = mutableSetOf<String>()
        var fetchedSavedShows = false
        var fetchedSubscribedChannels = false

        // Sync saved podcast shows (most common - saved via likePlaylist)
        withRetry {
            Timber.d("[PODCAST_SYNC] Calling YouTube.savedPodcastShows()")
            YouTube.savedPodcastShows().getOrThrow()
        }.onSuccess { remotePodcasts ->
            fetchedSavedShows = true
            allRemoteIds.addAll(remotePodcasts.map { it.id })
            try {
                Timber.d("[PODCAST_SYNC] Fetched ${remotePodcasts.size} saved podcast shows")

                remotePodcasts.forEachIndexed { index, podcast ->
                    Timber.d("[PODCAST_SYNC] Remote podcast $index: id=${podcast.id}, title=${podcast.title}, author=${podcast.author?.name}")
                }

                // Server-first: YouTube Music is the source of truth
                // Add/update podcasts from remote
                remotePodcasts.forEach { podcast ->
                    try {
                        if (pendingPodcasts[podcast.id]?.targetState == false) return@forEach
                        val dbPodcast = database.podcast(podcast.id).firstOrNull()
                        Timber.d("[PODCAST_SYNC] Processing remote podcast ${podcast.id}: exists in db=${dbPodcast != null}, isSubscribed=${dbPodcast?.bookmarkedAt != null}")

                        database.withTransaction {
                            if (dbPodcast == null) {
                                // Only add truly new podcasts from server
                                Timber.d("[PODCAST_SYNC] Inserting new podcast: ${podcast.id}")
                                insert(
                                    PodcastEntity(
                                        id = podcast.id,
                                        title = podcast.title,
                                        author = podcast.author?.name,
                                        thumbnailUrl = podcast.thumbnail,
                                        channelId = podcast.channelId ?: podcast.author?.id,
                                        bookmarkedAt = LocalDateTime.now(),
                                    )
                                )
                            } else if (dbPodcast.bookmarkedAt != null) {
                                // Update metadata for already-saved podcasts, but don't re-bookmark
                                // ones that user has removed locally (respect local state)
                                Timber.d("[PODCAST_SYNC] Updating metadata for saved podcast: ${podcast.id}")
                                update(
                                    dbPodcast.copy(
                                        title = podcast.title,
                                        author = podcast.author?.name,
                                        thumbnailUrl = podcast.thumbnail,
                                        channelId = podcast.channelId ?: podcast.author?.id ?: dbPodcast.channelId,
                                        lastUpdateTime = LocalDateTime.now(),
                                    )
                                )
                            } else {
                                // Podcast exists locally but is unbookmarked - user removed it
                                // Don't re-add; the server removal is likely still pending
                                Timber.d("[PODCAST_SYNC] Skipping unbookmarked podcast: ${podcast.id}")
                            }
                        }
                        delay(DB_OPERATION_DELAY_MS)
                    } catch (e: Exception) {
                        Timber.e(e, "[PODCAST_SYNC] Failed to process podcast: ${podcast.id}")
                    }
                }

                Timber.d("[PODCAST_SYNC] Synced ${remotePodcasts.size} saved podcast shows successfully")
            } catch (e: Exception) {
                Timber.e(e, "[PODCAST_SYNC] Error processing saved podcast shows")
            }
        }.onFailure { e ->
            Timber.e(e, "[PODCAST_SYNC] Failed to sync saved podcast shows after retries")
        }

        // Also sync subscribed podcast channels (subscribed via subscribeChannel API)
        withRetry {
            Timber.d("[PODCAST_SYNC] Calling YouTube.libraryPodcastChannels()")
            YouTube.libraryPodcastChannels().getOrThrow()
        }.onSuccess { page ->
            try {
                val remotePodcasts = page.items.filterIsInstance<PodcastItem>()
                fetchedSubscribedChannels = true
                allRemoteIds.addAll(remotePodcasts.map { it.id })
                Timber.d("[PODCAST_SYNC] Fetched ${remotePodcasts.size} subscribed podcast channels")

                // Add/update podcasts from remote channels
                remotePodcasts.forEach { podcast ->
                    try {
                        if (pendingPodcasts[podcast.id]?.targetState == false) return@forEach
                        val dbPodcast = database.podcast(podcast.id).firstOrNull()
                        Timber.d("[PODCAST_SYNC] Processing subscribed channel ${podcast.id}: exists in db=${dbPodcast != null}")

                        database.withTransaction {
                            if (dbPodcast == null) {
                                // Only add truly new podcasts from server
                                Timber.d("[PODCAST_SYNC] Inserting new subscribed channel: ${podcast.id}")
                                insert(
                                    PodcastEntity(
                                        id = podcast.id,
                                        title = podcast.title,
                                        author = podcast.author?.name,
                                        thumbnailUrl = podcast.thumbnail,
                                        channelId = podcast.channelId ?: podcast.author?.id,
                                        bookmarkedAt = LocalDateTime.now(),
                                    )
                                )
                            } else if (dbPodcast.bookmarkedAt != null) {
                                // Update metadata for already-saved podcasts
                                Timber.d("[PODCAST_SYNC] Updating metadata for subscribed channel: ${podcast.id}")
                                update(
                                    dbPodcast.copy(
                                        title = podcast.title,
                                        author = podcast.author?.name,
                                        thumbnailUrl = podcast.thumbnail,
                                        channelId = podcast.channelId ?: podcast.author?.id ?: dbPodcast.channelId,
                                        lastUpdateTime = LocalDateTime.now(),
                                    )
                                )
                            } else {
                                // Podcast exists locally but is unbookmarked - don't re-add
                                Timber.d("[PODCAST_SYNC] Skipping unbookmarked channel: ${podcast.id}")
                            }
                        }
                        delay(DB_OPERATION_DELAY_MS)
                    } catch (e: Exception) {
                        Timber.e(e, "[PODCAST_SYNC] Failed to process subscribed channel: ${podcast.id}")
                    }
                }

                Timber.d("[PODCAST_SYNC] Synced ${remotePodcasts.size} subscribed podcast channels successfully")
            } catch (e: Exception) {
                Timber.e(e, "[PODCAST_SYNC] Error processing subscribed podcast channels")
            }
        }.onFailure { e ->
            Timber.e(e, "[PODCAST_SYNC] Failed to sync subscribed podcast channels after retries")
        }

        // Cleanup: Remove local podcasts that are no longer subscribed on YouTube Music
        try {
            if (fetchedSavedShows && fetchedSubscribedChannels) {
                val localPodcasts = database.subscribedPodcasts().first()
                val localOnlyPodcasts = localPodcasts.filterNot {
                    it.id in allRemoteIds || pendingPodcasts[it.id]?.targetState == true
                }
                Timber.d("[PODCAST_SYNC] Cleanup: removing ${localOnlyPodcasts.size} podcasts not on YTM")

                localOnlyPodcasts.forEach { podcast ->
                    try {
                        // Remove subscription (set bookmarkedAt to null)
                        database.withTransaction {
                            update(podcast.copy(bookmarkedAt = null))
                        }
                        Timber.d("[PODCAST_SYNC] Unsubscribed from local podcast: ${podcast.id}")
                    } catch (e: Exception) {
                        Timber.e(e, "[PODCAST_SYNC] Failed to cleanup podcast: ${podcast.id}")
                    }
                }
            }
        } catch (e: Exception) {
            Timber.e(e, "[PODCAST_SYNC] Error during cleanup")
        }
    }

    private suspend fun executeSyncEpisodesForLater(skipPrepare: Boolean = false) = withContext(Dispatchers.IO) {
        Timber.d("[EPISODES_SYNC] executeSyncEpisodesForLater() started")
        if (!isLoggedIn()) {
            Timber.w("[EPISODES_SYNC] Skipping syncEpisodesForLater - user not logged in")
            return@withContext
        }
        if (!skipPrepare) prepareBeforeSync()
        Timber.d("[EPISODES_SYNC] User is logged in, proceeding with sync")

        val pendingEpisodes = database.pendingSyncDao.getByType(PendingSyncType.EPISODE_SAVE).associateBy { it.entityId }
        updateState { copy(currentOperation = "Syncing episodes for later") }

        withRetry {
            Timber.d("[EPISODES_SYNC] Calling YouTube.episodesForLater() (VLSE playlist)")
            YouTube.episodesForLater().getOrThrow()
        }.onSuccess { remoteEpisodes ->
            try {
                Timber.d("[EPISODES_SYNC] Fetched ${remoteEpisodes.size} episodes from VLSE playlist")
                val remoteIds = remoteEpisodes.map { it.id }.toSet()

                // Get local episodes that are saved (for cleanup later)
                val localSavedEpisodes = database.savedEpisodeEntitiesByCreateDateAsc()
                Timber.d("[EPISODES_SYNC] Local saved episodes: ${localSavedEpisodes.size}")

                // Server-first: YouTube Music is the source of truth
                // Sync remote episodes to local database
                remoteEpisodes.forEach { episode ->
                    try {
                        if (pendingEpisodes[episode.id]?.targetState == false) return@forEach
                        val dbSong = database.songEntity(episode.id)
                        Timber.d("[EPISODES_SYNC] Processing remote episode ${episode.id}: exists in db=${dbSong != null}")

                        database.withTransaction {
                            if (dbSong == null) {
                                Timber.d("[EPISODES_SYNC] Inserting new episode: ${episode.id}")
                                val mediaMetadata = episode.toMediaMetadata()
                                insert(mediaMetadata.toSongEntity().copy(
                                    inLibrary = LocalDateTime.now(),
                                    isEpisode = true
                                ))
                                // Insert artists
                                mediaMetadata.artists.forEach { artist ->
                                    artist.id?.let { artistId ->
                                        insert(
                                            ArtistEntity(
                                                id = artistId,
                                                name = artist.name,
                                            )
                                        )
                                    }
                                }
                            } else if (!dbSong.isEpisode || dbSong.inLibrary == null) {
                                Timber.d("[EPISODES_SYNC] Updating existing song to episode in library: ${episode.id}")
                                update(
                                    dbSong.copy(
                                        isEpisode = true,
                                        inLibrary = dbSong.inLibrary ?: LocalDateTime.now(),
                                        libraryAddToken = episode.libraryAddToken ?: dbSong.libraryAddToken,
                                        libraryRemoveToken = episode.libraryRemoveToken ?: dbSong.libraryRemoveToken,
                                    )
                                )
                            } else {
                                // Update tokens if we got new ones
                                if (episode.libraryAddToken != null || episode.libraryRemoveToken != null) {
                                    update(
                                        dbSong.copy(
                                            libraryAddToken = episode.libraryAddToken ?: dbSong.libraryAddToken,
                                            libraryRemoveToken = episode.libraryRemoveToken ?: dbSong.libraryRemoveToken,
                                        )
                                    )
                                }
                                Timber.d("[EPISODES_SYNC] Episode already in library: ${episode.id}")
                            }
                            // Store setVideoId for removal capability
                            episode.setVideoId?.let { svid ->
                                Timber.d("[EPISODES_SYNC] Storing setVideoId for ${episode.id}: $svid")
                                insert(SetVideoIdEntity(videoId = episode.id, setVideoId = svid))
                            }
                        }
                        delay(DB_OPERATION_DELAY_MS)
                    } catch (e: Exception) {
                        Timber.e(e, "[EPISODES_SYNC] Failed to process episode: ${episode.id}")
                    }
                }

                // Cleanup: Remove local episodes that are no longer in Episodes for Later
                if (shouldCleanupMissingLocalItems(remoteIds, localSavedEpisodes.size)) {
                    val localToRemove = localSavedEpisodes.filterNot {
                        it.id in remoteIds || pendingEpisodes[it.id]?.targetState == true
                    }
                    Timber.d("[EPISODES_SYNC] Cleanup: removing ${localToRemove.size} episodes not in VLSE")
                    localToRemove.forEach { song ->
                        try {
                            database.withTransaction {
                                update(song.copy(inLibrary = null))
                            }
                            Timber.d("[EPISODES_SYNC] Removed episode from library: ${song.id}")
                        } catch (e: Exception) {
                            Timber.e(e, "[EPISODES_SYNC] Failed to cleanup episode: ${song.id}")
                        }
                    }
                }

                Timber.d("[EPISODES_SYNC] Synced ${remoteEpisodes.size} episodes successfully")
            } catch (e: Exception) {
                Timber.e(e, "[EPISODES_SYNC] Error processing episodes")
            }
        }.onFailure { e ->
            Timber.e(e, "[EPISODES_SYNC] Failed to sync episodes after retries")
        }
    }

    private suspend fun executeSyncSavedPlaylists(skipPrepare: Boolean = false) = withContext(Dispatchers.IO) {
        if (!isLoggedIn()) {
            Timber.w("Skipping syncSavedPlaylists - user not logged in")
            return@withContext
        }
        if (!skipPrepare) prepareBeforeSync()

        updateState { copy(playlists = SyncStatus.Syncing, currentOperation = "Syncing saved playlists") }

        withRetry {
            YouTube.library("FEmusic_liked_playlists").completed().getOrThrow()
        }.onSuccess { page ->
            try {
                val remotePlaylists = page.items.filterIsInstance<PlaylistItem>()
                    .filterNot { it.id == "LM" || it.id == "SE" }
                    .reversed()
                    .distinctBy { it.id }
                val remoteIds = remotePlaylists.map { it.id }.toSet()
                val pendingById = database.pendingSyncDao.getByType(PendingSyncType.PLAYLIST_LIKE).associateBy { it.entityId }

                executeCleanupDuplicatePlaylists()

                val localPlaylists = database.playlistEntitiesByNameAsc().toMutableList()
                val bookmarkedSynced = localPlaylists.filter { it.browseId != null && it.bookmarkedAt != null }
                if (shouldCleanupMissingLocalItems(remoteIds, bookmarkedSynced.size)) {
                    bookmarkedSynced
                        .filterNot { it.browseId in remoteIds || pendingById[it.browseId]?.targetState == true }
                        .forEach { playlist ->
                            try {
                                database.update(playlist.copy(bookmarkedAt = null))
                                delay(DB_OPERATION_DELAY_MS)
                            } catch (e: Exception) {
                                Timber.e(e, "Failed to update playlist: ${playlist.id}")
                            }
                        }
                } else {
                    Timber.w("Skipping saved playlists cleanup: remote list is empty while local has ${bookmarkedSynced.size} items")
                }

                for (playlist in remotePlaylists) {
                    try {
                        if (pendingById[playlist.id]?.targetState == false) continue
                        var playlistEntity = localPlaylists.find { it.browseId == playlist.id }

                        if (playlistEntity == null) {
                            playlistEntity = PlaylistEntity(
                                name = playlist.title,
                                browseId = playlist.id,
                                thumbnailUrl = playlist.thumbnail,
                                isEditable = playlist.isEditable,
                                bookmarkedAt = LocalDateTime.now(),
                                remoteSongCount = playlist.songCountText?.let {
                                    Regex("""\d+""").find(it)?.value?.toIntOrNull()
                                },
                                playEndpointParams = playlist.playEndpoint?.params,
                                shuffleEndpointParams = playlist.shuffleEndpoint?.params,
                                radioEndpointParams = playlist.radioEndpoint?.params
                            )
                            database.insert(playlistEntity)
                            localPlaylists.add(playlistEntity)
                            Timber.d("syncSavedPlaylists: Created new playlist ${playlist.title} (${playlist.id})")
                        } else {
                            database.update(playlistEntity, playlist)
                            Timber.d("syncSavedPlaylists: Updated existing playlist ${playlist.title} (${playlist.id})")
                        }

                        if (!isPlaylistBeingModified(playlistEntity.id)) {
                            executeSyncPlaylist(playlist.id, playlistEntity.id)
                            delay(DB_OPERATION_DELAY_MS)
                        } else {
                            Timber.d("Skipping playlist ${playlist.title} — remove in progress")
                        }
                        delay(DB_OPERATION_DELAY_MS)
                    } catch (e: Exception) {
                        Timber.e(e, "Failed to sync playlist ${playlist.title}")
                    }
                }

                lastCategorySyncAtMs["savedPlaylists"] = System.currentTimeMillis()
                updateState { copy(playlists = SyncStatus.Completed) }
                Timber.d("Synced ${remotePlaylists.size} saved playlists")
            } catch (e: Exception) {
                Timber.e(e, "Error processing saved playlists")
                updateState { copy(playlists = SyncStatus.Error(e.message ?: "Unknown error")) }
            }
        }.onFailure { e ->
            Timber.e(e, "Failed to sync saved playlists after retries")
            updateState { copy(playlists = SyncStatus.Error(e.message ?: "Unknown error")) }
        }
    }

    private suspend fun executeSyncAutoSyncPlaylists() = withContext(Dispatchers.IO) {
        if (!isLoggedIn()) {
            Timber.w("Skipping syncAutoSyncPlaylists - user not logged in")
            return@withContext
        }

        try {
            val autoSyncPlaylists = database.playlistEntitiesByNameAsc()
                .filter { it.isAutoSync && it.browseId != null }

            Timber.d("syncAutoSyncPlaylists: Found ${autoSyncPlaylists.size} playlists to sync")

            autoSyncPlaylists.forEach { playlist ->
                // Skip playlists with a pending remove operation
                if (isPlaylistBeingModified(playlist.id)) {
                    Timber.d("Skipping playlist ${playlist.name} — remove in progress")
                    return@forEach
                }
                try {
                    executeSyncPlaylist(playlist.browseId!!, playlist.id)
                    delay(DB_OPERATION_DELAY_MS)
                } catch (e: Exception) {
                    Timber.e(e, "Failed to sync playlist ${playlist.name}")
                }
            }
        } catch (e: Exception) {
            Timber.e(e, "Error syncing auto-sync playlists")
        }
    }

    private suspend fun executeSyncPlaylist(browseId: String, playlistId: String) = withContext(Dispatchers.IO) {
        Timber.d("syncPlaylist: Starting sync for browseId=$browseId, playlistId=$playlistId")

        withRetry {
            YouTube.playlist(browseId).completed().getOrThrow()
        }.onSuccess { page ->
            try {
                val songs = page.songs.map(SongItem::toMediaMetadata)
                Timber.d("syncPlaylist: Fetched ${songs.size} songs from remote")

                if (songs.isEmpty()) {
                    Timber.w("syncPlaylist: Remote playlist is empty, skipping sync")
                    return@onSuccess
                }

                val remoteIds = songs.map { it.id }
                val localIds = database.playlistSongIds(playlistId)

                if (remoteIds == localIds) {
                    Timber.d("syncPlaylist: Local and remote are in sync, no changes needed")
                    return@onSuccess
                }

                Timber.d("syncPlaylist: Updating local playlist (remote: ${remoteIds.size}, local: ${localIds.size})")

                val localSongsBeforeSync = database.playlistSongs(playlistId).first()
                val downloadedSongIds = localSongsBeforeSync
                    .filter { it.song.song.isDownloaded || it.song.song.dateDownload != null }
                    .map { it.song.id }
                    .toSet()

                database.withTransaction {
                    database.clearPlaylist(playlistId)
                    songs.forEach { song ->
                        if (database.getSongByIdBlocking(song.id) == null) {
                            database.insert(song)
                        }
                    }

                    downloadedSongIds.forEach { songId ->
                        if (songId !in remoteIds) {
                            val existingSong = database.getSongByIdBlocking(songId)
                            if (existingSong != null) {
                                val maxPosition = database.playlistSongsBlocking(playlistId)
                                    .maxOfOrNull { it.map.position } ?: -1
                                database.insert(
                                    PlaylistSongMap(
                                        songId = songId,
                                        playlistId = playlistId,
                                        position = maxPosition + 1
                                    )
                                )
                                Timber.d("syncPlaylist: Preserved downloaded song $songId in playlist")
                            }
                        }
                    }

                    val playlistEntity = database.playlistBlocking(playlistId)
                    if (playlistEntity != null) {
                        database.addSongsToPlaylist(
                            playlistEntity,
                            songs.map { it.id to it.setVideoId }
                        )
                    }
                }
                Timber.d("syncPlaylist: Successfully synced playlist")
            } catch (e: Exception) {
                Timber.e(e, "Error processing playlist sync")
            }
        }.onFailure { e ->
            Timber.e(e, "syncPlaylist: Failed after retries")
        }
    }

    private suspend fun executeCleanupDuplicatePlaylists() = withContext(Dispatchers.IO) {
        try {
            val allPlaylists = database.playlistEntitiesByNameAsc()
            val browseIdGroups = allPlaylists
                .filter { it.browseId != null }
                .groupBy { it.browseId }

            for ((browseId, playlists) in browseIdGroups) {
                if (playlists.size > 1) {
                    Timber.w("Found ${playlists.size} duplicate playlists for browseId: $browseId")
                    val toKeep = playlists.maxByOrNull { it.remoteSongCount ?: 0 } ?: playlists.first()

                    playlists.filter { it.id != toKeep.id }.forEach { duplicate ->
                        try {
                            Timber.d("Removing duplicate playlist: ${duplicate.name} (${duplicate.id})")
                            database.clearPlaylist(duplicate.id)
                            database.delete(duplicate)
                            delay(DB_OPERATION_DELAY_MS)
                        } catch (e: Exception) {
                            Timber.e(e, "Failed to remove duplicate playlist: ${duplicate.id}")
                        }
                    }
                }
            }
        } catch (e: Exception) {
            Timber.e(e, "Error cleaning up duplicate playlists")
        }
    }

    private suspend fun executeClearAllSyncedContent() = withContext(Dispatchers.IO) {
        Timber.d("clearAllSyncedContent: Starting cleanup")

        updateState { copy(overallStatus = SyncStatus.Syncing, currentOperation = "Clearing synced content") }

        try {
            // Read Room Flows BEFORE opening a transaction to avoid InvalidationTracker deadlocks.
            val likedSongs = database.likedSongEntitiesByNameAsc()
            val librarySongs = database.librarySongEntitiesByNameAsc()
            val likedAlbums = database.likedAlbumEntitiesByNameAsc()
            val subscribedArtists = database.bookmarkedArtistEntitiesByNameAsc()
            val savedPlaylists = database.playlistEntitiesByNameAsc()
            val uploadedSongs = database.uploadedSongEntitiesByNameAsc()
            val uploadedAlbums = database.uploadedAlbumEntitiesByNameAsc()
            val subscribedPodcasts = database.subscribedPodcasts().first()
            val savedEpisodes = database.savedEpisodeEntitiesByCreateDateAsc()

            // Merge per-entity mutations before updating so overlapping queries (e.g. a song that is
            // both liked and in library) do not overwrite earlier cleared fields from stale snapshots.
            val songsToUpdate = linkedMapOf<String, SongEntity>()
            likedSongs.forEach { song ->
                songsToUpdate[song.id] = (songsToUpdate[song.id] ?: song).copy(liked = false, likedDate = null)
            }
            librarySongs.forEach { song ->
                songsToUpdate[song.id] = (songsToUpdate[song.id] ?: song).copy(inLibrary = null)
            }
            uploadedSongs.forEach { song ->
                songsToUpdate[song.id] = (songsToUpdate[song.id] ?: song).copy(isUploaded = false, uploadEntityId = null)
            }
            savedEpisodes.forEach { song ->
                songsToUpdate[song.id] = (songsToUpdate[song.id] ?: song).copy(inLibrary = null)
            }

            val albumsToUpdate = linkedMapOf<String, AlbumEntity>()
            likedAlbums.forEach { album ->
                albumsToUpdate[album.id] = (albumsToUpdate[album.id] ?: album).copy(bookmarkedAt = null)
            }
            uploadedAlbums.forEach { album ->
                albumsToUpdate[album.id] = (albumsToUpdate[album.id] ?: album).copy(isUploaded = false)
            }

            database.withTransaction {
                songsToUpdate.values.forEach { song ->
                    database.update(song)
                }

                albumsToUpdate.values.forEach { album ->
                    database.update(album)
                }

                subscribedArtists.forEach { artist ->
                    database.update(artist.copy(bookmarkedAt = null))
                }

                savedPlaylists.forEach { playlist ->
                    if (playlist.browseId != null) {
                        database.clearPlaylist(playlist.id)
                        database.delete(playlist)
                    }
                }

                subscribedPodcasts.forEach { podcast ->
                    database.update(podcast.copy(bookmarkedAt = null))
                }

                database.pendingSyncDao.clearAll()
            }

            lastCategorySyncAtMs.clear()
            cachedLastSyncEpoch = 0L
            context.safeDataStoreEdit { settings ->
                settings.remove(LastFullSyncKey)
            }

            updateState { copy(overallStatus = SyncStatus.Completed, currentOperation = "") }
            Timber.d("clearAllSyncedContent: Cleanup completed successfully")
        } catch (e: Exception) {
            Timber.e(e, "clearAllSyncedContent: Error during cleanup")
            updateState { copy(overallStatus = SyncStatus.Error(e.message ?: "Unknown error"), currentOperation = "") }
        }
    }

    private suspend fun executeClearPodcastData() = withContext(Dispatchers.IO) {
        Timber.d("[PODCAST_CLEAR] Starting podcast data cleanup")

        try {
            // Read data FIRST, outside any transaction. Room Flows must be collected outside
            // withTransaction to avoid deadlocks (Room's InvalidationTracker may block on
            // the transaction executor when collecting a DAO Flow inside a transaction).
            val subscribedPodcasts = database.subscribedPodcasts().first()
            val allEpisodes = database.podcastEpisodesByCreateDateAsc().first()
            val savedEpisodes = allEpisodes.filter { it.song.inLibrary != null }

            Timber.d("[PODCAST_CLEAR] Clearing ${subscribedPodcasts.size} subscribed podcasts " +
                    "and ${savedEpisodes.size} saved episodes")

            // Now perform the writes in a transaction for atomicity
            database.withTransaction {
                subscribedPodcasts.forEach { podcast ->
                    database.update(podcast.copy(bookmarkedAt = null))
                }
                savedEpisodes.forEach { song ->
                    database.update(song.song.copy(inLibrary = null))
                }
            }

            Timber.d("[PODCAST_CLEAR] Podcast data cleared successfully")
        } catch (e: Exception) {
            Timber.e(e, "[PODCAST_CLEAR] Error during cleanup")
        }
    }

    suspend fun addToPlaylist(
        browseId: String,
        playlistId: String,
        songId: String,
    ): Boolean {
        if (!isAutoSyncEnabled()) return false
        markPlaylistModifying(playlistId)
        return try {
            runQueuedPlaylistEdit {
                YouTube.addToPlaylist(browseId, songId).getOrThrow()
            }
            true
        } catch (e: Exception) {
            Timber.e(e, "Failed to add song $songId to playlist $browseId")
            false
        } finally {
            unmarkPlaylistModifying(playlistId)
        }
    }

    fun scheduleRemoveFromPlaylist(
        browseId: String,
        songId: String,
        playlistId: String,
        getSetVideoId: suspend () -> String?
    ) {
        markPlaylistModifying(playlistId)
        syncScope.launch {
            try {
                if (!isAutoSyncEnabled()) return@launch
                runQueuedPlaylistEdit {
                    var setVideoId = getSetVideoId()

                    if (setVideoId == null) {
                        Timber.w("scheduleRemoveFromPlaylist: setVideoId not in DB, fetching from YouTube")
                        for (attempt in 0 until 3) {
                            setVideoId = runCatching {
                                YouTube.playlist(browseId).completed().getOrThrow()
                                    .songs.lastOrNull { it.id == songId }?.setVideoId
                            }.getOrNull()
                            if (setVideoId != null) break
                            if (attempt < 2) delay(2_000L)
                        }
                    }

                    if (setVideoId == null) {
                        Timber.w("scheduleRemoveFromPlaylist: setVideoId not found on YouTube, skipping remove for songId=$songId")
                        return@runQueuedPlaylistEdit
                    }

                    YouTube.removeFromPlaylist(browseId, songId, setVideoId).getOrThrow()
                }
                delay(3_000L)
            } catch (e: Exception) {
                Timber.e(e, "Failed to remove song $songId from playlist $browseId")
            } finally {
                unmarkPlaylistModifying(playlistId)
            }
        }
    }

    fun cancelAllSyncs() {
        syncScope.launch {
            cancelAllSyncsSuspend()
        }
    }

    suspend fun cancelAllSyncsSuspend() = withContext(Dispatchers.IO) {
        val jobToCancel = processingJob
        processingJob = null
        jobToCancel?.cancelAndJoin()
        while (syncChannel.tryReceive().isSuccess) {
            // Drain operations owned by the cancelled processor.
        }
        queuedOperationKeys.clear()
        startProcessingQueue()
        updateState { SyncState() }
    }

    suspend fun logout(clearSyncedData: Boolean) = withContext(Dispatchers.IO) {
        cancelAllSyncsSuspend()
        lastCategorySyncAtMs.clear()
        cachedLastSyncEpoch = 0L
        if (clearSyncedData) {
            syncExecutionMutex.withLock {
                executeClearAllSyncedContent()
            }
            context.safeDataStoreEdit { settings ->
                settings.remove(LastFullSyncKey)
                settings.remove(LastSyncedAccountKey)
            }
        } else {
            context.safeDataStoreEdit { settings ->
                settings.remove(LastFullSyncKey)
            }
        }
    }
}
