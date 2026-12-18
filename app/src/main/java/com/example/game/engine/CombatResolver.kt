package com.example.game.engine

import com.example.game.model.ChaosMutation
import com.example.game.model.ChunkDelta
import com.example.game.model.DamageType
import com.example.game.model.EnchantEffectType
import com.example.game.model.EnchantTrigger
import com.example.game.model.EquipSlot
import com.example.game.model.GameState
import com.example.game.model.HeroClass
import com.example.game.model.Item
import com.example.game.model.ItemRarity
import com.example.game.model.LogCategory
import com.example.game.model.LogEntry
import com.example.game.model.Monster
import com.example.game.model.MonsterAbility
import com.example.game.model.Player
import com.example.game.model.Race
import com.example.game.model.SeededRng
import com.example.game.model.SoulGemTier
import com.example.game.procgen.LootGenerator
import com.example.game.procgen.WorldChunkStreamer
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

data class DerivedPlayerStats(
    val ac: Int,
    val speed: Int,
    val lightRadius: Int,
    val meleeMin: Int,
    val meleeMax: Int,
    val meleeHit: Int,
    val bowMin: Int,
    val bowMax: Int,
    val bowHit: Int,
    val resistFire: Boolean,
    val resistFrost: Boolean,
    val resistPoison: Boolean,
    val resistShadow: Boolean
)

object CombatResolver {

    fun computeDerived(player: Player, isWilderness: Boolean): DerivedPlayerStats {
        var ac = 4 + (player.stats.dex - 10).coerceAtLeast(0) / 2 + player.trait.acBonus
        var speed = 110 + player.race.speedBonus + player.trait.speedBonus
        var light = 4 + player.race.baseLightBonus + player.trait.lightBonus
        var meleeMin = 2 + (player.stats.str - 10) / 2
        var meleeMax = 5 + (player.stats.str - 10) / 2
        var meleeHit = player.level + (player.stats.dex - 10) / 2
        var bowMin = 0
        var bowMax = 0
        var bowHit = player.level + (player.stats.dex - 10) / 2
        var resFire = false
        var resFrost = false
        var resPoison = player.race == Race.DWARF || player.race == Race.KLACKON
        var resShadow = player.race == Race.VAMPIRE || player.race == Race.SPECTRE

        if (player.race == Race.KLACKON) ac += 3

        player.mutations.forEach { mut ->
            when (mut) {
                ChaosMutation.THIRD_EYE -> light += 2
                ChaosMutation.CHITIN_SCALES -> ac += 5
                ChaosMutation.WARP_STEP -> speed += 8
                ChaosMutation.FIRE_BLOOD -> {
                    resFire = true; meleeMin += 2; meleeMax += 3
                }
                ChaosMutation.IRON_STOMACH -> resPoison = true
                ChaosMutation.CHAOS_HORNS -> meleeMax += 4
                else -> {}
            }
        }

        player.equipment.values.forEach { item ->
            ac += item.acBonus
            speed += item.speedBonus
            light = max(light, item.lightRadius + player.race.baseLightBonus + player.trait.lightBonus)
            if (item.equipSlot == EquipSlot.WEAPON) {
                meleeMin += item.minDmg
                meleeMax += item.maxDmg
                meleeHit += item.hitBonus
            } else if (item.equipSlot == EquipSlot.BOW) {
                bowMin += item.minDmg
                bowMax += item.maxDmg
                bowHit += item.hitBonus
            } else {
                meleeMin += item.minDmg
                meleeMax += item.maxDmg
                meleeHit += item.hitBonus
            }
            if (item.resistFire) resFire = true
            if (item.resistFrost) resFrost = true
            if (item.resistPoison) resPoison = true
            if (item.resistShadow) resShadow = true
        }

        if (player.hasteTurns > 0) speed += 20
        if (player.shieldTurns > 0) ac += 8
        if (player.resistTurns > 0) {
            resFire = true; resFrost = true; resPoison = true; resShadow = true
        }
        if (isWilderness) {
            light = max(light, 9)
        }

        return DerivedPlayerStats(
            ac = ac.coerceAtLeast(1),
            speed = speed.coerceIn(75, 175),
            lightRadius = light.coerceIn(3, 12),
            meleeMin = meleeMin.coerceAtLeast(2),
            meleeMax = meleeMax.coerceAtLeast(meleeMin + 2),
            meleeHit = meleeHit,
            bowMin = bowMin,
            bowMax = bowMax,
            bowHit = bowHit,
            resistFire = resFire,
            resistFrost = resFrost,
            resistPoison = resPoison,
            resistShadow = resShadow
        )
    }

    fun playerMeleeAttack(
        state: GameState,
        monster: Monster,
        rng: SeededRng,
        damageMultiplier: Double = 1.0,
        bonusLabel: String = ""
    ): GameState {
        val derived = computeDerived(state.player, state.currentLevel.isWilderness)
        val hitRoll = rng.nextInt(1, 20) + derived.meleeHit
        val targetAc = monster.ac + 6
        if (hitRoll < targetAc && rng.nextInt(1, 20) != 20) {
            return addLog(state, "You swing at ${monster.name} and miss.", LogCategory.COMBAT)
        }

        val weapon = state.player.equipment[EquipSlot.WEAPON.name]
        val slayMult = if (weapon != null && weapon.slayTag.isNotEmpty() && weapon.slayTag in monster.tags) 1.5 else 1.0
        val crit = rng.nextInt(1, 20) == 20 || (state.player.heroClass == HeroClass.ROGUE && !monster.alert)
        val critMult = if (crit) 1.6 else 1.0

        val base = rng.nextInt(derived.meleeMin, derived.meleeMax)
        var extraMagicDmg = 0
        var extraTag = ""
        var nextState = state
        var nextMonster = monster

        // Morrowind On-Strike Weapon Enchantments
        if (weapon != null && weapon.enchantTrigger == EnchantTrigger.ON_STRIKE && weapon.enchantCharge >= 12) {
            val mag = weapon.enchantMagnitude.coerceAtLeast(1)
            weapon.enchantEffects.forEach { eff ->
                when (eff) {
                    EnchantEffectType.FIRE_BRAND -> {
                        val b = rng.nextInt(5, 10 + mag * 2)
                        extraMagicDmg += b
                        extraTag += " +$b Fire"
                    }
                    EnchantEffectType.FROST_BRAND -> {
                        val b = rng.nextInt(4, 9 + mag * 2)
                        extraMagicDmg += b
                        extraTag += " +$b Frost"
                    }
                    EnchantEffectType.VAMPIRIC_DRAIN -> {
                        val d = rng.nextInt(4, 8 + mag)
                        extraMagicDmg += d
                        nextState = nextState.copy(
                            player = nextState.player.copy(hp = (nextState.player.hp + d).coerceAtMost(nextState.player.maxHp))
                        )
                        extraTag += " (+$d Leech)"
                    }
                    EnchantEffectType.SOUL_TRAP -> {
                        nextMonster = nextMonster.copy(soulTrapTurns = 8)
                        extraTag += " [Soul Trapped]"
                    }
                    else -> {}
                }
            }
            val updatedWpn = weapon.copy(enchantCharge = (weapon.enchantCharge - 12).coerceAtLeast(0))
            nextState = nextState.copy(
                player = nextState.player.copy(equipment = nextState.player.equipment + (EquipSlot.WEAPON.name to updatedWpn))
            )
            val updatedMList = nextState.currentLevel.monsters.map { if (it.id == nextMonster.id) nextMonster else it }
            nextState = nextState.copy(
                levels = nextState.levels + (nextState.currentLevelId to nextState.currentLevel.copy(monsters = updatedMList))
            )
        }

        // Racial / Chaos Mutation Vampiric Drain
        if (nextState.player.race == Race.VAMPIRE || ChaosMutation.VAMPIRIC_FANGS in nextState.player.mutations) {
            val drain = if (nextState.player.race == Race.VAMPIRE) 3 else 3
            nextState = nextState.copy(
                player = nextState.player.copy(hp = (nextState.player.hp + drain).coerceAtMost(nextState.player.maxHp))
            )
        }

        val dmg = (base * damageMultiplier * slayMult * critMult).roundToInt().coerceAtLeast(1) + extraMagicDmg

        val prefix = when {
            crit -> "CRITICAL! "
            bonusLabel.isNotEmpty() -> "$bonusLabel "
            else -> ""
        }
        val slayText = if (slayMult > 1.0) " (Slay ${weapon?.slayTag}!)" else ""
        return applyDamageToMonster(
            state = nextState,
            monster = nextMonster,
            dmg = dmg,
            msg = "${prefix}You strike ${monster.name} for $dmg dmg$slayText$extraTag.",
            rng = rng
        )
    }

    fun applyDamageToMonster(
        state: GameState,
        monster: Monster,
        dmg: Int,
        msg: String,
        rng: SeededRng
    ): GameState {
        val level = state.currentLevel
        val newHp = monster.hp - dmg
        var nextState = addLog(state, msg, LogCategory.COMBAT)

        if (newHp <= 0) {
            val remainingMonsters = level.monsters.filterNot { it.id == monster.id }
            var updatedItems = level.groundItems
            var dungeons = nextState.dungeons
            val goldDrop = rng.nextInt(4, 14 + monster.level * 5)
            var player = nextState.player.copy(
                gold = nextState.player.gold + goldDrop,
                kills = nextState.player.kills + 1
            )

            // Soul Capture check (Morrowind Soul Trapping!)
            val soulActive = nextState.sandbox.soulEnchantingEnabled &&
                (monster.soulTrapTurns > 0 || player.soulTrapCastTurns > 0)
            if (soulActive) {
                val capture = tryCaptureSoul(player.inventory, monster)
                if (capture != null) {
                    player = player.copy(inventory = capture.first)
                    nextState = addLog(nextState, "SOUL TRAPPED! Captured ${monster.name} (${monster.soulPower}) in ${capture.second}!", LogCategory.LEVEL_UP)
                    nextState = SurvivalCraftingEngine.gainSkillXp(nextState.copy(player = player), com.example.game.model.SurvivalSkill.ENCHANTING, 15)
                    player = nextState.player
                } else {
                    nextState = addLog(nextState, "Soul Trap fizzled: no empty Soul Gem large enough for ${monster.soulPower} power.", LogCategory.SYSTEM)
                }
            }

            if (monster.isBoss || rng.nextBoolean(0.32)) {
                val forceRarity = if (monster.isOverlord) ItemRarity.MYTHIC else if (monster.isBoss) ItemRarity.EPIC else null
                val drop = LootGenerator.generateLoot(
                    depth = level.depth.coerceAtLeast(1),
                    flavorMap = nextState.flavorMap,
                    rng = rng,
                    forceRarity = forceRarity,
                    posX = monster.posX,
                    posY = monster.posY,
                    sandbox = nextState.sandbox
                )
                updatedItems = updatedItems + drop
            }

            // Record killed wilderness spawn in sparse delta so defeated chunk monsters stay gone
            var deltas = nextState.chunkDeltas
            if (level.isWilderness) {
                val cx = WorldChunkStreamer.chunkCoord(monster.posX)
                val cy = WorldChunkStreamer.chunkCoord(monster.posY)
                val cKey = WorldChunkStreamer.chunkKey(cx, cy)
                val cur = deltas[cKey] ?: ChunkDelta(chunkKey = cKey)
                deltas = deltas + (cKey to cur.copy(clearedMonsters = cur.clearedMonsters + monster.id))
            }

            if (monster.isBoss && level.dungeonId != null) {
                dungeons = dungeons.map {
                    if (it.id == level.dungeonId) it.copy(bossDefeated = true) else it
                }
                nextState = addLog(nextState, "VICTORY! You have vanquished ${monster.name}!", LogCategory.LEVEL_UP)
            } else {
                nextState = addLog(nextState, "${monster.name} falls! (+${monster.xpValue} XP, +$goldDrop gp)", LogCategory.COMBAT)
            }

            val updatedLevel = level.copy(monsters = remainingMonsters, groundItems = updatedItems)
            nextState = nextState.copy(
                player = player,
                dungeons = dungeons,
                chunkDeltas = deltas,
                levels = nextState.levels + (level.levelId to updatedLevel)
            )
            nextState = grantXp(nextState, monster.xpValue, rng)

            if (monster.isOverlord && !nextState.victory) {
                val finalScore = computeScore(nextState, true)
                nextState = nextState.copy(
                    victory = true,
                    gameOver = true,
                    score = finalScore
                )
            }
            return nextState
        } else {
            val updatedMonsters = level.monsters.map {
                if (it.id == monster.id) it.copy(hp = newHp, alert = true) else it
            }
            return nextState.copy(
                levels = nextState.levels + (level.levelId to level.copy(monsters = updatedMonsters))
            )
        }
    }

    private fun tryCaptureSoul(bag: List<Item>, monster: Monster): Pair<List<Item>, String>? {
        val candidates = bag.filter {
            it.category == com.example.game.model.ItemCategory.SOUL_GEM &&
                it.trappedSoulPower == 0 &&
                (it.soulGemTier?.maxPower ?: 0) >= monster.soulPower
        }.sortedBy { it.soulGemTier?.maxPower ?: Int.MAX_VALUE }

        val chosen = candidates.firstOrNull() ?: return null
        val tier = chosen.soulGemTier ?: SoulGemTier.PETTY
        val filled = chosen.copy(
            id = LootGenerator.newItemId(),
            name = "${tier.displayName} (${monster.name})",
            trappedSoulName = monster.name,
            trappedSoulPower = monster.soulPower,
            quantity = 1,
            valueGold = tier.baseGold + monster.soulPower * 2,
            lore = "Contains the soul of ${monster.name} (${monster.soulPower} power) for enchanting or recharging."
        )
        val updatedBag = bag.mapNotNull { item ->
            if (item.id != chosen.id) item
            else if (item.quantity > 1) item.copy(quantity = item.quantity - 1)
            else null
        } + filled
        return updatedBag to tier.displayName
    }

    fun grantXp(state: GameState, amount: Int, rng: SeededRng): GameState {
        var p = state.player.copy(xp = state.player.xp + amount)
        var s = state
        while (p.xp >= p.nextLevelXp) {
            val newLevel = p.level + 1
            val hpGain = rng.nextInt(4, p.heroClass.hitDie) + (p.stats.con - 10).coerceAtLeast(0) / 2
            val mpGain = if (p.heroClass.manaDie > 0) rng.nextInt(2, p.heroClass.manaDie) else 0
            val newStats = if (newLevel % 3 == 0) {
                p.stats.copy(
                    str = p.stats.str + 1,
                    dex = p.stats.dex + 1,
                    con = p.stats.con + 1
                )
            } else p.stats
            p = p.copy(
                level = newLevel,
                nextLevelXp = (p.nextLevelXp * 1.65).roundToInt(),
                maxHp = p.maxHp + hpGain,
                hp = p.hp + hpGain,
                maxMp = p.maxMp + mpGain,
                mp = p.mp + mpGain,
                stats = newStats
            )
            s = addLog(s, "Welcome to Level $newLevel! (+$hpGain HP${if (mpGain > 0) ", +$mpGain MP" else ""})", LogCategory.LEVEL_UP)
        }
        return s.copy(player = p, score = computeScore(s.copy(player = p), s.victory))
    }

    fun monsterTurn(state: GameState, rng: SeededRng): GameState {
        var s = state
        val level = s.currentLevel
        val derived = computeDerived(s.player, level.isWilderness)
        val px = s.player.posX
        val py = s.player.posY

        val updatedMonsters = level.monsters.toMutableList()
        for (i in updatedMonsters.indices) {
            if (s.gameOver) break
            var m = updatedMonsters[i]

            if (m.soulTrapTurns > 0) {
                m = m.copy(soulTrapTurns = m.soulTrapTurns - 1)
            }
            if (m.poisonTurns > 0) {
                val pDmg = 3
                m = m.copy(hp = m.hp - pDmg, poisonTurns = m.poisonTurns - 1)
                if (m.hp <= 0) {
                    s = addLog(s, "${m.name} succumbs to venom!", LogCategory.COMBAT)
                    updatedMonsters[i] = m
                    continue
                }
            }
            if (m.stunTurns > 0) {
                updatedMonsters[i] = m.copy(stunTurns = m.stunTurns - 1)
                continue
            }
            if (m.ability == MonsterAbility.REGENERATE && m.hp < m.maxHp) {
                m = m.copy(hp = (m.hp + 2).coerceAtMost(m.maxHp))
            }

            val dist = max(abs(m.posX - px), abs(m.posY - py))
            val canSeePlayer = dist <= 10 && FovEngine.hasLineOfSight(level, m.posX, m.posY, px, py)
            if (canSeePlayer) {
                m = m.copy(alert = true)
            }
            if (!m.alert) {
                updatedMonsters[i] = m
                continue
            }

            var newEnergy = m.energy + m.speed
            while (newEnergy >= 100 && !s.gameOver) {
                newEnergy -= 100
                val curDist = max(abs(m.posX - px), abs(m.posY - py))
                if (curDist <= 1) {
                    s = resolveMonsterMelee(s, m, derived, rng)
                    if (m.ability == MonsterAbility.STEAL_GOLD && s.player.gold > 0 && rng.nextBoolean(0.25)) {
                        val stolen = rng.nextInt(3, 14).coerceAtMost(s.player.gold)
                        s = s.copy(player = s.player.copy(gold = s.player.gold - stolen))
                        s = addLog(s, "${m.name} pilfers $stolen gold!", LogCategory.DANGER)
                    }
                } else if (curDist in 2..6 && canSeePlayer && m.ability != MonsterAbility.NONE && m.ability != MonsterAbility.REGENERATE && m.ability != MonsterAbility.STEAL_GOLD && rng.nextBoolean(0.32)) {
                    if (m.ability == MonsterAbility.BLINK) {
                        val nx = (m.posX + rng.nextInt(-3, 3)).coerceIn(level.originX + 1, level.originX + level.width - 2)
                        val ny = (m.posY + rng.nextInt(-3, 3)).coerceIn(level.originY + 1, level.originY + level.height - 2)
                        if (level.tileAt(nx, ny).walkable && updatedMonsters.none { it.posX == nx && it.posY == ny } && !(nx == px && ny == py)) {
                            m = m.copy(posX = nx, posY = ny)
                            s = addLog(s, "${m.name} blinks through the shadows!", LogCategory.DANGER)
                        }
                    } else {
                        s = resolveMonsterSpell(s, m, derived, rng)
                    }
                } else {
                    val stepX = (px - m.posX).coerceIn(-1, 1)
                    val stepY = (py - m.posY).coerceIn(-1, 1)
                    val candidates = listOf(
                        (m.posX + stepX) to (m.posY + stepY),
                        (m.posX + stepX) to m.posY,
                        m.posX to (m.posY + stepY)
                    ).distinct()
                    val moveTarget = candidates.firstOrNull { (tx, ty) ->
                        level.inBounds(tx, ty) &&
                            level.tileAt(tx, ty).walkable &&
                            !(tx == px && ty == py) &&
                            updatedMonsters.none { it.id != m.id && it.posX == tx && it.posY == ty }
                    }
                    if (moveTarget != null) {
                        m = m.copy(posX = moveTarget.first, posY = moveTarget.second)
                    }
                }
            }
            updatedMonsters[i] = m.copy(energy = newEnergy)
        }

        val aliveMonsters = updatedMonsters.filter { it.hp > 0 }
        val finalLevel = s.currentLevel.copy(monsters = aliveMonsters)
        return s.copy(levels = s.levels + (finalLevel.levelId to finalLevel))
    }

    private fun resolveMonsterMelee(
        state: GameState,
        m: Monster,
        derived: DerivedPlayerStats,
        rng: SeededRng
    ): GameState {
        val hitRoll = rng.nextInt(1, 20) + m.level
        if (hitRoll < derived.ac + 5 && rng.nextInt(1, 20) != 20) {
            return addLog(state, "${m.name} lunges at you, but your armor turns the blow.", LogCategory.COMBAT)
        }
        val raw = rng.nextInt(m.minDmg, m.maxDmg)
        val dmg = (raw - derived.ac / 6).coerceAtLeast(1)
        var s = damagePlayer(state, dmg, "${m.name} hits you for $dmg dmg!", "Slain by ${m.name}")
        if (!s.gameOver && m.ability == MonsterAbility.POISON_SPIT && !derived.resistPoison && rng.nextBoolean(0.35)) {
            s = s.copy(player = s.player.copy(poisonTurns = s.player.poisonTurns + 5))
            s = addLog(s, "You are poisoned!", LogCategory.DANGER)
        }
        return s
    }

    private fun resolveMonsterSpell(
        state: GameState,
        m: Monster,
        derived: DerivedPlayerStats,
        rng: SeededRng
    ): GameState {
        val (verb, dmgType, resisted) = when (m.ability) {
            MonsterAbility.FIRE_BREATH -> Triple("breathes fire", DamageType.FIRE, derived.resistFire)
            MonsterAbility.FROST_BOLT -> Triple("hurls a frost bolt", DamageType.FROST, derived.resistFrost)
            MonsterAbility.POISON_SPIT -> Triple("spits venom", DamageType.POISON, derived.resistPoison)
            MonsterAbility.SHADOW_BOLT -> Triple("casts a shadow bolt", DamageType.SHADOW, derived.resistShadow)
            MonsterAbility.CHAOS_BLAST -> Triple("unleashes a chaos bolt", DamageType.ARCANE, derived.resistShadow)
            else -> return state
        }
        val base = rng.nextInt(m.minDmg, m.maxDmg + 3)
        val finalDmg = if (resisted) (base / 2).coerceAtLeast(1) else base
        val resNote = if (resisted) " (Resisted)" else ""
        var s = damagePlayer(
            state,
            finalDmg,
            "${m.name} $verb for $finalDmg dmg!$resNote",
            "Killed by ${m.name}'s $dmgType attack"
        )
        if (!s.gameOver && m.ability == MonsterAbility.CHAOS_BLAST && s.sandbox.chaosMutationsEnabled && s.sandbox.chaosRate > 0f && rng.nextBoolean((0.28 * s.sandbox.chaosRate).coerceAtMost(0.65))) {
            s = SurvivalCraftingEngine.grantRandomMutation(s, rng, "${m.name}'s chaos energy")
        }
        return s
    }

    fun damagePlayer(state: GameState, dmg: Int, logMsg: String, deathTitle: String): GameState {
        val newHp = state.player.hp - dmg
        val updatedPlayer = state.player.copy(hp = newHp.coerceAtLeast(0))
        var s = addLog(state.copy(player = updatedPlayer), logMsg, LogCategory.DANGER)
        if (newHp <= 0) {
            s = s.copy(
                gameOver = true,
                victory = false,
                deathCause = "$deathTitle at ${state.currentLevel.title} [${state.sandbox.modeLabel()}]",
                score = computeScore(s, false)
            )
            s = addLog(s, "You have fallen... ($deathTitle)", LogCategory.DANGER)
        }
        return s
    }

    fun computeScore(state: GameState, victory: Boolean): Long {
        val base = state.player.xp.toLong() * 2L +
            state.player.kills * 25L +
            state.maxDepthReached * 200L +
            state.artifactsFound.size * 350L +
            state.player.gold / 2L
        return if (victory) base + 5000L else base
    }

    fun addLog(state: GameState, text: String, category: LogCategory): GameState {
        val updated = (listOf(LogEntry(state.turnCount, text, category)) + state.logs).take(60)
        return state.copy(logs = updated)
    }
}
