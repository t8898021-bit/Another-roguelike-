package com.example.game.engine

import com.example.game.model.BirthTrait
import com.example.game.model.ChunkDelta
import com.example.game.model.GameState
import com.example.game.model.HeroClass
import com.example.game.model.Item
import com.example.game.model.ItemCategory
import com.example.game.model.ItemRarity
import com.example.game.model.LogCategory
import com.example.game.model.LogEntry
import com.example.game.model.Player
import com.example.game.model.Race
import com.example.game.model.SandboxConfig
import com.example.game.model.SeededRng
import com.example.game.model.StatBlock
import com.example.game.model.TileType
import com.example.game.procgen.DungeonGenerator
import com.example.game.procgen.FlavorGenerator
import com.example.game.procgen.LootGenerator
import com.example.game.procgen.WorldChunkStreamer
import kotlin.math.abs
import kotlin.math.max

object GameEngine {

    fun createNewGame(
        heroName: String,
        race: Race,
        heroClass: HeroClass,
        trait: BirthTrait,
        stats: StatBlock,
        seedText: String,
        sandbox: SandboxConfig = SandboxConfig()
    ): GameState {
        val cleanSeedText = seedText.trim().ifEmpty { SeededRng.randomSeedString() }
        val worldSeed = SeededRng.hashSeed(cleanSeedText)
        val rng = SeededRng(worldSeed)

        val flavorMap = FlavorGenerator.generateFlavorMap(
            potionKeys = LootGenerator.potionTemplates.map { it.first },
            scrollKeys = LootGenerator.scrollTemplates.map { it.first },
            wandKeys = LootGenerator.wandTemplates.map { it.first },
            ringKeys = LootGenerator.ringTemplates.map { it.first },
            rng = rng
        )

        val stitched = WorldChunkStreamer.loadWindow(
            worldSeed = worldSeed,
            centerCx = 0,
            centerCy = 0,
            sandbox = sandbox,
            flavorMap = flavorMap,
            chunkDeltas = emptyMap(),
            existingDungeons = emptyList()
        )
        val (starterEquip, starterBag) = LootGenerator.starterItems(heroClass, rng, sandbox)
        val baseHp = (18 + race.baseHpBonus + heroClass.hitDie + (stats.con - 10) + trait.hpBonus).coerceAtLeast(18)
        val baseMp = if (heroClass.manaDie > 0) (8 + heroClass.manaDie + (stats.intel + stats.wis - 20).coerceAtLeast(0) + trait.mpBonus).coerceAtLeast(8) else trait.mpBonus

        val player = Player(
            name = heroName.trim().ifEmpty { FlavorGenerator.randomHeroName(rng) },
            race = race,
            heroClass = heroClass,
            trait = trait,
            stats = stats,
            maxHp = baseHp,
            hp = baseHp,
            maxMp = baseMp,
            mp = baseMp,
            gold = 85 + trait.goldBonus,
            posX = WorldChunkStreamer.TOWN_X,
            posY = WorldChunkStreamer.TOWN_Y + 1,
            inventory = starterBag,
            equipment = starterEquip
        )

        val townStock = LootGenerator.generateTownStock(flavorMap, 1, rng, sandbox)
        val initialIdentified = starterBag.filter { it.identified }.map { it.templateKey }.toSet()

        val initialState = GameState(
            worldSeed = worldSeed,
            seedLabel = cleanSeedText,
            townName = stitched.townName,
            sandbox = sandbox,
            player = player,
            currentLevelId = "wilderness",
            centerChunkX = 0,
            centerChunkY = 0,
            levels = mapOf("wilderness" to stitched.levelMap),
            dungeons = stitched.newlyDiscoveredDungeons,
            flavorMap = flavorMap,
            identifiedKeys = initialIdentified,
            townStock = townStock,
            logs = listOf(
                LogEntry(1, "Quest: Delve infinite wilds, forge soul-bound gear, or conquer the Pit of Angband.", LogCategory.LORE),
                LogEntry(1, "You arrive at ${stitched.townName} [${sandbox.modeLabel()}].", LogCategory.SYSTEM)
            )
        )
        return refreshFov(initialState)
    }

    fun rehydrateWildernessIfNeeded(state: GameState): GameState {
        val existingWild = state.levels["wilderness"]
        if (existingWild != null && existingWild.tileData.isNotEmpty()) return state
        val cx = WorldChunkStreamer.chunkCoord(state.player.posX)
        val cy = WorldChunkStreamer.chunkCoord(state.player.posY)
        val stitched = WorldChunkStreamer.loadWindow(
            worldSeed = state.worldSeed,
            centerCx = cx,
            centerCy = cy,
            sandbox = state.sandbox,
            flavorMap = state.flavorMap,
            chunkDeltas = state.chunkDeltas,
            existingDungeons = state.dungeons
        )
        return refreshFov(
            state.copy(
                centerChunkX = cx,
                centerChunkY = cy,
                levels = state.levels + ("wilderness" to stitched.levelMap),
                dungeons = stitched.newlyDiscoveredDungeons
            )
        )
    }

    fun refreshFov(state: GameState): GameState {
        val level = state.currentLevel
        val derived = CombatResolver.computeDerived(state.player, level.isWilderness)
        val lit = FovEngine.computeFov(level, state.player.posX, state.player.posY, derived.lightRadius)
        return state.copy(levels = state.levels + (lit.levelId to lit))
    }

    fun moveOrAttack(state: GameState, dx: Int, dy: Int, rng: SeededRng): GameState {
        if (state.gameOver) return state
        var s = state
        val level = s.currentLevel
        val tx = s.player.posX + dx
        val ty = s.player.posY + dy

        // Stream new wilderness chunk seamlessly if moving outside active chunk center
        if (!level.inBounds(tx, ty)) {
            if (!level.isWilderness) return state
            val nextCx = WorldChunkStreamer.chunkCoord(tx)
            val nextCy = WorldChunkStreamer.chunkCoord(ty)
            if (!s.sandbox.infiniteScalingEnabled && (nextCx < 0 || nextCx > 1 || nextCy < 0 || nextCy > 1)) {
                return CombatResolver.addLog(s, "The charted borderlands end here (Endless World is off).", LogCategory.SYSTEM)
            }
            s = shiftWildernessCenter(s, tx, ty)
        }

        val activeLevel = s.currentLevel
        if (!activeLevel.inBounds(tx, ty)) return s

        // Monster bump-attack
        val monster = activeLevel.monsters.find { it.posX == tx && it.posY == ty }
        if (monster != null) {
            s = CombatResolver.playerMeleeAttack(s, monster, rng)
            return advanceTurn(s, rng)
        }

        val tile = activeLevel.tileAt(tx, ty)
        if (tile == TileType.CLOSED_DOOR) {
            val opened = activeLevel.withTile(tx, ty, TileType.OPEN_DOOR)
            s = s.copy(levels = s.levels + (opened.levelId to opened))
            s = CombatResolver.addLog(s, "You swing open the heavy door.", LogCategory.SYSTEM)
            s = refreshFov(s)
            return advanceTurn(s, rng)
        }

        if (!tile.walkable) {
            if (tile == TileType.WATER) {
                s = s.copy(player = s.player.copy(thirst = s.player.maxThirst))
                return CombatResolver.addLog(s, "You drink cool river water. Thirst quenched!", LogCategory.LOOT)
            }
            return CombatResolver.addLog(s, "Blocked by ${tile.label}.", LogCategory.SYSTEM)
        }

        if (activeLevel.isWilderness && !s.sandbox.infiniteScalingEnabled) {
            val maxBound = WorldChunkStreamer.CHUNK_SIZE * 2
            if (tx !in 0 until maxBound || ty !in 0 until maxBound) {
                return CombatResolver.addLog(s, "The mist-shrouded border bars the way (Endless World is OFF).", LogCategory.SYSTEM)
            }
        }

        s = s.copy(player = s.player.copy(posX = tx, posY = ty))
        if (activeLevel.isWilderness) {
            val newCx = WorldChunkStreamer.chunkCoord(tx)
            val newCy = WorldChunkStreamer.chunkCoord(ty)
            if (newCx != s.centerChunkX || newCy != s.centerChunkY) {
                if (s.sandbox.infiniteScalingEnabled || (newCx in 0..1 && newCy in 0..1)) {
                    s = shiftWildernessCenter(s, tx, ty)
                }
            }
        }
        s = discoverNearbyDungeons(s)
        s = handleStepEvents(s, tx, ty, rng)
        s = refreshFov(s)
        return advanceTurn(s, rng)
    }

    private fun shiftWildernessCenter(state: GameState, targetX: Int, targetY: Int): GameState {
        val currentWild = state.levels["wilderness"]
        val deltasWithExplored = if (currentWild != null) {
            WorldChunkStreamer.snapshotWindowExploredToDeltas(
                level = currentWild,
                centerCx = state.centerChunkX,
                centerCy = state.centerChunkY,
                existingDeltas = state.chunkDeltas
            )
        } else state.chunkDeltas

        val newCx = WorldChunkStreamer.chunkCoord(targetX)
        val newCy = WorldChunkStreamer.chunkCoord(targetY)
        val stitched = WorldChunkStreamer.loadWindow(
            worldSeed = state.worldSeed,
            centerCx = newCx,
            centerCy = newCy,
            sandbox = state.sandbox,
            flavorMap = state.flavorMap,
            chunkDeltas = deltasWithExplored,
            existingDungeons = state.dungeons,
            existingWindow = currentWild
        )
        return state.copy(
            centerChunkX = newCx,
            centerChunkY = newCy,
            chunkDeltas = deltasWithExplored,
            levels = state.levels + ("wilderness" to stitched.levelMap),
            dungeons = stitched.newlyDiscoveredDungeons
        )
    }

    fun waitTurn(state: GameState, rng: SeededRng): GameState {
        if (state.gameOver) return state
        return advanceTurn(state, rng)
    }

    fun searchArea(state: GameState, rng: SeededRng): GameState {
        if (state.gameOver) return state
        val level = state.currentLevel
        var updatedLevel = level
        var foundCount = 0
        for (dy in -2..2) {
            for (dx in -2..2) {
                val x = state.player.posX + dx
                val y = state.player.posY + dy
                if (!updatedLevel.inBounds(x, y)) continue
                val t = updatedLevel.tileAt(x, y)
                if (t == TileType.SECRET_DOOR) {
                    updatedLevel = updatedLevel.withTile(x, y, TileType.CLOSED_DOOR)
                    foundCount++
                } else if (t == TileType.TRAP_DART || t == TileType.TRAP_PIT || t == TileType.TRAP_TELEPORT) {
                    val key = "$x,$y"
                    if (key !in updatedLevel.revealedTraps) {
                        updatedLevel = updatedLevel.copy(revealedTraps = updatedLevel.revealedTraps + key)
                        foundCount++
                    }
                }
            }
        }
        var s = state.copy(levels = state.levels + (updatedLevel.levelId to updatedLevel))
        s = if (foundCount > 0) {
            CombatResolver.addLog(s, "Sharp eyes! Revealed $foundCount hidden feature(s).", LogCategory.LORE)
        } else {
            CombatResolver.addLog(s, "You search the shadows and find nothing.", LogCategory.SYSTEM)
        }
        s = refreshFov(s)
        return advanceTurn(s, rng)
    }

    fun restUntilHealed(state: GameState, rng: SeededRng): GameState {
        if (state.gameOver) return state
        var s = state
        var rested = 0
        while (rested < 20 && !s.gameOver) {
            val visibleThreat = s.currentLevel.monsters.any { s.currentLevel.isVisible(it.posX, it.posY) }
            if (visibleThreat) {
                s = CombatResolver.addLog(s, "Rest interrupted by nearby danger!", LogCategory.DANGER)
                break
            }
            if (s.player.hp >= s.player.maxHp && s.player.mp >= s.player.maxMp && s.player.fatigue >= s.player.maxFatigue) {
                break
            }
            if (s.player.food < 80) {
                s = CombatResolver.addLog(s, "Too hungry to rest further.", LogCategory.DANGER)
                break
            }
            s = advanceTurn(s, rng, resting = true)
            rested++
        }
        if (rested > 0 && !s.gameOver) {
            s = CombatResolver.addLog(s, "Rested for $rested turns.", LogCategory.SYSTEM)
        }
        return s
    }

    fun reviveInTown(state: GameState): GameState {
        if (state.sandbox.permadeathEnabled) return state
        val goldPenalty = state.player.gold / 4
        var s = state.copy(
            gameOver = false,
            victory = false,
            deathCause = "",
            currentLevelId = "wilderness",
            player = state.player.copy(
                hp = state.player.maxHp,
                mp = state.player.maxMp,
                food = state.player.maxFood,
                thirst = state.player.maxThirst,
                fatigue = state.player.maxFatigue,
                poisonTurns = 0,
                gold = (state.player.gold - goldPenalty).coerceAtLeast(0),
                posX = WorldChunkStreamer.TOWN_X,
                posY = WorldChunkStreamer.TOWN_Y + 1
            )
        )
        s = shiftWildernessCenter(s, WorldChunkStreamer.TOWN_X, WorldChunkStreamer.TOWN_Y + 1)
        s = CombatResolver.addLog(s, "Adventure Mode: Spirit mended at ${state.townName} (-$goldPenalty gp).", LogCategory.LORE)
        return refreshFov(s)
    }

    fun stepToward(state: GameState, goalX: Int, goalY: Int, rng: SeededRng): GameState {
        if (state.gameOver) return state
        val level = state.currentLevel
        if (goalX == state.player.posX && goalY == state.player.posY) {
            return interactCurrentTile(state, rng)
        }
        val dx = goalX - state.player.posX
        val dy = goalY - state.player.posY
        if (abs(dx) <= 1 && abs(dy) <= 1) {
            return moveOrAttack(state, dx, dy, rng)
        }
        val next = Pathfinder.nextStepToward(level, state.player.posX, state.player.posY, goalX, goalY, requireExplored = true)
            ?: return CombatResolver.addLog(state, "No explored path to that tile.", LogCategory.SYSTEM)
        return moveOrAttack(state, next.first - state.player.posX, next.second - state.player.posY, rng)
    }

    fun fireRangedAt(state: GameState, targetX: Int, targetY: Int, rng: SeededRng): GameState {
        if (state.gameOver) return state
        val level = state.currentLevel
        val bow = state.player.equipment[com.example.game.model.EquipSlot.BOW.name]
            ?: return CombatResolver.addLog(state, "Equip a bow or crossbow first to fire!", LogCategory.SYSTEM)
        val monster = level.monsters.find { it.posX == targetX && it.posY == targetY }
            ?: return CombatResolver.addLog(state, "No target at that tile.", LogCategory.SYSTEM)
        if (!level.isVisible(targetX, targetY) || !FovEngine.hasLineOfSight(level, state.player.posX, state.player.posY, targetX, targetY)) {
            return CombatResolver.addLog(state, "Line of sight is blocked.", LogCategory.SYSTEM)
        }

        val derived = CombatResolver.computeDerived(state.player, level.isWilderness)
        val hitRoll = rng.nextInt(1, 20) + derived.bowHit
        val s = if (hitRoll < monster.ac + 5 && rng.nextInt(1, 20) != 20) {
            CombatResolver.addLog(state, "Your arrow whizzes past ${monster.name}.", LogCategory.COMBAT)
        } else {
            val dmg = rng.nextInt(derived.bowMin.coerceAtLeast(bow.minDmg), derived.bowMax.coerceAtLeast(bow.maxDmg))
            CombatResolver.applyDamageToMonster(state, monster, dmg, "Your ${bow.name} hits ${monster.name} for $dmg dmg!", rng)
        }
        return advanceTurn(s, rng)
    }

    fun interactCurrentTile(state: GameState, rng: SeededRng): GameState {
        if (state.gameOver) return state
        val level = state.currentLevel
        val px = state.player.posX
        val py = state.player.posY

        val itemsHere = level.groundItems.filter { it.posX == px && it.posY == py }
        if (itemsHere.isNotEmpty()) {
            return pickUpAllAtPlayer(state)
        }

        val tile = level.tileAt(px, py)
        val key = "$px,$py"
        return when {
            tile == TileType.DUNGEON_ENTRANCE -> {
                val dungeonId = level.entranceMapping[key] ?: return state
                enterDungeon(state, dungeonId, 1, rng)
            }
            tile == TileType.STAIRS_DOWN -> {
                val dId = level.dungeonId ?: return state
                val floor = level.levelId.substringAfterLast("_").toIntOrNull() ?: 1
                enterDungeon(state, dId, floor + 1, rng)
            }
            tile == TileType.STAIRS_UP -> {
                val dId = level.dungeonId ?: return state
                val floor = level.levelId.substringAfterLast("_").toIntOrNull() ?: 1
                if (floor <= 1) exitToWilderness(state, dId) else enterDungeon(state, dId, floor - 1, rng)
            }
            SurvivalCraftingEngine.isOreTile(tile) -> SurvivalCraftingEngine.mineCurrentOrAdjacent(state, rng)
            SurvivalCraftingEngine.isForageTile(tile) -> SurvivalCraftingEngine.forageCurrentOrAdjacent(state, rng)
            tile == TileType.CAMPFIRE -> SurvivalCraftingEngine.restAtCampfire(state, rng)
            tile == TileType.CHAOS_ALTAR -> useChaosAltar(state, key, rng)
            tile == TileType.SHRINE -> useShrine(state, key, rng)
            tile == TileType.FOUNTAIN -> useFountain(state, key)
            tile == TileType.SHALLOW_WATER -> {
                val s = state.copy(player = state.player.copy(thirst = state.player.maxThirst))
                CombatResolver.addLog(s, "Drank fresh stream water. Thirst quenched.", LogCategory.LOOT)
            }
            tile == TileType.CACHE -> openCache(state, key, rng)
            else -> CombatResolver.addLog(state, "Standing on ${tile.label}.", LogCategory.SYSTEM)
        }
    }

    fun pickUpAllAtPlayer(state: GameState): GameState {
        val level = state.currentLevel
        val px = state.player.posX
        val py = state.player.posY
        val here = level.groundItems.filter { it.posX == px && it.posY == py }
        if (here.isEmpty()) return state

        var bag = state.player.inventory
        var artifacts = state.artifactsFound
        var deltas = state.chunkDeltas
        var s = state
        here.forEach { raw ->
            val known = raw.templateKey in s.identifiedKeys || raw.identified
            val item = raw.copy(posX = -1, posY = -1, identified = known)
            bag = addItemToBag(bag, item)
            if (item.rarity == ItemRarity.MYTHIC && item.name !in artifacts) {
                artifacts = artifacts + item.name
            }
            if (level.isWilderness) {
                val cx = WorldChunkStreamer.chunkCoord(px)
                val cy = WorldChunkStreamer.chunkCoord(py)
                val cKey = WorldChunkStreamer.chunkKey(cx, cy)
                val cur = deltas[cKey] ?: ChunkDelta(chunkKey = cKey)
                deltas = deltas + (cKey to cur.copy(pickedLootKeys = cur.pickedLootKeys + "$px,$py"))
            }
            val label = if (item.identified) item.name else item.flavorName
            s = CombatResolver.addLog(s, "Picked up $label.", LogCategory.LOOT)
        }

        val remaining = level.groundItems.filterNot { it.posX == px && it.posY == py }
        val updatedLevel = level.copy(groundItems = remaining)
        return s.copy(
            player = s.player.copy(inventory = bag),
            chunkDeltas = deltas,
            levels = s.levels + (updatedLevel.levelId to updatedLevel),
            artifactsFound = artifacts,
            score = CombatResolver.computeScore(s, s.victory)
        )
    }

    fun fastTravelWilderness(state: GameState, destX: Int, destY: Int, destLabel: String): GameState {
        if (!state.currentLevel.isWilderness || state.gameOver) return state
        if (!state.sandbox.infiniteScalingEnabled) {
            val destCx = WorldChunkStreamer.chunkCoord(destX)
            val destCy = WorldChunkStreamer.chunkCoord(destY)
            if (destCx !in 0..1 || destCy !in 0..1) {
                return CombatResolver.addLog(state, "Cannot travel past the classic realm border (Endless World is OFF).", LogCategory.SYSTEM)
            }
        }
        val visibleThreat = state.currentLevel.monsters.any { state.currentLevel.isVisible(it.posX, it.posY) }
        if (visibleThreat) {
            return CombatResolver.addLog(state, "Cannot fast-travel while enemies are in sight!", LogCategory.DANGER)
        }
        var s = state.copy(player = state.player.copy(posX = destX, posY = destY))
        s = shiftWildernessCenter(s, destX, destY)
        s = CombatResolver.addLog(s, "You journey swiftly to $destLabel ($destX, $destY).", LogCategory.LORE)
        return refreshFov(s)
    }

    fun wordOfRecall(state: GameState, rng: SeededRng): GameState {
        return if (state.currentLevel.isWilderness) {
            if (state.player.recallLevelId == "wilderness") {
                CombatResolver.addLog(state, "You have no dungeon recall anchor yet.", LogCategory.SYSTEM)
            } else {
                val targetId = state.player.recallLevelId
                val dId = targetId.substringBeforeLast("_")
                val floor = targetId.substringAfterLast("_").toIntOrNull() ?: 1
                enterDungeon(state, dId, floor, rng)
            }
        } else {
            var s = state.copy(
                currentLevelId = "wilderness",
                player = state.player.copy(
                    recallLevelId = state.currentLevelId,
                    recallX = state.player.posX,
                    recallY = state.player.posY,
                    posX = WorldChunkStreamer.TOWN_X,
                    posY = WorldChunkStreamer.TOWN_Y + 1
                )
            )
            s = shiftWildernessCenter(s, WorldChunkStreamer.TOWN_X, WorldChunkStreamer.TOWN_Y + 1)
            s = CombatResolver.addLog(s, "Word of Recall warps you back to ${state.townName}!", LogCategory.LORE)
            refreshFov(s)
        }
    }

    private fun enterDungeon(state: GameState, dungeonId: String, floorNumber: Int, rng: SeededRng): GameState {
        val dungeon = state.dungeons.find { it.id == dungeonId } ?: return state
        val levelId = "${dungeonId}_$floorNumber"
        val existingLevel = state.levels[levelId]
        val level = existingLevel ?: DungeonGenerator.generateLevel(dungeon, floorNumber, state.worldSeed, state.flavorMap, state.sandbox)

        val goingDown = state.currentLevel.isWilderness || floorNumber > (state.currentLevelId.substringAfterLast("_").toIntOrNull() ?: 0)
        val spawnX = if (goingDown || level.stairsDownX < 0) level.stairsUpX else level.stairsDownX
        val spawnY = if (goingDown || level.stairsDownY < 0) level.stairsUpY else level.stairsDownY

        val updatedDungeons = state.dungeons.map { if (it.id == dungeonId) it.copy(discovered = true) else it }
        var s = state.copy(
            currentLevelId = levelId,
            maxDepthReached = max(state.maxDepthReached, level.depth),
            levels = state.levels + (levelId to level),
            dungeons = updatedDungeons,
            player = state.player.copy(
                posX = spawnX,
                posY = spawnY,
                recallLevelId = levelId,
                recallX = spawnX,
                recallY = spawnY
            )
        )
        s = CombatResolver.addLog(s, "Entered ${level.title}. ${level.feeling}", LogCategory.LORE)
        return refreshFov(s)
    }

    private fun exitToWilderness(state: GameState, dungeonId: String): GameState {
        val dungeon = state.dungeons.find { it.id == dungeonId } ?: return state
        var s = state.copy(
            currentLevelId = "wilderness",
            player = state.player.copy(posX = dungeon.worldX, posY = dungeon.worldY)
        )
        s = shiftWildernessCenter(s, dungeon.worldX, dungeon.worldY)
        s = CombatResolver.addLog(s, "You emerge into the open air of the Wilds.", LogCategory.LORE)
        return refreshFov(s)
    }

    private fun handleStepEvents(state: GameState, x: Int, y: Int, rng: SeededRng): GameState {
        val level = state.currentLevel
        var s = state
        val key = "$x,$y"
        val tile = level.tileAt(x, y)

        if ((tile == TileType.TRAP_DART || tile == TileType.TRAP_PIT || tile == TileType.TRAP_TELEPORT) && key !in level.usedFeatures) {
            val revealed = level.copy(revealedTraps = level.revealedTraps + key, usedFeatures = level.usedFeatures + key)
            s = s.copy(levels = s.levels + (revealed.levelId to revealed))
            when (tile) {
                TileType.TRAP_DART -> {
                    val dmg = rng.nextInt(4, 9 + level.depth)
                    s = CombatResolver.damagePlayer(s, dmg, "A poisoned dart shoots from the wall! (-$dmg HP)", "Killed by a Dart Trap")
                }
                TileType.TRAP_PIT -> {
                    val dmg = rng.nextInt(6, 12 + level.depth)
                    s = CombatResolver.damagePlayer(s, dmg, "You tumble into a spiked pit! (-$dmg HP)", "Fell into a Spiked Pit")
                }
                TileType.TRAP_TELEPORT -> {
                    s = TownAndSkillsEngine.teleportPlayerRandomly(s, 5, 12, rng, "You step on a Phase Trap and warp across the floor!")
                }
                else -> {}
            }
        }

        if (tile == TileType.CACHE && key !in s.currentLevel.usedFeatures) {
            s = openCache(s, key, rng)
        }

        val itemsHere = s.currentLevel.groundItems.filter { it.posX == x && it.posY == y }
        if (itemsHere.isNotEmpty()) {
            val first = itemsHere.first()
            val label = if (first.identified || first.templateKey in s.identifiedKeys) first.name else first.flavorName
            val suffix = if (itemsHere.size > 1) " (+${itemsHere.size - 1} more)" else ""
            s = CombatResolver.addLog(s, "You see $label$suffix here.", LogCategory.LOOT)
        }
        return s
    }

    private fun openCache(state: GameState, key: String, rng: SeededRng): GameState {
        val level = state.currentLevel
        if (key in level.usedFeatures) return state
        val gold = rng.nextInt(20, 55 + level.depth * 12)
        val item = LootGenerator.generateLoot(
            depth = level.depth.coerceAtLeast(1) + 1,
            flavorMap = state.flavorMap,
            rng = rng,
            forceRarity = if (rng.nextBoolean(0.4)) ItemRarity.RARE else ItemRarity.UNCOMMON,
            sandbox = state.sandbox
        )
        val bag = addItemToBag(state.player.inventory, item.copy(identified = item.templateKey in state.identifiedKeys || item.identified))
        val updatedLvl = level.withTile(state.player.posX, state.player.posY, TileType.FLOOR)
            .copy(usedFeatures = level.usedFeatures + key)
        var s = SurvivalCraftingEngine.recordWildernessTileDelta(state, state.player.posX, state.player.posY, TileType.FLOOR)
        return CombatResolver.addLog(
            s.copy(
                player = state.player.copy(gold = state.player.gold + gold, inventory = bag),
                levels = s.levels + (updatedLvl.levelId to updatedLvl)
            ),
            "Opened Hidden Cache! Found $gold gp and ${if (item.identified) item.name else item.flavorName}.",
            LogCategory.LOOT
        )
    }

    private fun useChaosAltar(state: GameState, key: String, rng: SeededRng): GameState {
        val level = state.currentLevel
        if (key in level.usedFeatures) {
            return CombatResolver.addLog(state, "The Altar of Chaos lies dormant.", LogCategory.LORE)
        }
        val updatedLvl = level.copy(usedFeatures = level.usedFeatures + key)
        var s = state.copy(levels = state.levels + (updatedLvl.levelId to updatedLvl))
        if (level.isWilderness) {
            val cx = WorldChunkStreamer.chunkCoord(state.player.posX)
            val cy = WorldChunkStreamer.chunkCoord(state.player.posY)
            val cKey = WorldChunkStreamer.chunkKey(cx, cy)
            val cur = s.chunkDeltas[cKey] ?: ChunkDelta(chunkKey = cKey)
            s = s.copy(chunkDeltas = s.chunkDeltas + (cKey to cur.copy(usedFeatures = cur.usedFeatures + key)))
        }
        return SurvivalCraftingEngine.grantRandomMutation(s, rng, "The Altar of Chaos")
    }

    private fun useShrine(state: GameState, key: String, rng: SeededRng): GameState {
        val level = state.currentLevel
        if (key in level.usedFeatures) {
            return CombatResolver.addLog(state, "This ancient wayshrine has already bestowed its blessing.", LogCategory.LORE)
        }
        val updatedLvl = level.copy(usedFeatures = level.usedFeatures + key)
        var s = state.copy(levels = state.levels + (updatedLvl.levelId to updatedLvl))
        return when (rng.nextInt(0, 3)) {
            0 -> {
                s = s.copy(player = s.player.copy(maxHp = s.player.maxHp + 8, hp = s.player.maxHp + 8, mp = s.player.maxMp))
                CombatResolver.addLog(s, "Wayshrine Blessing: Your vitality deepens! (+8 Max HP, full heal)", LogCategory.LEVEL_UP)
            }
            1 -> {
                val exp = CharArray(updatedLvl.width * updatedLvl.height) { '1' }
                s = s.copy(levels = s.levels + (updatedLvl.levelId to updatedLvl.copy(exploredData = String(exp))))
                CombatResolver.addLog(s, "Wayshrine Vision: Surrounding lands reveal themselves on your map!", LogCategory.LORE)
            }
            2 -> {
                s = s.copy(player = s.player.copy(resistTurns = s.player.resistTurns + 20, hasteTurns = s.player.hasteTurns + 10))
                CombatResolver.addLog(s, "Wayshrine Ward: Elemental resistance & swiftness surge within you!", LogCategory.LEVEL_UP)
            }
            else -> {
                val gift = LootGenerator.generateLoot(level.depth + 2, s.flavorMap, rng, ItemRarity.RARE, sandbox = s.sandbox).copy(identified = true)
                s = s.copy(player = s.player.copy(inventory = addItemToBag(s.player.inventory, gift)))
                CombatResolver.addLog(s, "Wayshrine Offering: Discovered ${gift.name} at the altar!", LogCategory.LOOT)
            }
        }
    }

    private fun useFountain(state: GameState, key: String): GameState {
        val level = state.currentLevel
        if (key in level.usedFeatures) {
            return CombatResolver.addLog(state, "The fountain basin is dry.", LogCategory.SYSTEM)
        }
        val updatedLvl = level.copy(usedFeatures = level.usedFeatures + key)
        val p = state.player.copy(
            hp = (state.player.hp + state.player.maxHp / 2).coerceAtMost(state.player.maxHp),
            mp = (state.player.mp + state.player.maxMp / 2).coerceAtMost(state.player.maxMp),
            thirst = state.player.maxThirst,
            poisonTurns = 0
        )
        return CombatResolver.addLog(
            state.copy(player = p, levels = state.levels + (updatedLvl.levelId to updatedLvl)),
            "Cool crystal water restores HP, MP, thirst, and cleanses toxins!",
            LogCategory.LOOT
        )
    }

    private fun discoverNearbyDungeons(state: GameState): GameState {
        if (!state.currentLevel.isWilderness) return state
        val px = state.player.posX
        val py = state.player.posY
        var newlyDiscovered: String? = null
        val updatedDungeons = state.dungeons.map { d ->
            if (!d.discovered && max(abs(d.worldX - px), abs(d.worldY - py)) <= 9) {
                newlyDiscovered = d.name
                d.copy(discovered = true)
            } else d
        }
        var s = state.copy(dungeons = updatedDungeons)
        if (newlyDiscovered != null) {
            s = CombatResolver.addLog(s, "Discovered dungeon entrance: $newlyDiscovered!", LogCategory.LORE)
        }
        return s
    }

    fun advanceTurn(state: GameState, rng: SeededRng, resting: Boolean = false): GameState {
        if (state.gameOver) return state
        var s = state.copy(turnCount = state.turnCount + 1)
        var p = s.player

        // Gentle Morrowind recharge on enchanted equipment every 8 turns
        if (s.turnCount % 8 == 0) {
            val recharged = p.equipment.mapValues { (_, item) ->
                if (item.enchantMaxCharge > 0 && item.enchantCharge < item.enchantMaxCharge) {
                    item.copy(enchantCharge = (item.enchantCharge + 2).coerceAtMost(item.enchantMaxCharge))
                } else item
            }
            p = p.copy(equipment = recharged)
        }

        val nearCampfire = s.currentLevel.tileAt(p.posX, p.posY) == TileType.CAMPFIRE
        val regenRate = if (resting || nearCampfire) 2 else 6
        if (s.turnCount % regenRate == 0 && p.food > 0 && p.poisonTurns == 0) {
            val hpStep = if (nearCampfire) 2 else 1
            val mpStep = if (com.example.game.model.ChaosMutation.ARCANE_FOUNTAIN in p.mutations || nearCampfire) 2 else 1
            p = p.copy(
                hp = (p.hp + hpStep).coerceAtMost(p.maxHp),
                mp = if (p.maxMp > 0) (p.mp + mpStep).coerceAtMost(p.maxMp) else p.mp
            )
        }
        if (p.poisonTurns > 0) {
            p = p.copy(poisonTurns = p.poisonTurns - 1)
            s = s.copy(player = p)
            s = CombatResolver.damagePlayer(s, 2, "Poison burns in your veins (-2 HP).", "Succumbed to lethal poison")
            if (s.gameOver) return s
            p = s.player
        }

        val drainNeeds = s.sandbox.survivalNeedsEnabled
        val nextFood = if (drainNeeds) (p.food - 1).coerceAtLeast(0) else p.food
        val nextThirst = if (drainNeeds) (p.thirst - 1).coerceAtLeast(0) else p.thirst
        val nextFatigue = if (drainNeeds && !resting) (p.fatigue - 1).coerceAtLeast(0) else p.fatigue

        p = p.copy(
            food = nextFood,
            thirst = nextThirst,
            fatigue = if (resting) (p.fatigue + 12).coerceAtMost(p.maxFatigue) else nextFatigue,
            hasteTurns = (p.hasteTurns - 1).coerceAtLeast(0),
            shieldTurns = (p.shieldTurns - 1).coerceAtLeast(0),
            resistTurns = (p.resistTurns - 1).coerceAtLeast(0),
            soulTrapCastTurns = (p.soulTrapCastTurns - 1).coerceAtLeast(0)
        )
        s = s.copy(player = p)
        if (drainNeeds && (nextFood == 0 || nextThirst == 0) && s.turnCount % 5 == 0) {
            val reason = if (nextThirst == 0) "Parched! Drink water or stew." else "You are starving! Eat food soon."
            val death = if (nextThirst == 0) "Died of thirst in the wilds" else "Starved in the wilderness"
            s = CombatResolver.damagePlayer(s, 1, reason, death)
            if (s.gameOver) return s
        }

        return CombatResolver.monsterTurn(s, rng)
    }

    fun addItemToBag(bag: List<Item>, newItem: Item): List<Item> {
        val stackable = newItem.category in listOf(
            ItemCategory.POTION, ItemCategory.SCROLL, ItemCategory.FOOD,
            ItemCategory.ORE, ItemCategory.INGOT, ItemCategory.HERB, ItemCategory.TIMBER
        ) || (newItem.category == ItemCategory.SOUL_GEM && newItem.trappedSoulPower == 0)
        if (stackable) {
            val idx = bag.indexOfFirst { it.templateKey == newItem.templateKey && it.identified == newItem.identified && it.trappedSoulPower == 0 }
            if (idx >= 0) {
                return bag.toMutableList().apply {
                    this[idx] = this[idx].copy(quantity = this[idx].quantity + newItem.quantity)
                }
            }
        }
        return bag + newItem
    }
}
