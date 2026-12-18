package com.example.game.procgen

import com.example.game.model.BiomeType
import com.example.game.model.ChunkDelta
import com.example.game.model.DungeonDefinition
import com.example.game.model.DungeonTheme
import com.example.game.model.Item
import com.example.game.model.ItemRarity
import com.example.game.model.LevelMap
import com.example.game.model.Monster
import com.example.game.model.Noise2D
import com.example.game.model.SandboxConfig
import com.example.game.model.SeededRng
import com.example.game.model.TileType
import kotlin.math.abs
import kotlin.math.hypot

object WorldChunkStreamer {

    const val CHUNK_SIZE = 48
    const val WINDOW_TILES = CHUNK_SIZE * 3 // 144 x 144 seamless stitched wilderness
    const val TOWN_X = 24
    const val TOWN_Y = 24

    fun chunkCoord(worldCoord: Int): Int = Math.floorDiv(worldCoord, CHUNK_SIZE)

    fun chunkKey(cx: Int, cy: Int): String = "$cx,$cy"

    private data class SingleChunk(
        val cx: Int,
        val cy: Int,
        val tiles: Array<TileType>,
        val biomes: Array<BiomeType>,
        val explored: BooleanArray,
        val monsters: MutableList<Monster>,
        val groundItems: MutableList<Item>,
        val usedFeatures: MutableSet<String>,
        val entranceMapping: Map<String, String>,
        val dungeons: List<DungeonDefinition>
    )

    data class StitchedWorldWindow(
        val levelMap: LevelMap,
        val townName: String,
        val newlyDiscoveredDungeons: List<DungeonDefinition>
    )

    fun townNameFor(worldSeed: Long): String =
        FlavorGenerator.generateTownName(SeededRng(worldSeed xor 0x1A2B3C4DL))

    fun loadWindow(
        worldSeed: Long,
        centerCx: Int,
        centerCy: Int,
        sandbox: SandboxConfig,
        flavorMap: Map<String, String>,
        chunkDeltas: Map<String, ChunkDelta>,
        existingDungeons: List<DungeonDefinition>,
        existingWindow: LevelMap? = null
    ): StitchedWorldWindow {
        val townName = townNameFor(worldSeed)
        val elevNoise = Noise2D(worldSeed + 101L)
        val moistNoise = Noise2D(worldSeed + 202L)
        val detailNoise = Noise2D(worldSeed + 303L)
        val riverNoise = Noise2D(worldSeed + 404L)

        val originX = (centerCx - 1) * CHUNK_SIZE
        val originY = (centerCy - 1) * CHUNK_SIZE
        val total = WINDOW_TILES * WINDOW_TILES

        val outTiles = Array(total) { TileType.GRASS }
        val outBiomes = Array(total) { BiomeType.MEADOW }
        val outExplored = CharArray(total) { '0' }
        val outVisible = CharArray(total) { '0' }
        val outMonsters = mutableListOf<Monster>()
        val outItems = mutableListOf<Item>()
        val outUsed = mutableSetOf<String>()
        val outEntrances = mutableMapOf<String, String>()
        val allDiscoveredDungeons = existingDungeons.associateBy { it.id }.toMutableMap()

        // Preserve any live runtime monster positions inside overlapping chunks if transitioning
        val liveMonstersByChunk = existingWindow?.monsters
            ?.groupBy { chunkKey(chunkCoord(it.posX), chunkCoord(it.posY)) }
            ?: emptyMap()

        for (dyChunk in -1..1) {
            for (dxChunk in -1..1) {
                val cx = centerCx + dxChunk
                val cy = centerCy + dyChunk
                val cKey = chunkKey(cx, cy)
                val delta = chunkDeltas[cKey]

                val chunk = generateChunk(
                    worldSeed = worldSeed,
                    cx = cx,
                    cy = cy,
                    elevNoise = elevNoise,
                    moistNoise = moistNoise,
                    detailNoise = detailNoise,
                    riverNoise = riverNoise,
                    sandbox = sandbox,
                    flavorMap = flavorMap,
                    delta = delta
                )

                chunk.dungeons.forEach { d ->
                    val existing = allDiscoveredDungeons[d.id]
                    if (existing == null) {
                        allDiscoveredDungeons[d.id] = d
                    }
                }

                // Write 48x48 cells into 144x144 window buffer
                val baseLocalX = (dxChunk + 1) * CHUNK_SIZE
                val baseLocalY = (dyChunk + 1) * CHUNK_SIZE
                for (ly in 0 until CHUNK_SIZE) {
                    val wy = cy * CHUNK_SIZE + ly
                    for (lx in 0 until CHUNK_SIZE) {
                        val wx = cx * CHUNK_SIZE + lx
                        val winIdx = (baseLocalY + ly) * WINDOW_TILES + (baseLocalX + lx)
                        val cIdx = ly * CHUNK_SIZE + lx
                        outTiles[winIdx] = chunk.tiles[cIdx]
                        outBiomes[winIdx] = chunk.biomes[cIdx]
                        if (chunk.explored[cIdx]) outExplored[winIdx] = '1'
                        if (existingWindow != null && existingWindow.inBounds(wx, wy) && existingWindow.isExplored(wx, wy)) {
                            outExplored[winIdx] = '1'
                        }
                    }
                }

                val keptMonsters = liveMonstersByChunk[cKey] ?: chunk.monsters
                outMonsters += keptMonsters
                outItems += chunk.groundItems
                outUsed += chunk.usedFeatures
                outEntrances += chunk.entranceMapping
            }
        }

        val tileStr = String(CharArray(total) { ('A'.code + outTiles[it].ordinal).toChar() })
        val biomeStr = String(CharArray(total) { ('A'.code + outBiomes[it].ordinal).toChar() })

        val map = LevelMap(
            levelId = "wilderness",
            title = "Wilds of $townName [$centerCx,$centerCy]",
            depth = 0,
            width = WINDOW_TILES,
            height = WINDOW_TILES,
            isWilderness = true,
            originX = originX,
            originY = originY,
            feeling = "Infinite procedural wilds stretch endlessly beyond every horizon.",
            tileData = tileStr,
            biomeData = biomeStr,
            exploredData = String(outExplored),
            visibleData = String(outVisible),
            monsters = outMonsters,
            groundItems = outItems,
            usedFeatures = outUsed,
            entranceMapping = outEntrances
        )

        return StitchedWorldWindow(
            levelMap = map,
            townName = townName,
            newlyDiscoveredDungeons = allDiscoveredDungeons.values.toList()
        )
    }

    fun snapshotWindowExploredToDeltas(
        level: LevelMap,
        centerCx: Int,
        centerCy: Int,
        existingDeltas: Map<String, ChunkDelta>
    ): Map<String, ChunkDelta> {
        if (!level.isWilderness) return existingDeltas
        val updated = existingDeltas.toMutableMap()
        for (dyChunk in -1..1) {
            for (dxChunk in -1..1) {
                val cx = centerCx + dxChunk
                val cy = centerCy + dyChunk
                val cKey = chunkKey(cx, cy)
                val bits = BooleanArray(CHUNK_SIZE * CHUNK_SIZE)
                var anyExplored = false
                for (ly in 0 until CHUNK_SIZE) {
                    val wy = cy * CHUNK_SIZE + ly
                    for (lx in 0 until CHUNK_SIZE) {
                        val wx = cx * CHUNK_SIZE + lx
                        if (level.isExplored(wx, wy)) {
                            bits[ly * CHUNK_SIZE + lx] = true
                            anyExplored = true
                        }
                    }
                }
                if (anyExplored) {
                    val encoded = encodeRleBits(bits)
                    val cur = updated[cKey] ?: ChunkDelta(chunkKey = cKey)
                    updated[cKey] = cur.copy(exploredHex = encoded)
                }
            }
        }
        return updated
    }

    private fun generateChunk(
        worldSeed: Long,
        cx: Int,
        cy: Int,
        elevNoise: Noise2D,
        moistNoise: Noise2D,
        detailNoise: Noise2D,
        riverNoise: Noise2D,
        sandbox: SandboxConfig,
        flavorMap: Map<String, String>,
        delta: ChunkDelta?
    ): SingleChunk {
        val chunkSeed = worldSeed xor (cx.toLong() * 73856093L) xor (cy.toLong() * 19349663L)
        val rng = SeededRng(chunkSeed)
        val total = CHUNK_SIZE * CHUNK_SIZE
        val tiles = Array(total) { TileType.GRASS }
        val biomes = Array(total) { BiomeType.MEADOW }
        val explored = BooleanArray(total)

        val chunkDist = abs(cx) + abs(cy)

        // 1. Continuous noise terrain + continuous river channels
        for (ly in 0 until CHUNK_SIZE) {
            val wy = cy * CHUNK_SIZE + ly
            for (lx in 0 until CHUNK_SIZE) {
                val wx = cx * CHUNK_SIZE + lx
                val idx = ly * CHUNK_SIZE + lx
                val distTown = hypot((wx - TOWN_X).toDouble(), (wy - TOWN_Y).toDouble())

                if (distTown < 8.5) {
                    biomes[idx] = BiomeType.TOWN
                    tiles[idx] = TileType.ROAD
                    continue
                }
                if (distTown < 13.5) {
                    biomes[idx] = BiomeType.MEADOW
                    val d = detailNoise.fbm(wx * 0.14, wy * 0.14, octaves = 2)
                    tiles[idx] = if (d > 0.72) TileType.TREE else TileType.GRASS
                    continue
                }

                val e = elevNoise.fbm(wx * 0.036, wy * 0.036, octaves = 4)
                val m = moistNoise.fbm(wx * 0.036, wy * 0.036, octaves = 4)
                val d = detailNoise.fbm(wx * 0.14, wy * 0.14, octaves = 2)
                val riv = abs(riverNoise.fbm(wx * 0.019, wy * 0.019, octaves = 3) - 0.5)

                val biome = when {
                    e > 0.72 -> BiomeType.MOUNTAINS
                    e < 0.38 && m > 0.54 -> BiomeType.SWAMP
                    e > 0.57 && m < 0.41 -> BiomeType.WASTELAND
                    m > 0.53 -> BiomeType.FOREST
                    d > 0.66 -> BiomeType.RUINS
                    else -> BiomeType.MEADOW
                }
                biomes[idx] = biome

                if (riv < 0.017 && distTown > 12.0 && biome != BiomeType.MOUNTAINS) {
                    tiles[idx] = if (riv > 0.012 || ((wx + wy) and 7) == 0) TileType.SHALLOW_WATER else TileType.WATER
                    continue
                }

                tiles[idx] = when (biome) {
                    BiomeType.MOUNTAINS -> if (e > 0.77 && d > 0.42) TileType.MOUNTAIN else TileType.GRASS
                    BiomeType.FOREST -> if (d > 0.45) TileType.TREE else TileType.GRASS
                    BiomeType.SWAMP -> when {
                        d > 0.74 -> TileType.WATER
                        d > 0.57 -> TileType.SHALLOW_WATER
                        d < 0.28 -> TileType.TREE
                        else -> TileType.GRASS
                    }
                    BiomeType.WASTELAND -> when {
                        d > 0.78 -> TileType.LAVA
                        d < 0.24 -> TileType.RUBBLE
                        else -> TileType.FLOOR
                    }
                    BiomeType.RUINS -> when {
                        d > 0.76 -> TileType.WALL
                        d > 0.65 -> TileType.RUBBLE
                        else -> TileType.FLOOR
                    }
                    BiomeType.MEADOW -> if (d > 0.76) TileType.TREE else TileType.GRASS
                    BiomeType.TOWN -> TileType.ROAD
                }
            }
        }

        val dungeons = mutableListOf<DungeonDefinition>()
        val entranceMapping = mutableMapOf<String, String>()

        // 2. Frontier Town in chunk (0,0) with Blacksmith Anvil & Morrowind Enchanter Altar
        if (cx == 0 && cy == 0) {
            for (dy in -6..6) {
                for (dx in -6..6) {
                    val tx = TOWN_X + dx
                    val ty = TOWN_Y + dy
                    val idx = ty * CHUNK_SIZE + tx
                    biomes[idx] = BiomeType.TOWN
                    tiles[idx] = if (abs(dx) == 6 || abs(dy) == 6) {
                        if (abs(dx) <= 1 || abs(dy) <= 1) TileType.ROAD else TileType.WALL
                    } else {
                        TileType.ROAD
                    }
                }
            }
            tiles[(TOWN_Y - 3) * CHUNK_SIZE + (TOWN_X - 3)] = TileType.TOWN_INN
            tiles[(TOWN_Y - 3) * CHUNK_SIZE + (TOWN_X + 3)] = TileType.TOWN_SHOP
            tiles[(TOWN_Y + 3) * CHUNK_SIZE + (TOWN_X - 3)] = TileType.TOWN_HEALER
            tiles[(TOWN_Y + 3) * CHUNK_SIZE + (TOWN_X + 3)] = TileType.TOWN_SAGE
            if (sandbox.miningSmithingEnabled) {
                tiles[TOWN_Y * CHUNK_SIZE + (TOWN_X - 3)] = TileType.ANVIL_FORGE
            }
            if (sandbox.soulEnchantingEnabled) {
                tiles[TOWN_Y * CHUNK_SIZE + (TOWN_X + 3)] = TileType.ENCHANT_ALTAR
            }
            tiles[TOWN_Y * CHUNK_SIZE + TOWN_X] = TileType.FOUNTAIN

            // Place Tier-1 starter dungeon right inside chunk (0,0) northeast wilds
            placeChunkDungeon(
                cx = 0,
                cy = 0,
                lx = 41,
                ly = 8,
                dungeonId = "dungeon_starter",
                theme = DungeonTheme.WARREN,
                maxDepth = 4,
                tier = 1,
                isFinalPit = false,
                discovered = true,
                tiles = tiles,
                rng = rng,
                dungeons = dungeons,
                entranceMapping = entranceMapping
            )
            // Place Pit of Angband beacon in nearby chunk (1,0) or directly on eastern border if desired;
            // Let's also spawn a Pit of Angband in chunk (1, 1) so the main quest is always reachable and charted!
        } else {
            // Every chunk outside (0,0) has procedural dungeon gates scaled by chunk distance!
            val isPitChunk = (cx == 1 && cy == 1)
            val spawnDungeon = isPitChunk || rng.nextBoolean(0.62)
            if (spawnDungeon) {
                val lx = rng.nextInt(10, CHUNK_SIZE - 11)
                val ly = rng.nextInt(10, CHUNK_SIZE - 11)
                val theme = if (isPitChunk) DungeonTheme.ABYSS else rng.pick(
                    listOf(DungeonTheme.WARREN, DungeonTheme.CRYPT, DungeonTheme.CAVERN, DungeonTheme.SPIRE)
                )
                val tier = if (isPitChunk) 6 else (1 + chunkDist).coerceAtLeast(1)
                val maxDepth = if (isPitChunk) 10 else (4 + chunkDist.coerceAtMost(8))
                val dId = if (isPitChunk) "dungeon_abyss" else "dungeon_${cx}_${cy}"
                placeChunkDungeon(
                    cx = cx,
                    cy = cy,
                    lx = lx,
                    ly = ly,
                    dungeonId = dId,
                    theme = theme,
                    maxDepth = maxDepth,
                    tier = tier,
                    isFinalPit = isPitChunk,
                    discovered = isPitChunk,
                    tiles = tiles,
                    rng = rng,
                    dungeons = dungeons,
                    entranceMapping = entranceMapping
                )
            }
        }

        // 3. Scatter Mineral Veins (*), Forage Bushes ("), Timber Groves (t), Shrines, Caches & Chaos Altars
        val nodeRolls = (8 * sandbox.resourceAbundance).toInt().coerceIn(3, 22)
        repeat(nodeRolls) {
            val lx = rng.nextInt(2, CHUNK_SIZE - 3)
            val ly = rng.nextInt(2, CHUNK_SIZE - 3)
            val wx = cx * CHUNK_SIZE + lx
            val wy = cy * CHUNK_SIZE + ly
            val idx = ly * CHUNK_SIZE + lx
            if (!tiles[idx].walkable || biomes[idx] == BiomeType.TOWN || "$wx,$wy" in entranceMapping) return@repeat

            val b = biomes[idx]
            val featurePool = mutableListOf<TileType>()
            if (sandbox.miningSmithingEnabled) {
                featurePool += pickWildernessOre(b, chunkDist, sandbox.soulEnchantingEnabled, rng)
                featurePool += pickWildernessOre(b, chunkDist, sandbox.soulEnchantingEnabled, rng)
            } else if (sandbox.soulEnchantingEnabled && b == BiomeType.RUINS) {
                featurePool += TileType.ORE_SOUL_SHARD
            }
            if (sandbox.foragingCampcraftEnabled) {
                featurePool += if (b == BiomeType.SWAMP) TileType.MUSHROOM_PATCH else TileType.HERB_BUSH
                featurePool += TileType.TIMBER_GROVE
            }
            featurePool += TileType.CACHE
            featurePool += TileType.SHRINE
            if (sandbox.chaosMutationsEnabled && sandbox.chaosRate > 0f && chunkDist >= 1) {
                featurePool += TileType.CHAOS_ALTAR
            }
            tiles[idx] = rng.pick(featurePool)
        }

        // 4. Ground Loot
        val groundItems = mutableListOf<Item>()
        repeat(rng.nextInt(1, 3)) {
            val lx = rng.nextInt(3, CHUNK_SIZE - 4)
            val ly = rng.nextInt(3, CHUNK_SIZE - 4)
            val wx = cx * CHUNK_SIZE + lx
            val wy = cy * CHUNK_SIZE + ly
            val key = "$wx,$wy"
            if (delta != null && key in delta.pickedLootKeys) return@repeat
            val idx = ly * CHUNK_SIZE + lx
            if (tiles[idx].walkable && biomes[idx] != BiomeType.TOWN) {
                groundItems += LootGenerator.generateLoot(
                    depth = (1 + chunkDist).coerceAtLeast(1),
                    flavorMap = flavorMap,
                    rng = rng,
                    forceRarity = if (chunkDist >= 3 && rng.nextBoolean(0.3)) ItemRarity.RARE else null,
                    posX = wx,
                    posY = wy,
                    sandbox = sandbox
                )
            }
        }

        // 5. Roaming Monsters scaled to chunkDist & Sandbox Danger
        val monsters = mutableListOf<Monster>()
        val basePop = (10 * sandbox.dangerScale).toInt().coerceIn(3, 22)
        var attempts = 0
        while (monsters.size < basePop && attempts < 140) {
            attempts++
            val lx = rng.nextInt(2, CHUNK_SIZE - 3)
            val ly = rng.nextInt(2, CHUNK_SIZE - 3)
            val wx = cx * CHUNK_SIZE + lx
            val wy = cy * CHUNK_SIZE + ly
            if (hypot((wx - TOWN_X).toDouble(), (wy - TOWN_Y).toDouble()) < 11.5) continue
            val idx = ly * CHUNK_SIZE + lx
            if (!tiles[idx].walkable || tiles[idx] == TileType.DUNGEON_ENTRANCE) continue
            if (monsters.any { it.posX == wx && it.posY == wy }) continue
            val spawnKey = "m_${cx}_${cy}_${attempts}"
            if (delta != null && spawnKey in delta.clearedMonsters) continue
            val distApprox = hypot((wx - TOWN_X).toDouble(), (wy - TOWN_Y).toDouble()).toInt()
            monsters += MonsterGenerator.spawnWildernessMonster(biomes[idx], distApprox, rng, wx, wy, sandbox)
                .copy(id = spawnKey)
        }

        // 6. Apply Sparse Deltas (player-altered tiles, campfires, explored bitmask, dropped loot)
        val used = mutableSetOf<String>()
        if (delta != null) {
            delta.modifiedTiles.forEach { (coordKey, tileType) ->
                val parts = coordKey.split(",")
                val wx = parts.getOrNull(0)?.toIntOrNull()
                val wy = parts.getOrNull(1)?.toIntOrNull()
                if (wx != null && wy != null) {
                    val lx = wx - cx * CHUNK_SIZE
                    val ly = wy - cy * CHUNK_SIZE
                    if (lx in 0 until CHUNK_SIZE && ly in 0 until CHUNK_SIZE) {
                        tiles[ly * CHUNK_SIZE + lx] = tileType
                    }
                }
            }
            used += delta.usedFeatures
            if (delta.exploredHex.isNotEmpty()) {
                decodeRleBitsInto(delta.exploredHex, explored)
            }
            groundItems += delta.droppedItems
        }

        return SingleChunk(
            cx = cx,
            cy = cy,
            tiles = tiles,
            biomes = biomes,
            explored = explored,
            monsters = monsters,
            groundItems = groundItems,
            usedFeatures = used,
            entranceMapping = entranceMapping,
            dungeons = dungeons
        )
    }

    private fun pickWildernessOre(
        biome: BiomeType,
        chunkDist: Int,
        allowSoulCrystal: Boolean,
        rng: SeededRng
    ): TileType {
        if (allowSoulCrystal && biome == BiomeType.RUINS && rng.nextBoolean(0.32)) return TileType.ORE_SOUL_SHARD
        return when {
            chunkDist >= 4 && rng.nextBoolean(0.28) -> TileType.ORE_ADAMANTITE
            chunkDist >= 3 && rng.nextBoolean(0.35) -> TileType.ORE_EBONY
            (chunkDist >= 2 || biome == BiomeType.MOUNTAINS) && rng.nextBoolean(0.42) -> TileType.ORE_MITHRIL
            rng.nextBoolean(0.55) -> TileType.ORE_IRON
            else -> TileType.ORE_COPPER
        }
    }

    private fun placeChunkDungeon(
        cx: Int,
        cy: Int,
        lx: Int,
        ly: Int,
        dungeonId: String,
        theme: DungeonTheme,
        maxDepth: Int,
        tier: Int,
        isFinalPit: Boolean,
        discovered: Boolean,
        tiles: Array<TileType>,
        rng: SeededRng,
        dungeons: MutableList<DungeonDefinition>,
        entranceMapping: MutableMap<String, String>
    ) {
        for (oy in -2..2) {
            for (ox in -2..2) {
                val tx = (lx + ox).coerceIn(1, CHUNK_SIZE - 2)
                val ty = (ly + oy).coerceIn(1, CHUNK_SIZE - 2)
                val idx = ty * CHUNK_SIZE + tx
                if (abs(ox) == 2 && abs(oy) == 2) {
                    tiles[idx] = TileType.WALL
                } else if (!tiles[idx].walkable) {
                    tiles[idx] = TileType.FLOOR
                }
            }
        }
        tiles[ly * CHUNK_SIZE + lx] = TileType.DUNGEON_ENTRANCE
        val wx = cx * CHUNK_SIZE + lx
        val wy = cy * CHUNK_SIZE + ly

        dungeons += DungeonDefinition(
            id = dungeonId,
            name = FlavorGenerator.generateDungeonName(theme, rng),
            theme = theme,
            maxDepth = maxDepth,
            dangerTier = tier,
            worldX = wx,
            worldY = wy,
            bossName = FlavorGenerator.generateBossName(theme, isFinalPit, rng),
            discovered = discovered,
            isFinalPit = isFinalPit,
            isInfiniteAbyss = true
        )
        entranceMapping["$wx,$wy"] = dungeonId
    }

    fun encodeRleBits(bits: BooleanArray): String {
        val sb = StringBuilder()
        var current = bits[0]
        var count = 0
        for (b in bits) {
            if (b == current) {
                count++
            } else {
                sb.append(if (current) 'T' else 'F').append(count).append(',')
                current = b
                count = 1
            }
        }
        sb.append(if (current) 'T' else 'F').append(count)
        return sb.toString()
    }

    fun decodeRleBitsInto(encoded: String, dest: BooleanArray) {
        var idx = 0
        val tokens = encoded.split(',')
        for (tok in tokens) {
            if (tok.length < 2) continue
            val value = tok[0] == 'T'
            val count = tok.substring(1).toIntOrNull() ?: continue
            repeat(count) {
                if (idx < dest.size) {
                    if (value) dest[idx] = true
                    idx++
                }
            }
        }
    }
}
