package com.example.game.procgen

import com.example.game.model.BiomeType
import com.example.game.model.DungeonTheme
import com.example.game.model.Monster
import com.example.game.model.MonsterAbility
import com.example.game.model.MonsterMutation
import com.example.game.model.SandboxConfig
import com.example.game.model.SeededRng
import java.util.UUID
import kotlin.math.roundToInt

object MonsterGenerator {

    private data class Archetype(
        val name: String,
        val glyph: String,
        val colorHex: Long,
        val minDepth: Int,
        val baseHp: Int,
        val ac: Int,
        val speed: Int,
        val minDmg: Int,
        val maxDmg: Int,
        val xp: Int,
        val ability: MonsterAbility = MonsterAbility.NONE,
        val tags: List<String> = emptyList(),
        val biomes: List<BiomeType> = emptyList(),
        val themes: List<DungeonTheme> = emptyList()
    )

    private val bestiary = listOf(
        Archetype("Cave Rat", "r", 0xFFA68B6B, 0, 8, 2, 110, 2, 4, 8, tags = listOf("Beast"), biomes = listOf(BiomeType.MEADOW, BiomeType.RUINS), themes = listOf(DungeonTheme.WARREN, DungeonTheme.CRYPT)),
        Archetype("Wild Wolf", "C", 0xFFB0B8C4, 0, 14, 3, 120, 3, 6, 14, tags = listOf("Beast"), biomes = listOf(BiomeType.MEADOW, BiomeType.FOREST)),
        Archetype("Kobold Skirmisher", "k", 0xFF7FD17A, 0, 15, 4, 110, 3, 7, 16, tags = listOf("Orc"), biomes = listOf(BiomeType.MEADOW, BiomeType.FOREST, BiomeType.RUINS), themes = listOf(DungeonTheme.WARREN, DungeonTheme.CAVERN)),
        Archetype("Bog Slime", "j", 0xFF5FB366, 1, 20, 2, 95, 4, 7, 18, MonsterAbility.POISON_SPIT, listOf("Ooze"), listOf(BiomeType.SWAMP), listOf(DungeonTheme.WARREN)),
        Archetype("Snaga Orc", "o", 0xFFE07A5F, 1, 22, 5, 110, 4, 9, 22, tags = listOf("Orc"), biomes = listOf(BiomeType.FOREST, BiomeType.WASTELAND, BiomeType.RUINS), themes = listOf(DungeonTheme.CAVERN, DungeonTheme.WARREN)),
        Archetype("Decrepit Skeleton", "s", 0xFFEAE2D0, 1, 20, 6, 105, 4, 8, 22, tags = listOf("Undead"), biomes = listOf(BiomeType.RUINS), themes = listOf(DungeonTheme.CRYPT, DungeonTheme.SPIRE)),
        Archetype("Giant Wood Spider", "S", 0xFF9C72C9, 2, 26, 6, 120, 5, 10, 28, MonsterAbility.POISON_SPIT, listOf("Beast"), listOf(BiomeType.FOREST, BiomeType.SWAMP), listOf(DungeonTheme.WARREN)),
        Archetype("Shadow Rogue", "p", 0xFF748CAB, 2, 25, 7, 120, 5, 11, 30, MonsterAbility.STEAL_GOLD, listOf("Humanoid"), listOf(BiomeType.RUINS, BiomeType.MEADOW), listOf(DungeonTheme.SPIRE)),
        Archetype("Mire Ghoul", "z", 0xFF74A57F, 3, 34, 6, 105, 6, 12, 36, MonsterAbility.POISON_SPIT, listOf("Undead"), listOf(BiomeType.SWAMP, BiomeType.RUINS), listOf(DungeonTheme.CRYPT)),
        Archetype("Uruk Raider", "o", 0xFFD9534F, 3, 40, 8, 115, 7, 14, 42, tags = listOf("Orc"), biomes = listOf(BiomeType.WASTELAND, BiomeType.MOUNTAINS), themes = listOf(DungeonTheme.CAVERN, DungeonTheme.ABYSS)),
        Archetype("Frost Stalker", "W", 0xFF7AD7F0, 4, 42, 8, 120, 7, 14, 48, MonsterAbility.FROST_BOLT, listOf("Elemental"), listOf(BiomeType.MOUNTAINS), listOf(DungeonTheme.SPIRE)),
        Archetype("Cave Troll", "T", 0xFF8AA87B, 4, 58, 9, 100, 9, 17, 56, MonsterAbility.REGENERATE, listOf("Giant"), listOf(BiomeType.MOUNTAINS, BiomeType.WASTELAND), listOf(DungeonTheme.WARREN, DungeonTheme.CAVERN)),
        Archetype("Barrow Wight", "W", 0xFF69C6D6, 5, 52, 10, 115, 8, 16, 65, MonsterAbility.SHADOW_BOLT, listOf("Undead"), listOf(BiomeType.RUINS), listOf(DungeonTheme.CRYPT, DungeonTheme.ABYSS)),
        Archetype("Magma Hound", "C", 0xFFFF7B3D, 5, 56, 9, 125, 9, 16, 68, MonsterAbility.FIRE_BREATH, listOf("Beast", "Demon"), listOf(BiomeType.WASTELAND), listOf(DungeonTheme.CAVERN, DungeonTheme.ABYSS)),
        Archetype("Chaos Spawn", "h", 0xFFD96BFF, 6, 52, 10, 120, 9, 16, 78, MonsterAbility.CHAOS_BLAST, listOf("Chaos", "Demon"), listOf(BiomeType.RUINS, BiomeType.WASTELAND), listOf(DungeonTheme.SPIRE, DungeonTheme.ABYSS)),
        Archetype("Ogre Magi", "O", 0xFFE8A849, 7, 74, 11, 110, 10, 19, 88, MonsterAbility.FROST_BOLT, listOf("Giant"), listOf(BiomeType.MOUNTAINS), listOf(DungeonTheme.SPIRE, DungeonTheme.ABYSS)),
        Archetype("Dread Vampire", "V", 0xFFE05252, 8, 82, 13, 125, 11, 21, 110, MonsterAbility.SHADOW_BOLT, listOf("Undead"), themes = listOf(DungeonTheme.CRYPT, DungeonTheme.ABYSS)),
        Archetype("Young Red Drake", "d", 0xFFFF595E, 8, 92, 13, 120, 12, 23, 125, MonsterAbility.FIRE_BREATH, listOf("Dragon"), listOf(BiomeType.MOUNTAINS, BiomeType.WASTELAND), listOf(DungeonTheme.CAVERN, DungeonTheme.ABYSS)),
        Archetype("Lesser Balrog", "U", 0xFFFF924C, 10, 115, 15, 120, 14, 26, 165, MonsterAbility.FIRE_BREATH, listOf("Demon"), themes = listOf(DungeonTheme.ABYSS, DungeonTheme.CAVERN)),
        Archetype("Ancient Wyrm", "D", 0xFFF4C95D, 11, 140, 16, 125, 16, 30, 210, MonsterAbility.FIRE_BREATH, listOf("Dragon"), themes = listOf(DungeonTheme.ABYSS))
    )

    private fun newId(): String = UUID.randomUUID().toString().take(8)

    fun spawnWildernessMonster(
        biome: BiomeType,
        distanceFromTown: Int,
        rng: SeededRng,
        x: Int,
        y: Int,
        sandbox: SandboxConfig = SandboxConfig()
    ): Monster {
        val effectiveDepth = (distanceFromTown / 14).coerceAtLeast(0)
        val poolDepth = effectiveDepth.coerceAtMost(14)
        val candidates = bestiary.filter {
            it.minDepth <= poolDepth && (it.biomes.isEmpty() || biome in it.biomes)
        }.ifEmpty { bestiary.filter { it.minDepth <= poolDepth }.ifEmpty { listOf(bestiary.first()) } }
        val arch = rng.pick(candidates)
        return instantiate(arch, effectiveDepth, rng, x, y, allowMutation = effectiveDepth >= 2, sandbox = sandbox)
    }

    fun spawnDungeonMonster(
        depth: Int,
        theme: DungeonTheme,
        rng: SeededRng,
        x: Int,
        y: Int,
        isEliteVault: Boolean = false,
        sandbox: SandboxConfig = SandboxConfig()
    ): Monster {
        val targetDepth = if (isEliteVault) depth + 2 else depth
        val cappedMin = (targetDepth.coerceAtMost(14) - 6).coerceAtLeast(0)
        val candidates = bestiary.filter {
            it.minDepth <= targetDepth && it.minDepth >= cappedMin &&
                (it.themes.isEmpty() || theme in it.themes)
        }.ifEmpty {
            bestiary.filter { it.minDepth <= targetDepth }.ifEmpty { listOf(bestiary.first()) }
        }
        val arch = rng.pick(candidates)
        return instantiate(arch, targetDepth, rng, x, y, allowMutation = isEliteVault || depth >= 2, sandbox = sandbox)
    }

    fun spawnBoss(
        name: String,
        depth: Int,
        theme: DungeonTheme,
        isOverlord: Boolean,
        rng: SeededRng,
        x: Int,
        y: Int,
        sandbox: SandboxConfig = SandboxConfig()
    ): Monster {
        val danger = sandbox.dangerScale.toDouble().coerceIn(0.4, 2.5)
        val hp = ((if (isOverlord) 340 else (95 + depth * 30)) * danger).roundToInt().coerceAtLeast(40)
        val minDmg = ((if (isOverlord) 20 else (10 + depth * 2)) * danger).roundToInt().coerceAtLeast(4)
        val maxDmg = ((if (isOverlord) 36 else (18 + depth * 3)) * danger).roundToInt().coerceAtLeast(minDmg + 4)
        val glyph = when {
            isOverlord -> "P"
            theme == DungeonTheme.CRYPT -> "L"
            theme == DungeonTheme.CAVERN -> "D"
            theme == DungeonTheme.WARREN -> "S"
            theme == DungeonTheme.SPIRE -> "A"
            else -> "U"
        }
        val ability = when {
            isOverlord -> MonsterAbility.CHAOS_BLAST
            theme == DungeonTheme.CRYPT -> MonsterAbility.SHADOW_BOLT
            theme == DungeonTheme.CAVERN -> MonsterAbility.FIRE_BREATH
            theme == DungeonTheme.WARREN -> MonsterAbility.POISON_SPIT
            theme == DungeonTheme.SPIRE -> MonsterAbility.CHAOS_BLAST
            else -> MonsterAbility.FIRE_BREATH
        }
        val tags = when (theme) {
            DungeonTheme.CRYPT -> listOf("Undead")
            DungeonTheme.CAVERN -> listOf("Dragon")
            DungeonTheme.WARREN -> listOf("Beast")
            DungeonTheme.SPIRE -> listOf("Humanoid", "Chaos")
            DungeonTheme.ABYSS -> listOf("Demon", "Chaos")
        }
        val soulPower = if (isOverlord) 400 else (140 + depth * 18).coerceIn(140, 420)
        return Monster(
            id = newId(),
            name = name,
            glyph = glyph,
            colorHex = if (isOverlord) 0xFFFF4D6D else 0xFFF4C95D,
            level = depth + 3,
            maxHp = hp,
            hp = hp,
            ac = 12 + depth,
            speed = if (isOverlord) 130 else 120,
            energy = 0,
            minDmg = minDmg,
            maxDmg = maxDmg,
            xpValue = ((if (isOverlord) 1500 else 250 + depth * 55) * sandbox.xpScale).roundToInt(),
            posX = x,
            posY = y,
            isUnique = true,
            isBoss = true,
            isOverlord = isOverlord,
            mutation = MonsterMutation.ELDER,
            ability = ability,
            tags = tags,
            soulPower = soulPower
        )
    }

    private fun instantiate(
        arch: Archetype,
        depth: Int,
        rng: SeededRng,
        x: Int,
        y: Int,
        allowMutation: Boolean,
        sandbox: SandboxConfig
    ): Monster {
        val mutChance = if (sandbox.chaosMutationsEnabled) (0.24 * sandbox.chaosRate).coerceIn(0.0, 0.75) else 0.0
        val mutation = if (allowMutation && mutChance > 0.0 && rng.nextBoolean(mutChance)) {
            rng.pick(MonsterMutation.entries.filter { it != MonsterMutation.NONE })
        } else {
            MonsterMutation.NONE
        }
        val danger = sandbox.dangerScale.toDouble().coerceIn(0.4, 2.5)
        val depthMult = (1.0 + (depth - arch.minDepth).coerceAtLeast(0) * 0.14) * danger
        val maxHp = (arch.baseHp * depthMult * mutation.hpMult).roundToInt().coerceAtLeast(5)
        val minDmg = (arch.minDmg * depthMult * mutation.dmgMult).roundToInt().coerceAtLeast(1)
        val maxDmg = (arch.maxDmg * depthMult * mutation.dmgMult).roundToInt().coerceAtLeast(minDmg + 2)
        val displayName = if (mutation != MonsterMutation.NONE) "${mutation.prefix} ${arch.name}" else arch.name
        val baseAbility = if (!sandbox.chaosMutationsEnabled && arch.ability == MonsterAbility.CHAOS_BLAST) {
            MonsterAbility.SHADOW_BOLT
        } else {
            arch.ability
        }
        val ability = when {
            baseAbility != MonsterAbility.NONE -> baseAbility
            mutation == MonsterMutation.VENOMOUS -> MonsterAbility.POISON_SPIT
            mutation == MonsterMutation.ARCANE -> MonsterAbility.FROST_BOLT
            mutation == MonsterMutation.SHADOW_CLOAKED -> MonsterAbility.SHADOW_BOLT
            mutation == MonsterMutation.CHAOS_TOUCHED -> MonsterAbility.CHAOS_BLAST
            else -> MonsterAbility.NONE
        }
        val level = (depth + 1).coerceAtLeast(1)
        val soulPower = (18 + level * 15 + if (mutation != MonsterMutation.NONE) 18 else 0).coerceIn(20, 380)

        return Monster(
            id = newId(),
            name = displayName,
            glyph = arch.glyph,
            colorHex = arch.colorHex,
            level = level,
            maxHp = maxHp,
            hp = maxHp,
            ac = arch.ac + if (mutation == MonsterMutation.ARMORED) 4 else 0,
            speed = (arch.speed + mutation.speedDelta).coerceIn(80, 150),
            energy = rng.nextInt(0, 60),
            minDmg = minDmg,
            maxDmg = maxDmg,
            xpValue = (arch.xp * mutation.hpMult * sandbox.xpScale).roundToInt().coerceAtLeast(4),
            posX = x,
            posY = y,
            mutation = mutation,
            ability = ability,
            tags = arch.tags,
            soulPower = soulPower
        )
    }
}
