package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface GameDao {

    @Query("SELECT * FROM saved_runs ORDER BY slotIndex ASC")
    fun observeSavedRuns(): Flow<List<SavedRunSummary>>

    @Query("SELECT * FROM saved_runs WHERE slotIndex = :slotIndex LIMIT 1")
    suspend fun getSavedRun(slotIndex: Int): SavedRunSummary?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSavedRun(run: SavedRunSummary)

    @Query("DELETE FROM saved_runs WHERE slotIndex = :slotIndex")
    suspend fun deleteSavedRun(slotIndex: Int)

    @Query("SELECT * FROM hall_of_fame ORDER BY score DESC LIMIT 50")
    fun observeHallOfFame(): Flow<List<HallOfFameEntry>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHallOfFame(entry: HallOfFameEntry)

    @Query("DELETE FROM hall_of_fame")
    suspend fun clearHallOfFame()

    @Query("SELECT * FROM artifact_codex ORDER BY discoveredAtMs DESC")
    fun observeCodex(): Flow<List<ArtifactCodexEntry>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCodexIfNew(entry: ArtifactCodexEntry)
}
