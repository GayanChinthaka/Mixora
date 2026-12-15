/**
 * Mixora Project (C) 2026
 * Author : Gayan Chinthaka
 * Company: Pokerlanka
 */

package com.pokerlanka.mixora.db.daos

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.pokerlanka.mixora.db.entities.PendingSyncEntity

@Dao
interface PendingSyncDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(action: PendingSyncEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIfAbsent(actions: List<PendingSyncEntity>)

    @Query("SELECT * FROM pending_sync_action ORDER BY updatedAt ASC")
    suspend fun getAll(): List<PendingSyncEntity>

    @Query("SELECT * FROM pending_sync_action WHERE entityType = :entityType")
    suspend fun getByType(entityType: String): List<PendingSyncEntity>

    @Query(
        "DELETE FROM pending_sync_action " +
            "WHERE entityType = :entityType AND entityId = :entityId AND targetState = :targetState",
    )
    suspend fun deleteIfMatching(
        entityType: String,
        entityId: String,
        targetState: Boolean,
    )

    @Query("DELETE FROM pending_sync_action WHERE entityType = :entityType AND entityId = :entityId")
    suspend fun delete(
        entityType: String,
        entityId: String,
    )

    @Query("DELETE FROM pending_sync_action")
    suspend fun clearAll()

    @Query("SELECT COUNT(*) FROM pending_sync_action")
    suspend fun count(): Int
}
