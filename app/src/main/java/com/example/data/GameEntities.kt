package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "saved_runs")
data class SavedRunSummary(
    @PrimaryKey val slotIndex: Int,
    val heroName: String,
    val raceName: String,
    val className: String,
    val level: Int,
    val locationTitle: String,
    val turnCount: Int,
    val seedLabel: String,
    val presetTag: String,
    val stateJson: String,
    val updatedAtMs: Long
)

@Entity(tableName = "hall_of_fame")
data class HallOfFameEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val heroName: String,
    val raceName: String,
    val className: String,
    val level: Int,
    val maxDepth: Int,
    val score: Long,
    val kills: Int,
    val victory: Boolean,
    val causeOfDeath: String,
    val seedLabel: String,
    val artifactsCount: Int,
    val presetTag: String,
    val createdAtMs: Long
)

@Entity(tableName = "artifact_codex")
data class ArtifactCodexEntry(
    @PrimaryKey val artifactKey: String,
    val artifactName: String,
    val lore: String,
    val rarity: String,
    val depthFound: Int,
    val discoveredAtMs: Long
)
