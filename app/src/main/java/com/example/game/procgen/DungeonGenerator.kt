package com.example.game.procgen

import com.example.game.model.BiomeType
import com.example.game.model.DungeonDefinition
import com.example.game.model.DungeonTheme
import com.example.game.model.Item
import com.example.game.model.ItemRarity
import com.example.game.model.LevelMap
import com.example.game.model.Monster
import com.example.game.model.SandboxConfig
import com.example.game.model.SeededRng
import com.example.game.model.TileType
import com.example.game.model.VaultType
import kotlin.math.abs

object DungeonGenerator {

    const val DUNGEON_WIDTH = 64
    const val DUNGEON_HEIGHT = 48

    private data class Room(
        val x: Int,
        val y: Int,
        val w: Int,
        val h: Int,
        val isVault: Boolean = false,
        val vaultType: VaultType? = null
    ) {
        val cx: Int get() = x + w / 2
        val cy: Int get() = y + h / 2
    }

    fun generateLevel(
        dungeon: DungeonDefinition,
        floorNumber: Int,
        worldSeed: Long,
        flavorMap: Map<String, String>,
        sandbox: SandboxConfig = SandboxConfig()
    ): LevelMap {
        val rng = SeededRng(worldSeed xor (dungeon.id.hashCode().toLong() shl 16) xor (floorNumber * 9973L))
        val w = DUNGEON_WIDTH
        val h = DUNGEON_HEIGHT
        val tiles = Array(w * h) { TileType.WALL }
        val biome = when (dungeon.theme) {
            DungeonTheme.CRYPT -> BiomeType.RUINS
            DungeonTheme.CAVERN -> BiomeType.WASTELAND
            DungeonTheme.WARREN -> BiomeType.FOREST
            DungeonTheme.SPIRE -> BiomeType.RUINS
            DungeonTheme.ABYSS -> BiomeType.WASTELAND
        }

        val vaultOdds = if (sandbox.specialVaultsEnabled) (0.28 * sandbox.vaultFrequency).coerceIn(0.05, 0.78) else 0.0
        val rooms = mutableListOf<Room>()
        val targetRooms = rng.nextInt(10, 15)
        var tries = 0
        while (rooms.size < targetRooms && tries < 240) {
            tries++
            val isVault = sandbox.specialVaultsEnabled &&
                rooms.size >= 3 &&
                floorNumber >= 2 &&
                rooms.none { it.isVault } &&
                rng.nextBoolean(vaultOdds)
            val vaultType = if (isVault) rng.pick(VaultType.entries) else null
            val rw = if (isVault) rng.nextInt(10, 13) else rng.nextInt(5, 11)
            val rh = if (isVault) rng.nextInt(8, 11) else rng.nextInt(4, 8)
            val rx = rng.nextInt(2, w - rw - 3)
            val ry = rng.nextInt(2, h - rh - 3)
            val candidate = Room(rx, ry, rw, rh, isVault, vaultType)
            val overlaps = rooms.any { other ->
                rx <= other.x + other.w + 1 && rx + rw + 1 >= other.x &&
                    ry <= other.y + other.h + 1 && ry + rh + 1 >= other.y
            }
            if (!overlaps) {
                rooms += candidate
                carveRoom(tiles, w, candidate, dungeon.theme, sandbox, rng)
            }
        }

        if (rooms.size < 2) {
            val r1 = Room(4, 4, 8, 6)
            val r2 = Room(48, 36, 8, 6)
            rooms += r1
            rooms += r2
            carveRoom(tiles, w, r1, dungeon.theme, sandbox, rng)
            carveRoom(tiles, w, r2, dungeon.theme, sandbox, rng)
        }

        for (i in 1 until rooms.size) {
            carveCorridor(tiles, w, h, rooms[i - 1], rooms[i], rng)
        }
        repeat(2) {
            val a = rng.pick(rooms)
            val b = rng.pick(rooms)
            if (a != b) carveCorridor(tiles, w, h, a, b, rng)
        }

        // Theme hazards
        if (dungeon.theme == DungeonTheme.CAVERN || dungeon.theme == DungeonTheme.ABYSS) {
            repeat(3) {
                val room = rng.pick(rooms.drop(1))
                if (!room.isVault && room.w >= 6 && room.h >= 5) {
                    tiles[room.cy * w + room.cx] = TileType.LAVA
                }
            }
        } else if (dungeon.theme == DungeonTheme.WARREN || dungeon.theme == DungeonTheme.CRYPT) {
            repeat(2) {
                val room = rng.pick(rooms.drop(1))
                if (!room.isVault && room.w >= 6 && room.h >= 5) {
                    tiles[room.cy * w + room.cx] = TileType.SHALLOW_WATER
                }
            }
        }

        // Stairs Up & Unbounded Stairs Down when infiniteScalingEnabled
        val startRoom = rooms.first()
        val endRoom = rooms.last()
        val upX = startRoom.cx
        val upY = startRoom.cy
        tiles[upY * w + upX] = TileType.STAIRS_UP

        val isBossFloor = floorNumber == dungeon.maxDepth
        val hasDownStairs = !isBossFloor || sandbox.infiniteScalingEnabled || dungeon.isInfiniteAbyss
        var downX = -1
        var downY = -1
        if (hasDownStairs) {
            downX = if (isBossFloor) (endRoom.cx + 1).coerceAtMost(endRoom.x + endRoom.w - 2) else endRoom.cx
            downY = endRoom.cy
            tiles[downY * w + downX] = TileType.STAIRS_DOWN
        }

        // Fountains, Shrines & Chaos Altars
        repeat(rng.nextInt(1, 3)) {
            val r = rng.pick(rooms)
            val fx = rng.nextInt(r.x + 1, r.x + r.w - 2)
            val fy = rng.nextInt(r.y + 1, r.y + r.h - 2)
            if (tiles[fy * w + fx] == TileType.FLOOR) {
                tiles[fy * w + fx] = when {
                    sandbox.chaosMutationsEnabled && sandbox.chaosRate > 0f && rng.nextBoolean((0.28 * sandbox.chaosRate).coerceAtMost(0.6)) -> TileType.CHAOS_ALTAR
                    rng.nextBoolean(0.65) -> TileType.FOUNTAIN
                    else -> TileType.SHRINE
                }
            }
        }

        // Dungeon Mineral Seams & Luminous Fungi (respects modular gathering toggles)
        val effectiveDepth = dungeon.dangerTier + floorNumber - 1
        if (sandbox.miningSmithingEnabled || sandbox.foragingCampcraftEnabled || sandbox.soulEnchantingEnabled) {
            val nodeCount = ((2 + floorNumber / 2) * sandbox.resourceAbundance).toInt().coerceIn(1, 10)
            repeat(nodeCount) {
                val r = rng.pick(rooms.drop(1))
                val nx = rng.nextInt(r.x, r.x + r.w - 1)
                val ny = rng.nextInt(r.y, r.y + r.h - 1)
                if (tiles[ny * w + nx] == TileType.FLOOR) {
                    val resTile = pickDungeonResourceTile(effectiveDepth, dungeon.theme, sandbox, rng)
                    if (resTile != null) tiles[ny * w + nx] = resTile
                }
            }
        }

        // Traps
        repeat(rng.nextInt(3, 6 + floorNumber.coerceAtMost(12))) {
            val r = rng.pick(rooms.drop(1))
            val tx = rng.nextInt(r.x, r.x + r.w - 1)
            val ty = rng.nextInt(r.y, r.y + r.h - 1)
            if (tiles[ty * w + tx] == TileType.FLOOR) {
                tiles[ty * w + tx] = rng.pick(listOf(TileType.TRAP_DART, TileType.TRAP_PIT, TileType.TRAP_TELEPORT))
            }
        }

        // Monsters & Loot
        val monsters = mutableListOf<Monster>()
        val groundItems = mutableListOf<Item>()

        rooms.forEachIndexed { idx, room ->
            if (idx == 0) return@forEachIndexed
            if (room.isVault) {
                repeat(rng.nextInt(3, 5)) {
                    val mx = rng.nextInt(room.x + 1, room.x + room.w - 2)
                    val my = rng.nextInt(room.y + 1, room.y + room.h - 2)
                    if (tiles[my * w + mx].walkable && monsters.none { it.posX == mx && it.posY == my }) {
                        monsters += MonsterGenerator.spawnDungeonMonster(effectiveDepth, dungeon.theme, rng, mx, my, isEliteVault = true, sandbox = sandbox)
                    }
                }
                repeat(rng.nextInt(3, 5)) {
                    val ix = rng.nextInt(room.x + 1, room.x + room.w - 2)
                    val iy = rng.nextInt(room.y + 1, room.y + room.h - 2)
                    if (tiles[iy * w + ix].walkable) {
                        val rarity = rng.weightedPick(
                            listOf(ItemRarity.RARE to 45, ItemRarity.EPIC to 38, ItemRarity.MYTHIC to 17)
                        )
                        groundItems += LootGenerator.generateLoot(effectiveDepth + 2, flavorMap, rng, rarity, ix, iy, sandbox)
                    }
                }
            } else {
                val mCount = rng.nextInt(1, 3)
                repeat(mCount) {
                    val mx = rng.nextInt(room.x, room.x + room.w - 1)
                    val my = rng.nextInt(room.y, room.y + room.h - 1)
                    if (tiles[my * w + mx].walkable && monsters.none { it.posX == mx && it.posY == my }) {
                        monsters += MonsterGenerator.spawnDungeonMonster(effectiveDepth, dungeon.theme, rng, mx, my, sandbox = sandbox)
                    }
                }
                if (rng.nextBoolean(0.55)) {
                    val ix = rng.nextInt(room.x, room.x + room.w - 1)
                    val iy = rng.nextInt(room.y, room.y + room.h - 1)
                    if (tiles[iy * w + ix].walkable) {
                        groundItems += LootGenerator.generateLoot(effectiveDepth, flavorMap, rng, posX = ix, posY = iy, sandbox = sandbox)
                    }
                }
            }
        }

        // Boss spawn on milestone floor (or mini-overlords every 10 infinite floors!)
        val infiniteBoss = floorNumber > dungeon.maxDepth && floorNumber % 10 == 0
        if ((isBossFloor && !dungeon.bossDefeated) || infiniteBoss) {
            val bossX = endRoom.cx
            val bossY = endRoom.cy
            monsters.removeAll { it.posX == bossX && it.posY == bossY }
            val bossTitle = if (infiniteBoss) "${FlavorGenerator.generateBossName(dungeon.theme, false, rng)} (Depth $floorNumber)" else dungeon.bossName
            monsters += MonsterGenerator.spawnBoss(
                name = bossTitle,
                depth = effectiveDepth,
                theme = dungeon.theme,
                isOverlord = dungeon.isFinalPit && isBossFloor,
                rng = rng,
                x = bossX,
                y = bossY,
                sandbox = sandbox
            )
            repeat(2) {
                val ix = (bossX + rng.nextInt(-1, 1)).coerceIn(1, w - 2)
                val iy = (bossY + rng.nextInt(-1, 1)).coerceIn(1, h - 2)
                if (tiles[iy * w + ix].walkable) {
                    val r = if (dungeon.isFinalPit || infiniteBoss) ItemRarity.MYTHIC else rng.pick(listOf(ItemRarity.EPIC, ItemRarity.MYTHIC))
                    groundItems += LootGenerator.generateLoot(effectiveDepth + 2, flavorMap, rng, r, ix, iy, sandbox)
                }
            }
        }

        val vaultRoom = rooms.firstOrNull { it.isVault }
        val feeling = when {
            isBossFloor && !dungeon.bossDefeated -> "An overwhelming presence stirs in the depths ahead!"
            infiniteBoss -> "An Abyssal Warden guards this endless depth!"
            vaultRoom != null -> "You sense a ${vaultRoom.vaultType?.displayName ?: "Vault"} hidden on this floor..."
            floorNumber > dungeon.maxDepth -> "Beyond the charted depths, reality fractures into infinite stone..."
            effectiveDepth >= 6 -> "You have a grim feeling about the perils lurking here."
            rng.nextBoolean(0.4) -> "A faint breeze carries the scent of old gold and ore."
            else -> dungeon.theme.flavorNote
        }

        val tileStr = String(CharArray(w * h) { ('A'.code + tiles[it].ordinal).toChar() })
        val biomeChar = ('A'.code + biome.ordinal).toChar()
        val biomeStr = CharArray(w * h) { biomeChar }.let { String(it) }
        val emptyMask = "0".repeat(w * h)

        return LevelMap(
            levelId = "${dungeon.id}_$floorNumber",
            title = "${dungeon.name} • Depth $floorNumber",
            depth = effectiveDepth,
            width = w,
            height = h,
            isWilderness = false,
            dungeonId = dungeon.id,
            feeling = feeling,
            tileData = tileStr,
            biomeData = biomeStr,
            exploredData = emptyMask,
            visibleData = emptyMask,
            stairsUpX = upX,
            stairsUpY = upY,
            stairsDownX = downX,
            stairsDownY = downY,
            monsters = monsters,
            groundItems = groundItems
        )
    }

    private fun pickDungeonResourceTile(
        depth: Int,
        theme: DungeonTheme,
        sandbox: SandboxConfig,
        rng: SeededRng
    ): TileType? {
        if (sandbox.foragingCampcraftEnabled && theme == DungeonTheme.WARREN && rng.nextBoolean(0.45)) {
            return TileType.MUSHROOM_PATCH
        }
        if (sandbox.soulEnchantingEnabled && rng.nextBoolean(0.24)) {
            return TileType.ORE_SOUL_SHARD
        }
        if (sandbox.miningSmithingEnabled) {
            return when {
                depth >= 12 && rng.nextBoolean(0.35) -> TileType.ORE_ADAMANTITE
                depth >= 8 && rng.nextBoolean(0.35) -> TileType.ORE_EBONY
                depth >= 5 && rng.nextBoolean(0.38) -> TileType.ORE_MITHRIL
                depth >= 2 -> TileType.ORE_IRON
                else -> TileType.ORE_COPPER
            }
        }
        return if (sandbox.foragingCampcraftEnabled) TileType.MUSHROOM_PATCH else null
    }

    private fun carveRoom(
        tiles: Array<TileType>,
        w: Int,
        room: Room,
        theme: DungeonTheme,
        sandbox: SandboxConfig,
        rng: SeededRng
    ) {
        val floorKind = if (room.isVault) TileType.VAULT_FLOOR else TileType.FLOOR
        for (y in room.y until room.y + room.h) {
            for (x in room.x until room.x + room.w) {
                tiles[y * w + x] = floorKind
            }
        }
        if (room.isVault && room.w >= 8 && room.h >= 7) {
            when (room.vaultType) {
                VaultType.DRAGON_LAIR -> {
                    tiles[room.cy * w + room.cx] = TileType.LAVA
                    if (sandbox.miningSmithingEnabled) {
                        tiles[(room.y + 1) * w + (room.x + 1)] = TileType.ORE_ADAMANTITE
                    }
                    if (sandbox.soulEnchantingEnabled) {
                        tiles[(room.y + room.h - 2) * w + (room.x + room.w - 2)] = TileType.ORE_SOUL_SHARD
                    }
                }
                VaultType.BUBBLE_VAULT -> {
                    for (x in room.x + 2 until room.x + room.w - 2 step 3) {
                        tiles[(room.y + 1) * w + x] = TileType.WALL
                        tiles[(room.y + room.h - 2) * w + x] = TileType.WALL
                    }
                    tiles[room.cy * w + room.cx] = TileType.CACHE
                }
                VaultType.CHECKERBOARD -> {
                    for (y in room.y + 2 until room.y + room.h - 2 step 2) {
                        for (x in room.x + 2 until room.x + room.w - 2 step 2) {
                            tiles[y * w + x] = TileType.WALL
                        }
                    }
                }
                VaultType.SUNKEN_TOMB -> {
                    tiles[room.cy * w + room.cx] = if (sandbox.chaosMutationsEnabled) TileType.CHAOS_ALTAR else TileType.SHRINE
                    tiles[(room.y + 1) * w + (room.x + 1)] = TileType.WALL
                    tiles[(room.y + 1) * w + (room.x + room.w - 2)] = TileType.WALL
                    tiles[(room.y + room.h - 2) * w + (room.x + 1)] = TileType.WALL
                    tiles[(room.y + room.h - 2) * w + (room.x + room.w - 2)] = TileType.WALL
                }
                else -> {
                    tiles[(room.y + 1) * w + (room.x + 1)] = TileType.WALL
                    tiles[(room.y + 1) * w + (room.x + room.w - 2)] = TileType.WALL
                    tiles[(room.y + room.h - 2) * w + (room.x + 1)] = TileType.WALL
                    tiles[(room.y + room.h - 2) * w + (room.x + room.w - 2)] = TileType.WALL
                }
            }
        } else if (theme == DungeonTheme.WARREN && rng.nextBoolean(0.45)) {
            val rx = rng.nextInt(room.x + 1, room.x + room.w - 2)
            val ry = rng.nextInt(room.y + 1, room.y + room.h - 2)
            tiles[ry * w + rx] = TileType.RUBBLE
        }
    }

    private fun carveCorridor(
        tiles: Array<TileType>,
        w: Int,
        h: Int,
        a: Room,
        b: Room,
        rng: SeededRng
    ) {
        var cx = a.cx
        var cy = a.cy
        val horizFirst = rng.nextBoolean()
        if (horizFirst) {
            while (cx != b.cx) {
                cx += if (b.cx > cx) 1 else -1
                placeCorridorTile(tiles, w, cx, cy, a, b, rng)
            }
            while (cy != b.cy) {
                cy += if (b.cy > cy) 1 else -1
                placeCorridorTile(tiles, w, cx, cy, a, b, rng)
            }
        } else {
            while (cy != b.cy) {
                cy += if (b.cy > cy) 1 else -1
                placeCorridorTile(tiles, w, cx, cy, a, b, rng)
            }
            while (cx != b.cx) {
                cx += if (b.cx > cx) 1 else -1
                placeCorridorTile(tiles, w, cx, cy, a, b, rng)
            }
        }
    }

    private fun placeCorridorTile(
        tiles: Array<TileType>,
        w: Int,
        x: Int,
        y: Int,
        a: Room,
        b: Room,
        rng: SeededRng
    ) {
        val idx = y * w + x
        if (tiles[idx] == TileType.WALL) {
            val onEdgeA = (x == a.x - 1 || x == a.x + a.w) && y in a.y until (a.y + a.h) ||
                (y == a.y - 1 || y == a.y + a.h) && x in a.x until (a.x + a.w)
            val onEdgeB = (x == b.x - 1 || x == b.x + b.w) && y in b.y until (b.y + b.h) ||
                (y == b.y - 1 || y == b.y + b.h) && x in b.x until (b.x + b.w)
            tiles[idx] = when {
                (onEdgeA || onEdgeB) && rng.nextBoolean(0.45) -> TileType.CLOSED_DOOR
                (onEdgeA || onEdgeB) && rng.nextBoolean(0.12) -> TileType.SECRET_DOOR
                else -> TileType.FLOOR
            }
        }
    }
}
