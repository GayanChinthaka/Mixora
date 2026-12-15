/**
 * Mixora Project (C) 2026
 * Author : Gayan Chinthaka
 * Company: Pokerlanka
 */

package com.pokerlanka.mixora.db.entities

import androidx.room.Entity

object PendingSyncType {
    const val SONG_LIKE = "SONG_LIKE"
    const val SONG_LIBRARY = "SONG_LIBRARY"
    const val ALBUM_LIKE = "ALBUM_LIKE"
    const val ARTIST_SUBSCRIBE = "ARTIST_SUBSCRIBE"
    const val PLAYLIST_LIKE = "PLAYLIST_LIKE"
    const val CHANNEL_SUBSCRIBE = "CHANNEL_SUBSCRIBE"
    const val PODCAST_SAVE = "PODCAST_SAVE"
    const val EPISODE_SAVE = "EPISODE_SAVE"
}

@Entity(
    tableName = "pending_sync_action",
    primaryKeys = ["entityType", "entityId"],
)
data class PendingSyncEntity(
    val entityType: String,
    val entityId: String,
    val targetState: Boolean,
    val extraParam: String? = null,
    val updatedAt: Long = System.currentTimeMillis(),
)
