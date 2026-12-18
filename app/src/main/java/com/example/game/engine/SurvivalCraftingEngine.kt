package com.example.game.engine

import com.example.game.model.ChaosMutation
import com.example.game.model.ChunkDelta
import com.example.game.model.EnchantEffectType
import com.example.game.model.EnchantTrigger
import com.example.game.model.EquipSlot
import com.example.game.model.GameState
import com.example.game.model.Item
import com.example.game.model.ItemCategory
import com.example.game.model.ItemEffect
import com.example.game.model.ItemRarity
import com.example.game.model.LogCategory
import com.example.game.model.MaterialTier
import com.example.game.model.Race
import com.example.game.model.SeededRng
import com.example.game.model.SkillProgress
import com.example.game.model.SoulGemTier
import com.example.game.model.StatBlock
import com.example.game.model.SurvivalSkill
import com.example.game.model.TileType
import com.example.game.procgen.LootGenerator
import com.example.game.procgen.WorldChunkStreamer
import kotlin.math.roundToInt

data class CraftRecipe(
    val id: String,
    val title: String,
    val category: String,
    val requirementsText: String,
    val requiredSkill: SurvivalSkill,
    val minSkillLevel: Int,
    val costItems: Map<String, Int>,
    val outputNote: String
)

object SurvivalCraftingEngine {

    val allRecipes = listOf(
        // Smelting
        CraftRecipe("smelt_copper", "Smelt Copper Ingot", "Smelt", "2x Copper Ore", SurvivalSkill.SMITHING, 1, mapOf("ore_copper" to 2), "Produces 1 Copper Ingot."),
        CraftRecipe("smelt_iron", "Smelt Iron Ingot", "Smelt", "2x Iron Ore", SurvivalSkill.SMITHING, 1, mapOf("ore_iron" to 2), "Produces 1 Iron Ingot."),
        CraftRecipe("smelt_steel", "Refine Steel Ingot", "Smelt", "2x Iron Ingot + 1x Timber", SurvivalSkill.SMITHING, 2, mapOf("ingot_iron" to 2, "mat_timber" to 1), "Produces 1 Tempered Steel Ingot."),
        CraftRecipe("smelt_mithril", "Smelt Mithril Ingot", "Smelt", "2x Mithril Ore", SurvivalSkill.SMITHING, 3, mapOf("ore_mithril" to 2), "Produces 1 Mithril Ingot."),
        CraftRecipe("smelt_ebony", "Smelt Ebony Ingot", "Smelt", "2x Ebony Ore", SurvivalSkill.SMITHING, 5, mapOf("ore_ebony" to 2), "Produces 1 Ebony Ingot."),
        CraftRecipe("smelt_adamantite", "Smelt Adamantite Ingot", "Smelt", "2x Adamantite Ore", SurvivalSkill.SMITHING, 6, mapOf("ore_adamantite" to 2), "Produces 1 Adamantite Ingot."),
        // Forging Weapons & Armor
        CraftRecipe("forge_iron_blade", "Forge Iron Broadblade", "Forge", "2x Iron Ingot + 1x Timber", SurvivalSkill.SMITHING, 1, mapOf("ingot_iron" to 2, "mat_timber" to 1), "6-12 dmg Iron Weapon (35 Enchant Cap)."),
        CraftRecipe("forge_steel_plate", "Forge Steel Cuirass", "Forge", "3x Steel Ingot", SurvivalSkill.SMITHING, 2, mapOf("ingot_steel" to 3), "+8 AC Steel Armor (45 Enchant Cap)."),
        CraftRecipe("forge_mithril_blade", "Forge Mithril Runeblade", "Forge", "3x Mithril Ingot + 1x Timber", SurvivalSkill.SMITHING, 3, mapOf("ingot_mithril" to 3, "mat_timber" to 1), "High-capacity Mithril Weapon (75 Cap)."),
        CraftRecipe("forge_ebony_armor", "Forge Ebony Mail", "Forge", "3x Ebony Ingot", SurvivalSkill.SMITHING, 5, mapOf("ingot_ebony" to 3), "Masterwork Ebony Armor (110 Enchant Cap)."),
        CraftRecipe("forge_adamantite_blade", "Forge Adamantite Greatsword", "Forge", "3x Adamantite Ingot", SurvivalSkill.SMITHING, 6, mapOf("ingot_adamantite" to 3), "Supreme 150-Cap Runeblade."),
        CraftRecipe("forge_ring_blank", "Forge Mithril Band", "Forge", "1x Mithril Ingot", SurvivalSkill.SMITHING, 2, mapOf("ingot_mithril" to 1), "Enchantable Ring (75 Cap)."),
        CraftRecipe("forge_soulgem_petty", "Cut Soul Gem Vessel", "Forge", "2x Soul Crystal", SurvivalSkill.ENCHANTING, 1, mapOf("ore_soul_shard" to 2), "Fashions an empty Lesser Soul Gem."),
        // Campfire Cooking & Alchemy
        CraftRecipe("cook_stew", "Simmer Wild Trail Stew", "Campfire", "1x Medicinal Herb + 1x Fungi", SurvivalSkill.SURVIVAL, 1, mapOf("mat_herb" to 1, "mat_fungi" to 1), "Restores 550 Food, 350 Thirst, +15 HP."),
        CraftRecipe("brew_heal", "Brew Vital Elixir", "Alchemy", "2x Medicinal Herb", SurvivalSkill.ALCHEMY, 1, mapOf("mat_herb" to 2), "Brews Potion of Cure Critical Wounds."),
        CraftRecipe("brew_mana", "Distill Luminous Draught", "Alchemy", "2x Luminous Fungi", SurvivalSkill.ALCHEMY, 1, mapOf("mat_fungi" to 2), "Brews Potion of Restore Mana."),
        CraftRecipe("brew_haste", "Alchemical Quicksilver", "Alchemy", "1x Medicinal Herb + 1x Soul Crystal", SurvivalSkill.ALCHEMY, 2, mapOf("mat_herb" to 1, "ore_soul_shard" to 1), "Brews Potion of Speed.")
    )

    fun recipesFor(sandbox: com.example.game.model.SandboxConfig): List<CraftRecipe> = allRecipes.filter { recipe ->
        when {
            recipe.id == "forge_soulgem_petty" -> sandbox.soulEnchantingEnabled
            recipe.category == "Smelt" || recipe.category == "Forge" -> sandbox.miningSmithingEnabled
            recipe.category == "Campfire" || recipe.category == "Alchemy" -> sandbox.foragingCampcraftEnabled
            else -> true
        }
    }

    fun gainSkillXp(state: GameState, skill: SurvivalSkill, rawXp: Int): GameState {
        val racialBonus = when {
            skill == SurvivalSkill.MINING && state.player.race == Race.DWARF -> 1.3
            skill == SurvivalSkill.FORAGING && state.player.race == Race.HOBBIT -> 1.3
            skill == SurvivalSkill.ENCHANTING && state.player.race == Race.SPECTRE -> 1.35
            skill == SurvivalSkill.SURVIVAL && state.player.race == Race.DUNADAN -> 1.25
            else -> 1.0
        }
        val scaled = (rawXp * racialBonus * state.sandbox.xpScale).roundToInt().coerceAtLeast(1)
        val cur = state.player.skills[skill.name] ?: SkillProgress(1, 0)
        var lvl = cur.level
        var xp = cur.xp + scaled
        var leveledUp = false
        while (xp >= lvl * 30) {
            xp -= lvl * 30
            lvl++
            leveledUp = true
        }
        val updatedSkills = state.player.skills + (skill.name to SkillProgress(lvl, xp))
        var s = state.copy(player = state.player.copy(skills = updatedSkills))
        if (leveledUp) {
            s = CombatResolver.addLog(s, "${skill.displayName} skill rose to Level $lvl!", LogCategory.LEVEL_UP)
        }
        return s
    }

    fun isOreTile(tile: TileType): Boolean = tile in setOf(
        TileType.ORE_COPPER,
        TileType.ORE_IRON,
        TileType.ORE_MITHRIL,
        TileType.ORE_EBONY,
        TileType.ORE_ADAMANTITE,
        TileType.ORE_SOUL_SHARD
    )

    fun isForageTile(tile: TileType): Boolean = tile in setOf(
        TileType.HERB_BUSH,
        TileType.TIMBER_GROVE,
        TileType.MUSHROOM_PATCH
    )

    fun mineCurrentOrAdjacent(state: GameState, rng: SeededRng): GameState {
        if (!state.sandbox.miningSmithingEnabled && !state.sandbox.soulEnchantingEnabled) {
            return CombatResolver.addLog(state, "Mining & Smithing is disabled in this run's rules.", LogCategory.SYSTEM)
        }
        val hasPick = state.player.inventory.any { it.category == ItemCategory.PICKAXE }
        if (!hasPick) {
            return CombatResolver.addLog(state, "You need a Pickaxe in your pack to mine veins.", LogCategory.SYSTEM)
        }
        val lvl = state.currentLevel
        val px = state.player.posX
        val py = state.player.posY
        val targetPos = listOf(px to py, px + 1 to py, px - 1 to py, px to py + 1, px to py - 1)
            .firstOrNull { (x, y) -> lvl.inBounds(x, y) && isOreTile(lvl.tileAt(x, y)) }
            ?: return CombatResolver.addLog(state, "No mineral vein (*) within reach.", LogCategory.SYSTEM)

        val (tx, ty) = targetPos
        val oreTile = lvl.tileAt(tx, ty)
        val skillLvl = state.player.skillLevel(SurvivalSkill.MINING)
        val bonusQty = if (rng.nextBoolean((skillLvl * 0.08).coerceAtMost(0.55))) 1 else 0
        val qty = 1 + bonusQty

        val loot = when (oreTile) {
            TileType.ORE_COPPER -> LootGenerator.materialItem("ore_copper", "Copper Ore", ItemCategory.ORE, MaterialTier.COPPER, qty, 10, "Smelts into Copper Ingots.")
            TileType.ORE_IRON -> LootGenerator.materialItem("ore_iron", "Iron Ore", ItemCategory.ORE, MaterialTier.IRON, qty, 18, "Smelts into Iron Ingots.")
            TileType.ORE_MITHRIL -> LootGenerator.materialItem("ore_mithril", "Mithril Ore", ItemCategory.ORE, MaterialTier.MITHRIL, qty, 45, "Gleaming silver ore from deep veins.")
            TileType.ORE_EBONY -> LootGenerator.materialItem("ore_ebony", "Raw Ebony", ItemCategory.ORE, MaterialTier.EBONY, qty, 70, "Volcanic glass-metal prized by enchanters.")
            TileType.ORE_ADAMANTITE -> LootGenerator.materialItem("ore_adamantite", "Adamantite Ore", ItemCategory.ORE, MaterialTier.ADAMANTITE, qty, 110, "Rarest star-metal ore.")
            TileType.ORE_SOUL_SHARD -> LootGenerator.materialItem("ore_soul_shard", "Soul Crystal", ItemCategory.ORE, MaterialTier.MITHRIL, qty, 35, "Resonates with Morrowind soul magic.")
            else -> return state
        }

        val replacedLvl = lvl.withTile(tx, ty, TileType.FLOOR)
        var s = recordWildernessTileDelta(state, tx, ty, TileType.FLOOR)
            .copy(
                levels = state.levels + (replacedLvl.levelId to replacedLvl),
                player = state.player.copy(
                    inventory = GameEngine.addItemToBag(state.player.inventory, loot),
                    fatigue = (state.player.fatigue - 22).coerceAtLeast(0)
                )
            )
        s = CombatResolver.addLog(s, "Mined ${qty}x ${loot.name}!", LogCategory.LOOT)
        s = gainSkillXp(s, SurvivalSkill.MINING, 12 + oreTile.ordinal)
        return GameEngine.advanceTurn(s, rng)
    }

    fun forageCurrentOrAdjacent(state: GameState, rng: SeededRng): GameState {
        if (!state.sandbox.foragingCampcraftEnabled) {
            return CombatResolver.addLog(state, "Foraging & Campcraft is disabled in this run's rules.", LogCategory.SYSTEM)
        }
        val lvl = state.currentLevel
        val px = state.player.posX
        val py = state.player.posY
        val targetPos = listOf(px to py, px + 1 to py, px - 1 to py, px to py + 1, px to py - 1)
            .firstOrNull { (x, y) -> lvl.inBounds(x, y) && isForageTile(lvl.tileAt(x, y)) }

        if (targetPos == null) {
            // Allow emergency bush/grass foraging when standing on wild grass
            val here = lvl.tileAt(px, py)
            if (lvl.isWilderness && (here == TileType.GRASS || here == TileType.TREE)) {
                val qty = if (rng.nextBoolean(0.35 + state.player.skillLevel(SurvivalSkill.FORAGING) * 0.05)) 1 else 0
                if (qty > 0) {
                    val yieldItem = if (here == TileType.TREE) {
                        LootGenerator.materialItem("mat_timber", "Dry Campfire Timber", ItemCategory.TIMBER, quantity = 1, valueGold = 6, lore = "Kindling for wilderness campfires.")
                    } else {
                        LootGenerator.materialItem("mat_herb", "Medicinal Herb", ItemCategory.HERB, quantity = 1, valueGold = 8, lore = "Alchemical leaf used in potions & stews.")
                    }
                    var s = state.copy(player = state.player.copy(inventory = GameEngine.addItemToBag(state.player.inventory, yieldItem), fatigue = (state.player.fatigue - 12).coerceAtLeast(0)))
                    s = CombatResolver.addLog(s, "Foraged 1x ${yieldItem.name}.", LogCategory.LOOT)
                    s = gainSkillXp(s, SurvivalSkill.FORAGING, 8)
                    return GameEngine.advanceTurn(s, rng)
                }
                return CombatResolver.addLog(state, "You search the brush and gather nothing usable.", LogCategory.SYSTEM)
            }
            return CombatResolver.addLog(state, "No herbs (\"), timber (t), or fungi nearby.", LogCategory.SYSTEM)
        }

        val (tx, ty) = targetPos
        val tile = lvl.tileAt(tx, ty)
        val bonus = if (rng.nextBoolean((state.player.skillLevel(SurvivalSkill.FORAGING) * 0.09).coerceAtMost(0.6))) 1 else 0
        val qty = 1 + bonus

        val reward = when (tile) {
            TileType.HERB_BUSH -> LootGenerator.materialItem("mat_herb", "Medicinal Herb", ItemCategory.HERB, quantity = qty, valueGold = 8, lore = "Alchemical leaf used in potions & stews.")
            TileType.TIMBER_GROVE -> LootGenerator.materialItem("mat_timber", "Dry Campfire Timber", ItemCategory.TIMBER, quantity = qty, valueGold = 6, lore = "Kindling for pitching campfires and hafts.")
            TileType.MUSHROOM_PATCH -> LootGenerator.materialItem("mat_fungi", "Luminous Fungi", ItemCategory.HERB, quantity = qty, valueGold = 10, lore = "Glowing cavern cap for mana & stews.")
            else -> return state
        }
        val replacement = if (lvl.isWilderness) TileType.GRASS else TileType.FLOOR
        val replacedLvl = lvl.withTile(tx, ty, replacement)
        var s = recordWildernessTileDelta(state, tx, ty, replacement)
            .copy(
                levels = state.levels + (replacedLvl.levelId to replacedLvl),
                player = state.player.copy(
                    inventory = GameEngine.addItemToBag(state.player.inventory, reward),
                    fatigue = (state.player.fatigue - 14).coerceAtLeast(0)
                )
            )
        s = CombatResolver.addLog(s, "Gathered ${qty}x ${reward.name}!", LogCategory.LOOT)
        s = gainSkillXp(s, SurvivalSkill.FORAGING, 12)
        return GameEngine.advanceTurn(s, rng)
    }

    fun pitchCampfire(state: GameState, rng: SeededRng): GameState {
        if (!state.sandbox.foragingCampcraftEnabled) {
            return CombatResolver.addLog(state, "Foraging & Campcraft is disabled in this run's rules.", LogCategory.SYSTEM)
        }
        val lvl = state.currentLevel
        val px = state.player.posX
        val py = state.player.posY
        if (lvl.monsters.any { lvl.isVisible(it.posX, it.posY) }) {
            return CombatResolver.addLog(state, "Cannot pitch a campfire with enemies watching!", LogCategory.DANGER)
        }
        val timber = state.player.inventory.firstOrNull { it.templateKey == "mat_timber" }
            ?: return CombatResolver.addLog(state, "Need 1x Dry Campfire Timber to pitch camp.", LogCategory.SYSTEM)

        val updatedBag = consumeTemplate(state.player.inventory, timber.templateKey, 1)
        val updatedLvl = lvl.withTile(px, py, TileType.CAMPFIRE)
        var s = recordWildernessTileDelta(state, px, py, TileType.CAMPFIRE)
            .copy(
                player = state.player.copy(inventory = updatedBag),
                levels = state.levels + (updatedLvl.levelId to updatedLvl)
            )
        s = CombatResolver.addLog(s, "You kindle a crackling Campfire (^). Rest, cook, or brew safely.", LogCategory.LORE)
        s = gainSkillXp(s, SurvivalSkill.SURVIVAL, 10)
        return GameEngine.advanceTurn(s, rng)
    }

    fun restAtCampfire(state: GameState, rng: SeededRng): GameState {
        val lvl = state.currentLevel
        if (lvl.tileAt(state.player.posX, state.player.posY) != TileType.CAMPFIRE) {
            return CombatResolver.addLog(state, "Stand on a Campfire to rest deeply.", LogCategory.SYSTEM)
        }
        val healMult = 0.55 + (state.player.skillLevel(SurvivalSkill.SURVIVAL) * 0.05).coerceAtMost(0.45)
        val newHp = (state.player.hp + (state.player.maxHp * healMult).roundToInt()).coerceAtMost(state.player.maxHp)
        val newMp = (state.player.mp + (state.player.maxMp * healMult).roundToInt()).coerceAtMost(state.player.maxMp)
        var s = state.copy(
            player = state.player.copy(
                hp = newHp,
                mp = newMp,
                fatigue = state.player.maxFatigue,
                poisonTurns = 0
            )
        )
        s = CombatResolver.addLog(s, "Warmed by the campfire: Fatigue restored, wounds mended!", LogCategory.LEVEL_UP)
        s = gainSkillXp(s, SurvivalSkill.SURVIVAL, 14)
        return GameEngine.advanceTurn(s, rng)
    }

    fun craftRecipe(state: GameState, recipeId: String, rng: SeededRng): GameState {
        val recipe = allRecipes.find { it.id == recipeId } ?: return state
        val skillLvl = state.player.skillLevel(recipe.requiredSkill)
        if (skillLvl < recipe.minSkillLevel) {
            return CombatResolver.addLog(state, "Requires ${recipe.requiredSkill.displayName} Lv ${recipe.minSkillLevel}.", LogCategory.SYSTEM)
        }
        for ((key, req) in recipe.costItems) {
            val have = state.player.inventory.filter { it.templateKey == key }.sumOf { it.quantity }
            if (have < req) {
                return CombatResolver.addLog(state, "Missing ingredients for ${recipe.title}.", LogCategory.SYSTEM)
            }
        }
        var bag = state.player.inventory
        for ((key, req) in recipe.costItems) {
            bag = consumeTemplate(bag, key, req)
        }

        val bonusStat = (skillLvl - 1).coerceAtLeast(0)
        val forged = when (recipe.id) {
            "smelt_copper" -> LootGenerator.materialItem("ingot_copper", "Copper Ingot", ItemCategory.INGOT, MaterialTier.COPPER, 1, 20)
            "smelt_iron" -> LootGenerator.materialItem("ingot_iron", "Iron Ingot", ItemCategory.INGOT, MaterialTier.IRON, 1, 35)
            "smelt_steel" -> LootGenerator.materialItem("ingot_steel", "Steel Ingot", ItemCategory.INGOT, MaterialTier.STEEL, 1, 55)
            "smelt_mithril" -> LootGenerator.materialItem("ingot_mithril", "Mithril Ingot", ItemCategory.INGOT, MaterialTier.MITHRIL, 1, 95)
            "smelt_ebony" -> LootGenerator.materialItem("ingot_ebony", "Ebony Ingot", ItemCategory.INGOT, MaterialTier.EBONY, 1, 145)
            "smelt_adamantite" -> LootGenerator.materialItem("ingot_adamantite", "Adamantite Ingot", ItemCategory.INGOT, MaterialTier.ADAMANTITE, 1, 220)
            "forge_iron_blade" -> Item(LootGenerator.newItemId(), "craft_iron_blade", "Forged Iron Broadblade", category = ItemCategory.WEAPON, rarity = ItemRarity.UNCOMMON, equipSlot = EquipSlot.WEAPON, minDmg = 6 + bonusStat / 2, maxDmg = 12 + bonusStat, hitBonus = 2 + bonusStat / 2, material = MaterialTier.IRON, valueGold = 85, isCustomCrafted = true, lore = "Hand-forged Iron blade ready for enchanting.")
            "forge_steel_plate" -> Item(LootGenerator.newItemId(), "craft_steel_plate", "Forged Steel Cuirass", category = ItemCategory.ARMOR, rarity = ItemRarity.RARE, equipSlot = EquipSlot.ARMOR, acBonus = 8 + bonusStat, material = MaterialTier.STEEL, valueGold = 135, isCustomCrafted = true, lore = "Riveted masterwork cuirass.")
            "forge_mithril_blade" -> Item(LootGenerator.newItemId(), "craft_mithril_blade", "Forged Mithril Runeblade", category = ItemCategory.WEAPON, rarity = ItemRarity.RARE, equipSlot = EquipSlot.WEAPON, minDmg = 9 + bonusStat, maxDmg = 17 + bonusStat, hitBonus = 4 + bonusStat / 2, speedBonus = 2, material = MaterialTier.MITHRIL, valueGold = 240, isCustomCrafted = true, lore = "Gleaming Mithril edge (75 Enchant Capacity).")
            "forge_ebony_armor" -> Item(LootGenerator.newItemId(), "craft_ebony_armor", "Forged Ebony Mail", category = ItemCategory.ARMOR, rarity = ItemRarity.EPIC, equipSlot = EquipSlot.ARMOR, acBonus = 13 + bonusStat, resistFire = true, material = MaterialTier.EBONY, valueGold = 380, isCustomCrafted = true, lore = "Dark volcanic Ebony armor (110 Enchant Capacity).")
            "forge_adamantite_blade" -> Item(LootGenerator.newItemId(), "craft_adamantite_blade", "Forged Adamantite Greatsword", category = ItemCategory.WEAPON, rarity = ItemRarity.EPIC, equipSlot = EquipSlot.WEAPON, minDmg = 14 + bonusStat, maxDmg = 26 + bonusStat * 2, hitBonus = 6 + bonusStat, speedBonus = 3, material = MaterialTier.ADAMANTITE, valueGold = 540, isCustomCrafted = true, lore = "Peerless star-metal greatsword (150 Enchant Capacity).")
            "forge_ring_blank" -> Item(LootGenerator.newItemId(), "craft_mithril_ring", "Polished Mithril Band", category = ItemCategory.RING, rarity = ItemRarity.UNCOMMON, equipSlot = EquipSlot.RING, acBonus = 1, material = MaterialTier.MITHRIL, valueGold = 90, isCustomCrafted = true, lore = "Unbound mithril ring ideal for Constant Effects.")
            "forge_soulgem_petty" -> LootGenerator.emptySoulGem(SoulGemTier.LESSER)
            "cook_stew" -> Item(LootGenerator.newItemId(), "craft_stew", "Spiced Trail Stew", category = ItemCategory.FOOD, rarity = ItemRarity.UNCOMMON, effect = ItemEffect.COOKED_MEAL, valueGold = 28, lore = "Hearty meal restoring Food, Thirst, Fatigue & +15 HP.")
            "brew_heal" -> Item(LootGenerator.newItemId(), "potion_heal_major", "Potion of Cure Critical Wounds", "Potion of Cure Critical Wounds", ItemCategory.POTION, ItemRarity.UNCOMMON, effect = ItemEffect.HEAL_MAJOR, identified = true, valueGold = 55, lore = "Restores 55-82 HP & cures poison.")
            "brew_mana" -> Item(LootGenerator.newItemId(), "potion_mana", "Potion of Restore Mana", "Potion of Restore Mana", ItemCategory.POTION, effect = ItemEffect.RESTORE_MANA, identified = true, valueGold = 32, lore = "Restores 25-42 MP.")
            else -> Item(LootGenerator.newItemId(), "potion_haste", "Potion of Speed", "Potion of Speed", ItemCategory.POTION, ItemRarity.UNCOMMON, effect = ItemEffect.HASTE, identified = true, valueGold = 48, lore = "+20 Speed for 12 turns.")
        }

        bag = GameEngine.addItemToBag(bag, forged)
        var s = state.copy(player = state.player.copy(inventory = bag))
        s = CombatResolver.addLog(s, "Crafted ${forged.name}!", LogCategory.LOOT)
        s = gainSkillXp(s, recipe.requiredSkill, 18)
        return s
    }

    fun enchantPreviewChance(state: GameState, targetItem: Item, soulGem: Item, trigger: EnchantTrigger, effects: List<EnchantEffectType>): Pair<Int, Int> {
        val totalCost = effects.sumOf { it.baseCost } + if (trigger == EnchantTrigger.CONSTANT) 20 else 0
        val cap = targetItem.material.enchantCapacity + soulGem.trappedSoulPower / 5
        val skill = state.player.skillLevel(SurvivalSkill.ENCHANTING)
        val rawChance = 55 + skill * 5 + (state.player.stats.intel - 10) * 2 - (totalCost / 4)
        return totalCost to cap.also { } toPairChance rawChance.coerceIn(30, 100)
    }

    private infix fun Pair<Int, Int>.toPairChance(chance: Int): Pair<Int, Int> = first to chance

    fun enchantCapacityFor(targetItem: Item, soulGem: Item): Int =
        targetItem.material.enchantCapacity + soulGem.trappedSoulPower / 5

    fun enchantCustomItem(
        state: GameState,
        targetItemId: String,
        soulGemId: String,
        trigger: EnchantTrigger,
        effects: List<EnchantEffectType>,
        customName: String,
        rng: SeededRng
    ): Pair<GameState, Item?> {
        if (effects.isEmpty()) return CombatResolver.addLog(state, "Choose at least 1 enchantment effect.", LogCategory.SYSTEM) to null
        val target = state.player.inventory.find { it.id == targetItemId }
            ?: return CombatResolver.addLog(state, "Choose an unenchanted item from your pack.", LogCategory.SYSTEM) to null
        val gem = state.player.inventory.find { it.id == soulGemId }
            ?: return CombatResolver.addLog(state, "Select a filled Soul Gem.", LogCategory.SYSTEM) to null

        if (gem.trappedSoulPower <= 0 || gem.trappedSoulName.isBlank()) {
            return CombatResolver.addLog(state, "That Soul Gem is empty! Cast Soul Trap on a foe first.", LogCategory.SYSTEM) to null
        }
        if (trigger == EnchantTrigger.CONSTANT && (gem.soulGemTier?.ordinal ?: 0) < SoulGemTier.GREATER.ordinal) {
            return CombatResolver.addLog(state, "Constant Effect requires a Greater or Grand Soul Gem.", LogCategory.SYSTEM) to null
        }
        if (trigger == EnchantTrigger.CONSTANT && effects.any { !it.allowConstant }) {
            return CombatResolver.addLog(state, "Strike effects cannot be bound as Constant Effects.", LogCategory.SYSTEM) to null
        }

        val cap = enchantCapacityFor(target, gem)
        val (cost, chance) = enchantPreviewChance(state, target, gem, trigger, effects)
        if (cost > cap) {
            return CombatResolver.addLog(state, "Enchant cost ($cost) exceeds item + soul capacity ($cap)!", LogCategory.DANGER) to null
        }

        // Consume Soul Gem regardless of success (authentic Morrowind risk, but keep target item intact!)
        var bag = consumeById(state.player.inventory, gem.id)
        val success = rng.nextInt(1, 100) <= chance
        if (!success) {
            var failState = state.copy(player = state.player.copy(inventory = bag))
            failState = CombatResolver.addLog(failState, "The binding fizzles! ${gem.trappedSoulName}'s soul dissipates ($chance% odds).", LogCategory.DANGER)
            failState = gainSkillXp(failState, SurvivalSkill.ENCHANTING, 12)
            return failState to null
        }

        val maxCharge = (gem.trappedSoulPower * 2).coerceAtLeast(60)
        val finalName = customName.trim().ifEmpty { "${target.name} of ${effects.first().displayName}" }.take(46)
        var newAc = target.acBonus
        var newMin = target.minDmg
        var newMax = target.maxDmg
        var newSpd = target.speedBonus
        var newLight = target.lightRadius
        var newFire = target.resistFire
        var newFrost = target.resistFrost
        var newStat = target.statBonus

        if (trigger == EnchantTrigger.CONSTANT) {
            effects.forEach { eff ->
                when (eff) {
                    EnchantEffectType.FORTIFY_STR -> {
                        newStat = newStat.copy(str = newStat.str + 2)
                        newMin += 2; newMax += 3
                    }
                    EnchantEffectType.FORTIFY_INT -> newStat = newStat.copy(intel = newStat.intel + 2)
                    EnchantEffectType.FORTIFY_AC -> newAc += 4
                    EnchantEffectType.WARD_ELEMENTS -> {
                        newFire = true; newFrost = true
                    }
                    EnchantEffectType.SWIFTNESS -> newSpd += 6
                    EnchantEffectType.TELEPATHY -> newLight = maxOf(newLight, 4)
                    else -> {}
                }
            }
        }

        val newRarity = when {
            gem.soulGemTier == SoulGemTier.GRAND -> ItemRarity.MYTHIC
            gem.soulGemTier == SoulGemTier.GREATER -> ItemRarity.EPIC
            else -> ItemRarity.RARE
        }
        val effSummary = effects.joinToString(", ") { it.displayName }
        val enchanted = target.copy(
            name = finalName,
            rarity = maxOf(target.rarity, newRarity),
            acBonus = newAc,
            minDmg = newMin,
            maxDmg = newMax,
            speedBonus = newSpd,
            lightRadius = newLight,
            resistFire = newFire,
            resistFrost = newFrost,
            statBonus = newStat,
            effect = if (trigger == EnchantTrigger.ON_USE) ItemEffect.CUSTOM_ENCHANT_USE else target.effect,
            enchantTrigger = trigger,
            enchantEffects = effects,
            enchantMagnitude = (1 + state.player.skillLevel(SurvivalSkill.ENCHANTING) / 2).coerceAtLeast(1),
            enchantCharge = if (trigger == EnchantTrigger.CONSTANT) 0 else maxCharge,
            enchantMaxCharge = if (trigger == EnchantTrigger.CONSTANT) 0 else maxCharge,
            valueGold = target.valueGold + gem.trappedSoulPower * 3,
            isCustomCrafted = true,
            lore = "${trigger.displayName}: $effSummary (Bound ${gem.trappedSoulName} soul)."
        )

        bag = bag.map { if (it.id == target.id) enchanted else it }
        var artifacts = state.artifactsFound
        if (enchanted.rarity == ItemRarity.MYTHIC && enchanted.name !in artifacts) {
            artifacts = artifacts + enchanted.name
        }
        var next = state.copy(
            player = state.player.copy(inventory = bag),
            artifactsFound = artifacts
        )
        next = CombatResolver.addLog(next, "ENCHANTED! Bound ${gem.trappedSoulName} into ${enchanted.name}!", LogCategory.LEVEL_UP)
        next = gainSkillXp(next, SurvivalSkill.ENCHANTING, 28)
        return next to enchanted
    }

    fun applyCustomLoreToItem(state: GameState, itemId: String, newTitle: String, newLore: String): GameState {
        val cleanTitle = newTitle.trim().take(54)
        val cleanLore = newLore.trim().take(320)
        if (cleanTitle.isEmpty() && cleanLore.isEmpty()) return state

        var foundArtifacts = state.artifactsFound
        val updatedBag = state.player.inventory.map { item ->
            if (item.id == itemId) {
                val updated = item.copy(
                    name = if (cleanTitle.isNotEmpty()) cleanTitle else item.name,
                    lore = if (cleanLore.isNotEmpty()) cleanLore else item.lore
                )
                if (updated.rarity == ItemRarity.MYTHIC && updated.name !in foundArtifacts) {
                    foundArtifacts = foundArtifacts + updated.name
                }
                updated
            } else item
        }
        val updatedEquip = state.player.equipment.mapValues { (_, item) ->
            if (item.id == itemId) {
                val updated = item.copy(
                    name = if (cleanTitle.isNotEmpty()) cleanTitle else item.name,
                    lore = if (cleanLore.isNotEmpty()) cleanLore else item.lore
                )
                if (updated.rarity == ItemRarity.MYTHIC && updated.name !in foundArtifacts) {
                    foundArtifacts = foundArtifacts + updated.name
                }
                updated
            } else item
        }
        var s = state.copy(
            player = state.player.copy(inventory = updatedBag, equipment = updatedEquip),
            artifactsFound = foundArtifacts
        )
        return CombatResolver.addLog(s, "Town Sage etched legend onto '$cleanTitle'.", LogCategory.LORE)
    }

    fun grantRandomMutation(state: GameState, rng: SeededRng, sourceLabel: String): GameState {
        if (!state.sandbox.chaosMutationsEnabled) {
            return CombatResolver.addLog(state, "$sourceLabel hums quietly.", LogCategory.LORE)
        }
        val available = ChaosMutation.entries.filter { it !in state.player.mutations }
        if (available.isEmpty()) {
            val heal = 25
            return CombatResolver.addLog(
                state.copy(player = state.player.copy(hp = (state.player.hp + heal).coerceAtMost(state.player.maxHp))),
                "$sourceLabel pulses, mending your flesh (+$heal HP).",
                LogCategory.LORE
            )
        }
        val picked = rng.pick(available)
        var p = state.player.copy(mutations = state.player.mutations + picked)
        if (picked == ChaosMutation.ARCANE_FOUNTAIN) {
            p = p.copy(maxMp = p.maxMp + 14, mp = p.mp + 14)
        }
        if (picked == ChaosMutation.IRON_STOMACH) {
            p = p.copy(maxFood = p.maxFood + 350, food = p.food + 250)
        }
        return CombatResolver.addLog(
            state.copy(player = p),
            "CHAOS MUTATION! $sourceLabel warps you: ${picked.title} (${picked.summary})",
            LogCategory.LEVEL_UP
        )
    }

    fun recordWildernessTileDelta(state: GameState, wx: Int, wy: Int, newTile: TileType): GameState {
        if (!state.currentLevel.isWilderness) return state
        val cx = WorldChunkStreamer.chunkCoord(wx)
        val cy = WorldChunkStreamer.chunkCoord(wy)
        val key = WorldChunkStreamer.chunkKey(cx, cy)
        val existing = state.chunkDeltas[key] ?: ChunkDelta(chunkKey = key)
        val updated = existing.copy(modifiedTiles = existing.modifiedTiles + ("$wx,$wy" to newTile))
        return state.copy(chunkDeltas = state.chunkDeltas + (key to updated))
    }

    private fun consumeTemplate(bag: List<Item>, templateKey: String, amount: Int): List<Item> {
        var remaining = amount
        return bag.mapNotNull { item ->
            if (item.templateKey != templateKey || remaining <= 0) {
                item
            } else if (item.quantity > remaining) {
                val left = item.quantity - remaining
                remaining = 0
                item.copy(quantity = left)
            } else {
                remaining -= item.quantity
                null
            }
        }
    }

    private fun consumeById(bag: List<Item>, itemId: String): List<Item> =
        bag.mapNotNull {
            if (it.id != itemId) it
            else if (it.quantity > 1) it.copy(quantity = it.quantity - 1)
            else null
        }
}
