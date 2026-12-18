package com.example.game.engine

import com.example.game.model.EnchantEffectType
import com.example.game.model.EnchantTrigger
import com.example.game.model.GameState
import com.example.game.model.HeroClass
import com.example.game.model.ItemCategory
import com.example.game.model.ItemEffect
import com.example.game.model.LogCategory
import com.example.game.model.Monster
import com.example.game.model.SandboxConfig
import com.example.game.model.SeededRng
import com.example.game.procgen.LootGenerator
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

data class SkillSpec(
    val index: Int,
    val name: String,
    val mpCost: Int,
    val needsTarget: Boolean,
    val description: String
)

enum class TownService {
    INN, HEALER, SAGE, RESTOCK
}

object TownAndSkillsEngine {

    fun skillsFor(heroClass: HeroClass, sandbox: SandboxConfig = SandboxConfig()): List<SkillSpec> = when (heroClass) {
        HeroClass.WARRIOR -> listOf(
            SkillSpec(0, "Whirlwind Cleave", 0, false, "Strikes all adjacent foes for 125% melee damage (costs 25 food)."),
            SkillSpec(1, "Iron Stand", 0, false, "Braces shield and stance (+8 AC for 6 turns, costs 25 food)."),
            if (sandbox.soulEnchantingEnabled) {
                SkillSpec(2, "Binding Shout", 0, false, "Readies Soul-Trap aura for 8 turns on all slain foes (costs 25 food).")
            } else {
                SkillSpec(2, "Battle Surge", 0, false, "Gains +6 turns Haste & +6 Shield (costs 25 food).")
            }
        )
        HeroClass.MAGE -> listOf(
            SkillSpec(0, "Arcane Bolt", 6, true, "Hurls a pure arcane bolt at a visible foe (12 + 3xLVL dmg)."),
            SkillSpec(1, "Phase Blink", 5, false, "Teleports randomly 4-7 tiles away from danger."),
            if (sandbox.soulEnchantingEnabled) {
                SkillSpec(2, "Soul Trap Spell", 4, false, "Attunes your aura to bind dying foes into Soul Gems for 12 turns.")
            } else {
                SkillSpec(2, "Runic Ward", 4, false, "Wraps you in Elemental Resistance & +8 AC for 10 turns.")
            }
        )
        HeroClass.RANGER -> listOf(
            SkillSpec(0, "Piercing Arrow", 5, true, "Fires a lethal precision shot ignoring armor (145% bow dmg)."),
            SkillSpec(1, "Wilderness Balm", 6, false, "Heals 35% HP, restores 150 Thirst, and neutralizes poison."),
            if (sandbox.soulEnchantingEnabled) {
                SkillSpec(2, "Hunter's Snare", 4, false, "Attunes Soul Trap for 10 turns & boosts speed (+6 turns Haste).")
            } else {
                SkillSpec(2, "Forest Stride", 4, false, "Surges speed with +10 turns of Haste.")
            }
        )
        HeroClass.ROGUE -> listOf(
            SkillSpec(0, "Venom Strike", 4, true, "Strikes adjacent or nearby foe with poison (6 turns)."),
            SkillSpec(1, "Shadow Vanish", 5, false, "Blinks 4-6 tiles and grants Haste for 4 turns."),
            if (sandbox.soulEnchantingEnabled) {
                SkillSpec(2, "Soul Siphon", 4, false, "Soul-traps foes slain within the next 10 turns.")
            } else {
                SkillSpec(2, "Evasive Feint", 4, false, "Grants +6 turns Haste and +6 turns Shield.")
            }
        )
        HeroClass.PALADIN -> listOf(
            SkillSpec(0, "Holy Smite", 6, true, "Smites a visible foe with radiant damage (bonus vs Undead/Demon)."),
            SkillSpec(1, "Lay on Hands", 7, false, "Restores 45% HP and grants Resistance for 8 turns."),
            if (sandbox.soulEnchantingEnabled) {
                SkillSpec(2, "Consecrate Vessel", 5, false, "Binds fallen foes' essence into Soul Gems for 10 turns.")
            } else {
                SkillSpec(2, "Aegis Prayer", 5, false, "Bestows Shield & Elemental Resistance for 10 turns.")
            }
        )
    }

    fun castSkill(state: GameState, skillIndex: Int, targetX: Int?, targetY: Int?, rng: SeededRng): GameState {
        if (state.gameOver) return state
        val specs = skillsFor(state.player.heroClass, state.sandbox)
        val spec = specs.getOrNull(skillIndex) ?: return state
        if (spec.mpCost > 0 && state.player.mp < spec.mpCost) {
            return CombatResolver.addLog(state, "Not enough MP for ${spec.name}!", LogCategory.SYSTEM)
        }
        if (spec.mpCost == 0 && state.sandbox.survivalNeedsEnabled && state.player.food < 50) {
            return CombatResolver.addLog(state, "Too exhausted (low food) for ${spec.name}!", LogCategory.SYSTEM)
        }

        var s = state.copy(
            player = state.player.copy(
                mp = (state.player.mp - spec.mpCost).coerceAtLeast(0),
                food = if (spec.mpCost == 0 && state.sandbox.survivalNeedsEnabled) (state.player.food - 25).coerceAtLeast(0) else state.player.food
            )
        )

        if (skillIndex == 2) {
            if (s.sandbox.soulEnchantingEnabled) {
                val bonusHaste = if (s.player.heroClass == HeroClass.RANGER) 6 else 0
                val turns = if (s.player.heroClass == HeroClass.MAGE) 12 else 10
                s = s.copy(
                    player = s.player.copy(
                        soulTrapCastTurns = s.player.soulTrapCastTurns + turns,
                        hasteTurns = s.player.hasteTurns + bonusHaste
                    )
                )
                s = CombatResolver.addLog(s, "${spec.name}! Dying enemies will fill matching Soul Gems ($turns turns).", LogCategory.LORE)
            } else {
                s = s.copy(
                    player = s.player.copy(
                        hasteTurns = s.player.hasteTurns + if (s.player.heroClass == HeroClass.RANGER) 10 else 6,
                        shieldTurns = s.player.shieldTurns + 6,
                        resistTurns = s.player.resistTurns + if (s.player.heroClass == HeroClass.MAGE || s.player.heroClass == HeroClass.PALADIN) 10 else 0
                    )
                )
                s = CombatResolver.addLog(s, "${spec.name}! Stance bolstered for battle.", LogCategory.LEVEL_UP)
            }
            return GameEngine.advanceTurn(s, rng)
        }

        val level = s.currentLevel
        val px = s.player.posX
        val py = s.player.posY

        when (s.player.heroClass) {
            HeroClass.WARRIOR -> {
                if (skillIndex == 0) {
                    val adj = level.monsters.filter { max(abs(it.posX - px), abs(it.posY - py)) <= 1 }
                    if (adj.isEmpty()) {
                        return CombatResolver.addLog(state, "No adjacent foes to cleave.", LogCategory.SYSTEM)
                    }
                    s = CombatResolver.addLog(s, "You unleash a Whirlwind Cleave!", LogCategory.COMBAT)
                    adj.forEach { m ->
                        val currentM = s.currentLevel.monsters.find { it.id == m.id }
                        if (currentM != null) {
                            s = CombatResolver.playerMeleeAttack(s, currentM, rng, 1.25, "Cleave!")
                        }
                    }
                } else {
                    s = s.copy(player = s.player.copy(shieldTurns = s.player.shieldTurns + 6))
                    s = CombatResolver.addLog(s, "Iron Stand! Your guard hardens (+8 AC).", LogCategory.LEVEL_UP)
                }
            }
            HeroClass.MAGE -> {
                if (skillIndex == 0) {
                    val target = findTargetMonster(s, targetX, targetY) ?: return CombatResolver.addLog(state, "No visible target in range.", LogCategory.SYSTEM)
                    val dmg = 12 + s.player.level * 3 + (s.player.stats.intel - 10) + rng.nextInt(1, 8)
                    s = CombatResolver.applyDamageToMonster(s, target, dmg, "Arcane Bolt blasts ${target.name} for $dmg dmg!", rng)
                } else {
                    s = teleportPlayerRandomly(s, 4, 7, rng, "You blink across space!")
                }
            }
            HeroClass.RANGER -> {
                if (skillIndex == 0) {
                    val target = findTargetMonster(s, targetX, targetY) ?: return CombatResolver.addLog(state, "No visible target in range.", LogCategory.SYSTEM)
                    val derived = CombatResolver.computeDerived(s.player, level.isWilderness)
                    val base = if (derived.bowMax > 0) rng.nextInt(derived.bowMin, derived.bowMax) else (6 + s.player.level * 2)
                    val dmg = (base * 1.45).roundToInt()
                    s = CombatResolver.applyDamageToMonster(s, target, dmg, "Piercing Arrow skewers ${target.name} for $dmg dmg!", rng)
                } else {
                    val heal = (s.player.maxHp * 0.35).roundToInt().coerceAtLeast(15)
                    s = s.copy(
                        player = s.player.copy(
                            hp = (s.player.hp + heal).coerceAtMost(s.player.maxHp),
                            thirst = (s.player.thirst + 150).coerceAtMost(s.player.maxThirst),
                            poisonTurns = 0
                        )
                    )
                    s = CombatResolver.addLog(s, "Wilderness Balm restores $heal HP, hydration, and purges poison.", LogCategory.LEVEL_UP)
                }
            }
            HeroClass.ROGUE -> {
                if (skillIndex == 0) {
                    val target = findTargetMonster(s, targetX, targetY) ?: return CombatResolver.addLog(state, "No visible target in range.", LogCategory.SYSTEM)
                    if (max(abs(target.posX - px), abs(target.posY - py)) > 2) {
                        return CombatResolver.addLog(state, "Move within 2 tiles for Venom Strike!", LogCategory.SYSTEM)
                    }
                    val dmg = 8 + s.player.level * 2 + (s.player.stats.dex - 10)
                    s = CombatResolver.applyDamageToMonster(s, target, dmg, "Venom Strike pierces ${target.name} for $dmg dmg!", rng)
                    val updatedM = s.currentLevel.monsters.map {
                        if (it.id == target.id) it.copy(poisonTurns = it.poisonTurns + 6) else it
                    }
                    s = s.copy(levels = s.levels + (s.currentLevelId to s.currentLevel.copy(monsters = updatedM)))
                } else {
                    s = teleportPlayerRandomly(s, 4, 6, rng, "You melt into the shadows!")
                    s = s.copy(player = s.player.copy(hasteTurns = s.player.hasteTurns + 4))
                }
            }
            HeroClass.PALADIN -> {
                if (skillIndex == 0) {
                    val target = findTargetMonster(s, targetX, targetY) ?: return CombatResolver.addLog(state, "No visible target in range.", LogCategory.SYSTEM)
                    val evilBonus = if ("Undead" in target.tags || "Demon" in target.tags) 1.5 else 1.0
                    val dmg = ((10 + s.player.level * 3 + (s.player.stats.wis - 10)) * evilBonus).roundToInt()
                    s = CombatResolver.applyDamageToMonster(s, target, dmg, "Holy Smite sears ${target.name} for $dmg radiant dmg!", rng)
                } else {
                    val heal = (s.player.maxHp * 0.45).roundToInt().coerceAtLeast(20)
                    s = s.copy(
                        player = s.player.copy(
                            hp = (s.player.hp + heal).coerceAtMost(s.player.maxHp),
                            poisonTurns = 0,
                            resistTurns = s.player.resistTurns + 8
                        )
                    )
                    s = CombatResolver.addLog(s, "Lay on Hands heals $heal HP and wraps you in holy wards.", LogCategory.LEVEL_UP)
                }
            }
        }
        return GameEngine.advanceTurn(s, rng)
    }

    private fun findTargetMonster(state: GameState, targetX: Int?, targetY: Int?): Monster? {
        val level = state.currentLevel
        if (targetX != null && targetY != null) {
            val m = level.monsters.find { it.posX == targetX && it.posY == targetY }
            if (m != null && level.isVisible(m.posX, m.posY)) return m
        }
        return level.monsters
            .filter { level.isVisible(it.posX, it.posY) }
            .minByOrNull { max(abs(it.posX - state.player.posX), abs(it.posY - state.player.posY)) }
    }

    fun teleportPlayerRandomly(state: GameState, minDist: Int, maxDist: Int, rng: SeededRng, msg: String): GameState {
        val level = state.currentLevel
        val candidates = mutableListOf<Pair<Int, Int>>()
        val minX = level.originX + 2
        val maxX = level.originX + level.width - 3
        val minY = level.originY + 2
        val maxY = level.originY + level.height - 3
        for (y in minY..maxY) {
            for (x in minX..maxX) {
                val dist = max(abs(x - state.player.posX), abs(y - state.player.posY))
                if (dist in minDist..maxDist &&
                    level.tileAt(x, y).walkable &&
                    level.monsters.none { it.posX == x && it.posY == y }
                ) {
                    candidates += x to y
                }
            }
        }
        val dest = rng.pickOrNull(candidates) ?: return CombatResolver.addLog(state, "The teleport fizzles.", LogCategory.SYSTEM)
        var s = state.copy(player = state.player.copy(posX = dest.first, posY = dest.second))
        s = CombatResolver.addLog(s, msg, LogCategory.LORE)
        return GameEngine.refreshFov(s)
    }

    fun useItem(state: GameState, itemId: String, targetX: Int?, targetY: Int?, rng: SeededRng): GameState {
        if (state.gameOver) return state
        val item = state.player.inventory.find { it.id == itemId } ?: return state

        // Custom On-Use Enchantment activation if triggered explicitly or equipped
        if (item.equipSlot != null && item.enchantTrigger != EnchantTrigger.ON_USE) {
            val slotKey = item.equipSlot.name
            val prev = state.player.equipment[slotKey]
            val newBag = state.player.inventory.filterNot { it.id == itemId }.toMutableList()
            if (prev != null) newBag += prev
            val newEquip = state.player.equipment + (slotKey to item.copy(identified = true))
            var s = state.copy(player = state.player.copy(inventory = newBag, equipment = newEquip))
            s = CombatResolver.addLog(s, "Equipped ${item.name}.", LogCategory.LOOT)
            s = GameEngine.refreshFov(s)
            return GameEngine.advanceTurn(s, rng)
        }

        // Handle ON_USE custom enchanted equipment or repair kit or filled soul gem recharge
        if (item.category == ItemCategory.SOUL_GEM && item.trappedSoulPower > 0) {
            val targetEquip = state.player.equipment.values.firstOrNull { it.enchantMaxCharge > 0 && it.enchantCharge < it.enchantMaxCharge }
            if (targetEquip != null) {
                val restored = (targetEquip.enchantCharge + item.trappedSoulPower * 2).coerceAtMost(targetEquip.enchantMaxCharge)
                val newEquip = state.player.equipment + (targetEquip.equipSlot!!.name to targetEquip.copy(enchantCharge = restored))
                var s = consumeOne(state, itemId).copy(player = state.player.copy(equipment = newEquip))
                s = consumeOne(s, itemId)
                s = CombatResolver.addLog(s, "Recharged ${targetEquip.name} using ${item.trappedSoulName} soul!", LogCategory.LORE)
                return GameEngine.advanceTurn(s, rng)
            }
            return CombatResolver.addLog(state, "Use this filled Soul Gem at the Enchanter Altar (=).", LogCategory.LORE)
        }

        var s = identifyKey(state, item.templateKey)
        val identifiedItem = s.player.inventory.find { it.id == itemId } ?: item

        when (identifiedItem.effect) {
            ItemEffect.HEAL_MINOR -> {
                val heal = rng.nextInt(22, 34)
                s = s.copy(player = s.player.copy(hp = (s.player.hp + heal).coerceAtMost(s.player.maxHp)))
                s = CombatResolver.addLog(s, "You quaff ${identifiedItem.name} (+$heal HP).", LogCategory.LOOT)
                s = consumeOne(s, itemId)
            }
            ItemEffect.HEAL_MAJOR -> {
                val heal = rng.nextInt(55, 82)
                s = s.copy(player = s.player.copy(hp = (s.player.hp + heal).coerceAtMost(s.player.maxHp), poisonTurns = 0))
                s = CombatResolver.addLog(s, "You quaff ${identifiedItem.name} (+$heal HP, cured!).", LogCategory.LOOT)
                s = consumeOne(s, itemId)
            }
            ItemEffect.RESTORE_MANA -> {
                val gain = rng.nextInt(25, 42)
                s = s.copy(player = s.player.copy(mp = (s.player.mp + gain).coerceAtMost(s.player.maxMp)))
                s = CombatResolver.addLog(s, "Arcane warmth restores +$gain MP.", LogCategory.LOOT)
                s = consumeOne(s, itemId)
            }
            ItemEffect.HASTE -> {
                s = s.copy(player = s.player.copy(hasteTurns = s.player.hasteTurns + 12))
                s = CombatResolver.addLog(s, "The world slows down! (+20 Speed for 12 turns)", LogCategory.LEVEL_UP)
                s = consumeOne(s, itemId)
            }
            ItemEffect.BERSERK -> {
                s = s.copy(player = s.player.copy(hp = (s.player.hp + 20).coerceAtMost(s.player.maxHp), shieldTurns = s.player.shieldTurns + 8))
                s = CombatResolver.addLog(s, "Berserk fury surges through your veins!", LogCategory.COMBAT)
                s = consumeOne(s, itemId)
            }
            ItemEffect.RESIST_ALL -> {
                s = s.copy(player = s.player.copy(resistTurns = s.player.resistTurns + 16))
                s = CombatResolver.addLog(s, "Elemental wards shield you for 16 turns.", LogCategory.LEVEL_UP)
                s = consumeOne(s, itemId)
            }
            ItemEffect.CURE_POISON -> {
                s = s.copy(player = s.player.copy(poisonTurns = 0))
                s = CombatResolver.addLog(s, "The poison leaves your bloodstream.", LogCategory.LOOT)
                s = consumeOne(s, itemId)
            }
            ItemEffect.RATION -> {
                s = s.copy(
                    player = s.player.copy(
                        food = (s.player.food + 350).coerceAtMost(s.player.maxFood),
                        thirst = (s.player.thirst + 120).coerceAtMost(s.player.maxThirst)
                    )
                )
                s = CombatResolver.addLog(s, "You eat ${identifiedItem.name}. Hunger subsides.", LogCategory.SYSTEM)
                s = consumeOne(s, itemId)
            }
            ItemEffect.COOKED_MEAL -> {
                s = s.copy(
                    player = s.player.copy(
                        food = (s.player.food + 550).coerceAtMost(s.player.maxFood),
                        thirst = (s.player.thirst + 350).coerceAtMost(s.player.maxThirst),
                        fatigue = (s.player.fatigue + 300).coerceAtMost(s.player.maxFatigue),
                        hp = (s.player.hp + 15).coerceAtMost(s.player.maxHp)
                    )
                )
                s = CombatResolver.addLog(s, "Warm ${identifiedItem.name} restores strength, food, and thirst!", LogCategory.LOOT)
                s = consumeOne(s, itemId)
            }
            ItemEffect.TRAP_SOUL -> {
                s = s.copy(player = s.player.copy(soulTrapCastTurns = s.player.soulTrapCastTurns + 10))
                s = CombatResolver.addLog(s, "Soul Trap aura surrounds you for 10 turns! Slay foes to fill empty Soul Gems.", LogCategory.LORE)
                s = consumeOne(s, itemId)
            }
            ItemEffect.REPAIR_KIT -> {
                val recharged = s.player.equipment.mapValues { (_, eq) ->
                    if (eq.enchantMaxCharge > 0) eq.copy(enchantCharge = eq.enchantMaxCharge) else eq
                }
                s = s.copy(player = s.player.copy(equipment = recharged, shieldTurns = s.player.shieldTurns + 6))
                s = CombatResolver.addLog(s, "Armor honed and enchanted gear recharged to full!", LogCategory.LEVEL_UP)
                s = consumeOne(s, itemId)
            }
            ItemEffect.CUSTOM_ENCHANT_USE -> {
                if (identifiedItem.enchantCharge < 15) {
                    return CombatResolver.addLog(s, "${identifiedItem.name} lacks charge (${identifiedItem.enchantCharge}/${identifiedItem.enchantMaxCharge}).", LogCategory.SYSTEM)
                }
                val newBag = s.player.inventory.map {
                    if (it.id == itemId) it.copy(enchantCharge = (it.enchantCharge - 15).coerceAtLeast(0)) else it
                }
                s = s.copy(player = s.player.copy(inventory = newBag))
                val target = findTargetMonster(s, targetX, targetY)
                identifiedItem.enchantEffects.forEach { eff ->
                    when (eff) {
                        EnchantEffectType.FIRE_BRAND, EnchantEffectType.FROST_BRAND -> if (target != null) {
                            val dmg = 16 + identifiedItem.enchantMagnitude * 4
                            s = CombatResolver.applyDamageToMonster(s, target, dmg, "${identifiedItem.name} blasts ${target.name} for $dmg dmg!", rng)
                        }
                        EnchantEffectType.SOUL_TRAP -> {
                            s = s.copy(player = s.player.copy(soulTrapCastTurns = s.player.soulTrapCastTurns + 10))
                            s = CombatResolver.addLog(s, "Soul Trap triggered from ${identifiedItem.name}!", LogCategory.LORE)
                        }
                        EnchantEffectType.SWIFTNESS -> {
                            s = s.copy(player = s.player.copy(hasteTurns = s.player.hasteTurns + 8))
                            s = CombatResolver.addLog(s, "Enchanted swiftness surges (+8 turns Haste)!", LogCategory.LEVEL_UP)
                        }
                        EnchantEffectType.FORTIFY_AC, EnchantEffectType.WARD_ELEMENTS -> {
                            s = s.copy(player = s.player.copy(shieldTurns = s.player.shieldTurns + 8, resistTurns = s.player.resistTurns + 8))
                            s = CombatResolver.addLog(s, "Arcane shield wraps around you!", LogCategory.LEVEL_UP)
                        }
                        else -> {
                            s = s.copy(player = s.player.copy(hp = (s.player.hp + 28).coerceAtMost(s.player.maxHp)))
                            s = CombatResolver.addLog(s, "${identifiedItem.name} mends +28 HP!", LogCategory.LOOT)
                        }
                    }
                }
            }
            ItemEffect.SCROLL_IDENTIFY -> {
                val idBag = s.player.inventory.map { it.copy(identified = true) }
                val newKeys = s.identifiedKeys + idBag.map { it.templateKey }
                s = s.copy(player = s.player.copy(inventory = idBag), identifiedKeys = newKeys)
                s = CombatResolver.addLog(s, "Every item in your pack is revealed!", LogCategory.LORE)
                s = consumeOne(s, itemId)
            }
            ItemEffect.SCROLL_TELEPORT -> {
                s = teleportPlayerRandomly(s, 6, 14, rng, "You read Phase Door and vanish in a shimmer!")
                s = consumeOne(s, itemId)
            }
            ItemEffect.SCROLL_MAPPING -> {
                val lvl = s.currentLevel
                val exp = CharArray(lvl.width * lvl.height) { '1' }
                val mapped = lvl.copy(exploredData = String(exp))
                s = s.copy(levels = s.levels + (lvl.levelId to mapped))
                s = CombatResolver.addLog(s, "The surrounding region of ${lvl.title} flashes into your mind!", LogCategory.LORE)
                s = consumeOne(s, itemId)
            }
            ItemEffect.SCROLL_RECALL -> {
                s = consumeOne(s, itemId)
                s = GameEngine.wordOfRecall(s, rng)
                return s
            }
            ItemEffect.SCROLL_FIREBALL -> {
                val lvl = s.currentLevel
                val targets = lvl.monsters.filter { max(abs(it.posX - s.player.posX), abs(it.posY - s.player.posY)) <= 4 }
                s = CombatResolver.addLog(s, "A roaring Firestorm engulfs the area!", LogCategory.COMBAT)
                targets.forEach { m ->
                    val cur = s.currentLevel.monsters.find { it.id == m.id }
                    if (cur != null) {
                        s = CombatResolver.applyDamageToMonster(s, cur, rng.nextInt(22, 36), "Flames scorch ${cur.name}!", rng)
                    }
                }
                s = consumeOne(s, itemId)
            }
            ItemEffect.WAND_BOLT, ItemEffect.WAND_FROST, ItemEffect.WAND_TELEPORT_MONSTER -> {
                if (identifiedItem.charges <= 0) {
                    return CombatResolver.addLog(s, "That wand has no charges remaining.", LogCategory.SYSTEM)
                }
                val target = findTargetMonster(s, targetX, targetY)
                    ?: return CombatResolver.addLog(s, "No visible foe to zap with the wand.", LogCategory.SYSTEM)
                s = decrementWandCharge(s, itemId)
                when (identifiedItem.effect) {
                    ItemEffect.WAND_BOLT -> {
                        val dmg = rng.nextInt(14, 22)
                        s = CombatResolver.applyDamageToMonster(s, target, dmg, "Magic Missile strikes ${target.name} for $dmg dmg!", rng)
                    }
                    ItemEffect.WAND_FROST -> {
                        val dmg = rng.nextInt(16, 26)
                        s = CombatResolver.applyDamageToMonster(s, target, dmg, "Frost Bolt chills ${target.name} for $dmg dmg!", rng)
                        val updatedM = s.currentLevel.monsters.map {
                            if (it.id == target.id) it.copy(stunTurns = it.stunTurns + 2) else it
                        }
                        s = s.copy(levels = s.levels + (s.currentLevelId to s.currentLevel.copy(monsters = updatedM)))
                    }
                    ItemEffect.WAND_TELEPORT_MONSTER -> {
                        val lvl = s.currentLevel
                        val nx = rng.nextInt(lvl.originX + 2, lvl.originX + lvl.width - 3)
                        val ny = rng.nextInt(lvl.originY + 2, lvl.originY + lvl.height - 3)
                        if (lvl.tileAt(nx, ny).walkable) {
                            val updatedM = lvl.monsters.map {
                                if (it.id == target.id) it.copy(posX = nx, posY = ny, alert = false) else it
                            }
                            s = s.copy(levels = s.levels + (lvl.levelId to lvl.copy(monsters = updatedM)))
                            s = CombatResolver.addLog(s, "${target.name} is banished across the map!", LogCategory.LORE)
                        }
                    }
                    else -> {}
                }
            }
            else -> return s
        }
        return GameEngine.advanceTurn(s, rng)
    }

    private fun identifyKey(state: GameState, templateKey: String): GameState {
        val newKeys = state.identifiedKeys + templateKey
        val newBag = state.player.inventory.map {
            if (it.templateKey == templateKey) it.copy(identified = true) else it
        }
        return state.copy(identifiedKeys = newKeys, player = state.player.copy(inventory = newBag))
    }

    private fun consumeOne(state: GameState, itemId: String): GameState {
        val updated = state.player.inventory.mapNotNull {
            if (it.id != itemId) it
            else if (it.quantity > 1) it.copy(quantity = it.quantity - 1)
            else null
        }
        return state.copy(player = state.player.copy(inventory = updated))
    }

    private fun decrementWandCharge(state: GameState, itemId: String): GameState {
        val updated = state.player.inventory.map {
            if (it.id == itemId) it.copy(charges = (it.charges - 1).coerceAtLeast(0)) else it
        }
        return state.copy(player = state.player.copy(inventory = updated))
    }

    fun buyTownItem(state: GameState, index: Int): GameState {
        val listing = state.townStock.getOrNull(index) ?: return state
        if (state.player.gold < listing.price) {
            return CombatResolver.addLog(state, "Not enough gold (${listing.price} gp needed).", LogCategory.SYSTEM)
        }
        val bought = listing.item.copy(id = LootGenerator.newItemId(), identified = true)
        val newBag = GameEngine.addItemToBag(state.player.inventory, bought)
        val newStock = state.townStock.toMutableList().apply {
            if (listing.item.category in listOf(ItemCategory.WEAPON, ItemCategory.ARMOR, ItemCategory.BOW, ItemCategory.RING, ItemCategory.AMULET, ItemCategory.SHIELD, ItemCategory.HELM, ItemCategory.BOOTS)) {
                removeAt(index)
            }
        }
        val s = state.copy(
            player = state.player.copy(gold = state.player.gold - listing.price, inventory = newBag),
            townStock = newStock
        )
        return CombatResolver.addLog(s, "Purchased ${bought.name} for ${listing.price} gp.", LogCategory.LOOT)
    }

    fun sellItem(state: GameState, itemId: String): GameState {
        val item = state.player.inventory.find { it.id == itemId } ?: return state
        val sellPrice = (item.valueGold / 2).coerceAtLeast(4)
        val newBag = if (item.quantity > 1) {
            state.player.inventory.map { if (it.id == itemId) it.copy(quantity = it.quantity - 1) else it }
        } else {
            state.player.inventory.filterNot { it.id == itemId }
        }
        val s = state.copy(
            player = state.player.copy(gold = state.player.gold + sellPrice, inventory = newBag)
        )
        return CombatResolver.addLog(s, "Sold ${if (item.identified) item.name else item.flavorName} for $sellPrice gp.", LogCategory.LOOT)
    }

    fun useTownService(state: GameState, service: TownService, rng: SeededRng): GameState {
        return when (service) {
            TownService.INN -> {
                val cost = 15
                if (state.player.gold < cost) return CombatResolver.addLog(state, "Innkeeper asks for $cost gp.", LogCategory.SYSTEM)
                val p = state.player.copy(
                    gold = state.player.gold - cost,
                    hp = state.player.maxHp,
                    mp = state.player.maxMp,
                    food = state.player.maxFood,
                    thirst = state.player.maxThirst,
                    fatigue = state.player.maxFatigue,
                    poisonTurns = 0
                )
                CombatResolver.addLog(state.copy(player = p), "You rest soundly at the ${state.townName} Inn. Fully restored!", LogCategory.LEVEL_UP)
            }
            TownService.HEALER -> {
                val cost = 20
                if (state.player.gold < cost) return CombatResolver.addLog(state, "Healer asks for $cost gp.", LogCategory.SYSTEM)
                val p = state.player.copy(gold = state.player.gold - cost, hp = state.player.maxHp, poisonTurns = 0)
                CombatResolver.addLog(state.copy(player = p), "Temple bells chime. Wounds and toxins vanish.", LogCategory.LEVEL_UP)
            }
            TownService.SAGE -> {
                val unknownCount = state.player.inventory.count { !it.identified }
                if (unknownCount == 0) return CombatResolver.addLog(state, "The Sage smiles: all your items are already known.", LogCategory.LORE)
                val cost = unknownCount * 10
                if (state.player.gold < cost) return CombatResolver.addLog(state, "The Sage charges $cost gp to identify $unknownCount items.", LogCategory.SYSTEM)
                val idBag = state.player.inventory.map { it.copy(identified = true) }
                val keys = state.identifiedKeys + idBag.map { it.templateKey }
                CombatResolver.addLog(
                    state.copy(
                        player = state.player.copy(gold = state.player.gold - cost, inventory = idBag),
                        identifiedKeys = keys
                    ),
                    "The Sage identifies $unknownCount unknown items for $cost gp.",
                    LogCategory.LORE
                )
            }
            TownService.RESTOCK -> {
                val newStock = LootGenerator.generateTownStock(state.flavorMap, state.player.level, rng, state.sandbox)
                CombatResolver.addLog(state.copy(townStock = newStock, townRestockedTurn = state.turnCount), "Merchant Guild caravan arrived with fresh wares!", LogCategory.LOOT)
            }
        }
    }
}
