package com.example.data

import android.content.Context
import com.example.game.engine.GameEngine
import com.example.game.model.GameState
import com.example.game.model.ItemRarity
import com.example.game.procgen.WorldChunkStreamer
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

class GameRepository(
    private val dao: GameDao
) {
    constructor(context: Context) : this(GlyphWildsDatabase.getInstance(context).gameDao())

    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val gameStateAdapter = moshi.adapter(GameState::class.java)

    val savedRuns: Flow<List<SavedRunSummary>> = dao.observeSavedRuns()
    val hallOfFame: Flow<List<HallOfFameEntry>> = dao.observeHallOfFame()
    val codex: Flow<List<ArtifactCodexEntry>> = dao.observeCodex()

    suspend fun saveRun(slotIndex: Int, state: GameState): Result<Unit> {
        val validSlot = slotIndex.coerceIn(1, MAX_SAVE_SLOTS)
        if (state.gameOver && state.sandbox.permadeathEnabled) {
            return deleteSavedRun(validSlot)
        }
        return try {
            val json = serializeCompactState(state)
            val summary = SavedRunSummary(
                slotIndex = validSlot,
                heroName = state.player.name.trim().ifEmpty { "Wanderer" }.take(30),
                raceName = state.player.race.displayName.take(30),
                className = state.player.heroClass.displayName.take(30),
                level = state.player.level.coerceIn(1, 999),
                locationTitle = state.currentLevel.title.trim().ifEmpty { "The Wilds" }.take(120),
                turnCount = state.turnCount.coerceAtLeast(1),
                seedLabel = state.seedLabel.trim().ifEmpty { "SEED" }.take(32),
                presetTag = state.sandbox.modeLabel().take(24),
                stateJson = json,
                updatedAtMs = System.currentTimeMillis()
            )
            dao.upsertSavedRun(summary)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun loadSavedRun(slotIndex: Int): Result<GameState?> {
        val validSlot = slotIndex.coerceIn(1, MAX_SAVE_SLOTS)
        return try {
            val entity = dao.getSavedRun(validSlot) ?: return Result.success(null)
            val parsed = deserializeState(entity.stateJson)
            Result.success(parsed)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteSavedRun(slotIndex: Int): Result<Unit> {
        val validSlot = slotIndex.coerceIn(1, MAX_SAVE_SLOTS)
        return try {
            dao.deleteSavedRun(validSlot)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun recordRunEnd(slotIndex: Int, state: GameState): Result<Unit> {
        val validSlot = slotIndex.coerceIn(1, MAX_SAVE_SLOTS)
        return try {
            if (state.sandbox.permadeathEnabled || state.victory) {
                dao.deleteSavedRun(validSlot)
            }
            val cause = if (state.victory) {
                "Vanquished the Overlord of Angband"
            } else {
                state.deathCause.trim().ifEmpty { "Fell in the wilds" }.take(200)
            }
            dao.insertHallOfFame(
                HallOfFameEntry(
                    heroName = state.player.name.trim().ifEmpty { "Wanderer" }.take(30),
                    raceName = state.player.race.displayName.take(30),
                    className = state.player.heroClass.displayName.take(30),
                    level = state.player.level.coerceIn(1, 999),
                    maxDepth = state.maxDepthReached.coerceIn(0, 999),
                    score = state.score.coerceAtLeast(0L),
                    kills = state.player.kills.coerceAtLeast(0),
                    victory = state.victory,
                    causeOfDeath = cause,
                    seedLabel = state.seedLabel.trim().ifEmpty { "SEED" }.take(32),
                    artifactsCount = state.artifactsFound.size.coerceAtLeast(0),
                    presetTag = state.sandbox.modeLabel().take(24),
                    createdAtMs = System.currentTimeMillis()
                )
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun recordDiscoveredArtifacts(state: GameState): Result<Unit> {
        return try {
            val allItems = state.player.inventory + state.player.equipment.values
            val noteworthy = allItems.filter {
                it.rarity == ItemRarity.MYTHIC || it.enchantEffects.isNotEmpty()
            }
            val now = System.currentTimeMillis()
            for (art in noteworthy) {
                val safeKey = art.name.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
                    .trim('_')
                    .take(100)
                    .ifEmpty { "relic_${art.id}" }
                dao.insertCodexIfNew(
                    ArtifactCodexEntry(
                        artifactKey = safeKey,
                        artifactName = art.name.trim().ifEmpty { "Unnamed Relic" }.take(120),
                        lore = art.lore.trim().ifEmpty { "A relic bound in the deep wilds." }.take(400),
                        rarity = if (art.enchantEffects.isNotEmpty() && art.rarity != ItemRarity.MYTHIC) {
                            "${art.rarity.displayName} Enchant"
                        } else {
                            art.rarity.displayName
                        }.take(40),
                        depthFound = state.currentLevel.depth.coerceIn(0, 999),
                        discoveredAtMs = now
                    )
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun clearHallOfFame(): Result<Unit> {
        return try {
            dao.clearHallOfFame()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun serializeCompactState(state: GameState): String = withContext(Dispatchers.Default) {
        val wild = state.levels["wilderness"]
        val updatedDeltas = if (wild != null && wild.tileData.isNotEmpty()) {
            WorldChunkStreamer.snapshotWindowExploredToDeltas(
                level = wild,
                centerCx = state.centerChunkX,
                centerCy = state.centerChunkY,
                existingDeltas = state.chunkDeltas
            )
        } else {
            state.chunkDeltas
        }
        val compactLevels = state.levels.mapValues { (id, lvl) ->
            if (id == "wilderness") {
                lvl.copy(tileData = "", biomeData = "", exploredData = "", visibleData = "")
            } else {
                lvl
            }
        }
        val compactState = state.copy(chunkDeltas = updatedDeltas, levels = compactLevels)
        gameStateAdapter.toJson(compactState)
    }

    suspend fun deserializeState(json: String): GameState? = withContext(Dispatchers.Default) {
        runCatching { gameStateAdapter.fromJson(json) }.getOrNull()
            ?.let { GameEngine.rehydrateWildernessIfNeeded(it) }
    }

    companion object {
        const val MAX_SAVE_SLOTS = 5
    }
}
