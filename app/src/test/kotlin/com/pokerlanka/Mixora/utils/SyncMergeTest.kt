/**
 * Mixora Project (C) 2026
 * Author : Gayan Chinthaka
 * Company: Pokerlanka
 */

package com.pokerlanka.mixora.utils

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pokerlanka.mixora.constants.AccountEmailKey
import com.pokerlanka.mixora.constants.IncognitoModeKey
import com.pokerlanka.mixora.constants.InnerTubeCookieKey
import com.pokerlanka.mixora.constants.LastSyncedAccountKey
import com.pokerlanka.mixora.constants.YtmSyncKey
import com.pokerlanka.mixora.db.InternalDatabase
import com.pokerlanka.mixora.db.MusicDatabase
import com.pokerlanka.mixora.db.entities.AlbumEntity
import com.pokerlanka.mixora.db.entities.ArtistEntity
import com.pokerlanka.mixora.db.entities.PendingSyncEntity
import com.pokerlanka.mixora.db.entities.PendingSyncType
import com.pokerlanka.mixora.db.entities.PlaylistEntity
import com.pokerlanka.mixora.db.entities.SongEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDateTime

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class SyncMergeTest {
    private lateinit var context: Context
    private lateinit var internalDb: InternalDatabase
    private lateinit var database: MusicDatabase

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        internalDb =
            Room
                .inMemoryDatabaseBuilder(context, InternalDatabase::class.java)
                .allowMainThreadQueries()
                .build()
        database = MusicDatabase(internalDb)
        runBlocking {
            context.safeDataStoreEdit { it.clear() }
        }
    }

    @After
    fun tearDown() {
        internalDb.close()
    }

    @Test
    fun `toggling library preserves liked status`() {
        val likedSong =
            SongEntity(
                id = "song_1",
                title = "Liked Track",
                liked = true,
                likedDate = LocalDateTime.now(),
                inLibrary = LocalDateTime.now(),
            )

        val removedFromLibrary = likedSong.toggleLibrary()

        assertTrue(removedFromLibrary.liked)
        assertNotNull(removedFromLibrary.likedDate)
        assertEquals(null, removedFromLibrary.inLibrary)
    }

    @Test
    fun `pending sync dao coalesces rapid toggles and guards deletion on targetState`() =
        runBlocking {
            val dao = database.pendingSyncDao

            dao.upsert(PendingSyncEntity(PendingSyncType.SONG_LIKE, "v1", targetState = true, updatedAt = 100L))
            dao.upsert(PendingSyncEntity(PendingSyncType.SONG_LIKE, "v1", targetState = false, updatedAt = 200L))

            val all = dao.getAll()
            assertEquals(1, all.size)
            assertFalse(all.first().targetState)

            // Deleting with a stale targetState=true must not remove the newer targetState=false action.
            dao.deleteIfMatching(PendingSyncType.SONG_LIKE, "v1", targetState = true)
            assertEquals(1, dao.count())

            // Seeding with insertIfAbsent must preserve the explicit pending unlike.
            dao.insertIfAbsent(
                listOf(
                    PendingSyncEntity(PendingSyncType.SONG_LIKE, "v1", targetState = true, updatedAt = 300L),
                    PendingSyncEntity(PendingSyncType.SONG_LIKE, "v2", targetState = true, updatedAt = 300L),
                ),
            )
            val byId = dao.getByType(PendingSyncType.SONG_LIKE).associateBy { it.entityId }
            assertFalse(byId.getValue("v1").targetState)
            assertTrue(byId.getValue("v2").targetState)

            dao.deleteIfMatching(PendingSyncType.SONG_LIKE, "v1", targetState = false)
            assertEquals(1, dao.count())
        }

    @Test
    fun `pre-login seeding queues non-local likes, library saves, albums, artists, and synced playlists`() =
        runBlocking {
            val now = LocalDateTime.now()
            database.insert(SongEntity(id = "yt_liked", title = "Liked", liked = true, likedDate = now, inLibrary = now))
            database.insert(SongEntity(id = "yt_saved", title = "Saved", liked = false, inLibrary = now))
            database.insert(SongEntity(id = "local_mp3", title = "Local", liked = true, likedDate = now, isLocal = true))
            database.insert(
                AlbumEntity(
                    id = "MPREb_album1",
                    playlistId = "OLAK_1",
                    title = "Album",
                    songCount = 10,
                    duration = 1000,
                    bookmarkedAt = now,
                ),
            )
            database.insert(ArtistEntity(id = "UC_artist1", name = "Artist", channelId = "UC_artist1", bookmarkedAt = now))
            database.insert(PlaylistEntity(id = "LP_local", name = "Local PL", browseId = null, bookmarkedAt = now))
            database.insert(PlaylistEntity(id = "LP_synced", name = "Synced PL", browseId = "VLPL_1", bookmarkedAt = now))

            val syncUtils = SyncUtils(context, database)
            syncUtils.seedPreLoginLibraryToPending()

            val pending = database.pendingSyncDao.getAll()
            val typesById = pending.associate { "${it.entityType}:${it.entityId}" to it.targetState }

            assertEquals(true, typesById["${PendingSyncType.SONG_LIKE}:yt_liked"])
            assertEquals(true, typesById["${PendingSyncType.SONG_LIBRARY}:yt_saved"])
            assertEquals(true, typesById["${PendingSyncType.ALBUM_LIKE}:MPREb_album1"])
            assertEquals(true, typesById["${PendingSyncType.ARTIST_SUBSCRIBE}:UC_artist1"])
            assertEquals(true, typesById["${PendingSyncType.PLAYLIST_LIKE}:VLPL_1"])

            // Local files and local-only playlists should not be queued for YouTube Music sync.
            assertFalse(typesById.containsKey("${PendingSyncType.SONG_LIKE}:local_mp3"))
            assertFalse(typesById.containsKey("${PendingSyncType.PLAYLIST_LIKE}:LP_local"))
            // Liked song should only queue SONG_LIKE, not redundant SONG_LIBRARY.
            assertFalse(typesById.containsKey("${PendingSyncType.SONG_LIBRARY}:yt_liked"))
            syncUtils.cancelAllSyncsSuspend()
        }

    @Test
    fun `empty remote list guard protects multiple local items while permitting single removal`() {
        val syncUtils = SyncUtils(context, database)
        assertFalse(syncUtils.shouldCleanupMissingLocalItems(emptySet(), localCount = 5))
        assertTrue(syncUtils.shouldCleanupMissingLocalItems(emptySet(), localCount = 1))
        assertTrue(syncUtils.shouldCleanupMissingLocalItems(setOf("a"), localCount = 5))
    }

    @Test
    fun `logout with clearSyncedData wipes synced flags and pending queue while keeping local playlists`() =
        runBlocking {
            val now = LocalDateTime.now()
            database.insert(SongEntity(id = "s1", title = "Synced Song", liked = true, likedDate = now, inLibrary = now))
            database.insert(PlaylistEntity(id = "LP_local", name = "Local Only", browseId = null, bookmarkedAt = now))
            database.insert(PlaylistEntity(id = "LP_ytm", name = "YTM Playlist", browseId = "VLPL_ytm", bookmarkedAt = now))
            database.pendingSyncDao.upsert(PendingSyncEntity(PendingSyncType.SONG_LIKE, "s1", targetState = true))
            context.safeDataStoreEdit { prefs ->
                prefs[InnerTubeCookieKey] = "SAPISID=test_cookie"
                prefs[AccountEmailKey] = "user@example.com"
                prefs[LastSyncedAccountKey] = "user@example.com"
                prefs[YtmSyncKey] = true
                prefs[IncognitoModeKey] = false
            }

            val syncUtils = SyncUtils(context, database)
            syncUtils.logout(clearSyncedData = true)

            val songAfter = database.songEntity("s1")!!
            assertFalse(songAfter.liked)
            assertEquals(null, songAfter.inLibrary)
            assertEquals(0, database.pendingSyncDao.count())
            assertEquals("", context.dataStore.get(LastSyncedAccountKey, ""))

            val remainingPlaylists = database.playlistsByNameAsc().first()
            assertEquals(1, remainingPlaylists.size)
            assertEquals("LP_local", remainingPlaylists.first().id)
        }
}
