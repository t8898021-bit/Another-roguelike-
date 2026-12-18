package com.example.game.procgen

import com.example.game.model.EquipSlot
import com.example.game.model.HeroClass
import com.example.game.model.Item
import com.example.game.model.ItemCategory
import com.example.game.model.ItemEffect
import com.example.game.model.ItemRarity
import com.example.game.model.MaterialTier
import com.example.game.model.SandboxConfig
import com.example.game.model.SeededRng
import com.example.game.model.SoulGemTier
import com.example.game.model.StatBlock
import com.example.game.model.TownItemListing
import java.util.UUID
import kotlin.math.roundToInt

object LootGenerator {

    val potionTemplates = listOf(
        "potion_heal_minor" to ("Potion of Cure Light Wounds" to ItemEffect.HEAL_MINOR),
        "potion_heal_major" to ("Potion of Cure Critical Wounds" to ItemEffect.HEAL_MAJOR),
        "potion_mana" to ("Potion of Restore Mana" to ItemEffect.RESTORE_MANA),
        "potion_haste" to ("Potion of Speed" to ItemEffect.HASTE),
        "potion_berserk" to ("Potion of Berserk Strength" to ItemEffect.BERSERK),
        "potion_resist" to ("Potion of Resistance" to ItemEffect.RESIST_ALL),
        "potion_cure_poison" to ("Potion of Neutralize Poison" to ItemEffect.CURE_POISON)
    )

    val scrollTemplates = listOf(
        "scroll_identify" to ("Scroll of Identify" to ItemEffect.SCROLL_IDENTIFY),
        "scroll_teleport" to ("Scroll of Phase Door" to ItemEffect.SCROLL_TELEPORT),
        "scroll_mapping" to ("Scroll of Magic Mapping" to ItemEffect.SCROLL_MAPPING),
        "scroll_recall" to ("Scroll of Word of Recall" to ItemEffect.SCROLL_RECALL),
        "scroll_fireball" to ("Scroll of Firestorm" to ItemEffect.SCROLL_FIREBALL),
        "scroll_soul_trap" to ("Scroll of Soul Trap" to ItemEffect.TRAP_SOUL)
    )

    val wandTemplates = listOf(
        "wand_bolt" to ("Wand of Magic Missile" to ItemEffect.WAND_BOLT),
        "wand_frost" to ("Wand of Frost Bolts" to ItemEffect.WAND_FROST),
        "wand_teleport" to ("Wand of Teleport Other" to ItemEffect.WAND_TELEPORT_MONSTER)
    )

    val ringTemplates = listOf(
        "ring_protection" to "Ring of Protection",
        "ring_slaying" to "Ring of Slaying",
        "ring_speed" to "Ring of Swiftness",
        "ring_fire" to "Ring of Flame Ward",
        "ring_frost" to "Ring of Frost Ward",
        "ring_strength" to "Ring of Might",
        "ring_intellect" to "Ring of Magi"
    )

    fun newItemId(): String = UUID.randomUUID().toString().take(8)

    fun starterItems(
        heroClass: HeroClass,
        rng: SeededRng,
        sandbox: SandboxConfig = SandboxConfig()
    ): Pair<Map<String, Item>, List<Item>> {
        val equipped = mutableMapOf<String, Item>()
        val bag = mutableListOf<Item>()

        val weapon = when (heroClass) {
            HeroClass.WARRIOR -> Item(newItemId(), "wpn_longsword", "Iron Longsword", category = ItemCategory.WEAPON, equipSlot = EquipSlot.WEAPON, minDmg = 4, maxDmg = 9, hitBonus = 1, valueGold = 35, material = MaterialTier.IRON)
            HeroClass.PALADIN -> Item(newItemId(), "wpn_mace", "Blessed Mace", category = ItemCategory.WEAPON, equipSlot = EquipSlot.WEAPON, minDmg = 4, maxDmg = 8, hitBonus = 1, slayTag = "Undead", valueGold = 40, material = MaterialTier.IRON)
            HeroClass.RANGER -> Item(newItemId(), "wpn_shortsword", "Ranger Shortsword", category = ItemCategory.WEAPON, equipSlot = EquipSlot.WEAPON, minDmg = 3, maxDmg = 7, hitBonus = 2, valueGold = 30, material = MaterialTier.IRON)
            HeroClass.ROGUE -> Item(newItemId(), "wpn_dagger", "Balanced Dirk", category = ItemCategory.WEAPON, equipSlot = EquipSlot.WEAPON, minDmg = 3, maxDmg = 6, hitBonus = 3, speedBonus = 2, valueGold = 28, material = MaterialTier.IRON)
            HeroClass.MAGE -> Item(newItemId(), "wpn_staff", "Gnarled Quarterstaff", category = ItemCategory.WEAPON, equipSlot = EquipSlot.WEAPON, minDmg = 2, maxDmg = 5, hitBonus = 1, statBonus = StatBlock(0, 1, 0, 0, 0, 0), valueGold = 25, material = MaterialTier.COPPER)
        }
        equipped[EquipSlot.WEAPON.name] = weapon

        val armor = when (heroClass) {
            HeroClass.WARRIOR, HeroClass.PALADIN -> Item(newItemId(), "arm_chain", "Chain Hauberk", category = ItemCategory.ARMOR, equipSlot = EquipSlot.ARMOR, acBonus = 5, valueGold = 45, material = MaterialTier.IRON)
            HeroClass.RANGER, HeroClass.ROGUE -> Item(newItemId(), "arm_leather", "Studded Leather", category = ItemCategory.ARMOR, equipSlot = EquipSlot.ARMOR, acBonus = 3, valueGold = 30, material = MaterialTier.COPPER)
            HeroClass.MAGE -> Item(newItemId(), "arm_robe", "Apprentice Robes", category = ItemCategory.ARMOR, equipSlot = EquipSlot.ARMOR, acBonus = 2, statBonus = StatBlock(0, 1, 0, 0, 0, 0), valueGold = 25, material = MaterialTier.COPPER)
        }
        equipped[EquipSlot.ARMOR.name] = armor

        equipped[EquipSlot.LIGHT.name] = Item(
            id = newItemId(),
            templateKey = "light_torch",
            name = "Pitch Torch",
            category = ItemCategory.LIGHT,
            equipSlot = EquipSlot.LIGHT,
            lightRadius = 5,
            valueGold = 12,
            lore = "Sputtering resin flame that pierces dungeon gloom."
        )

        if (heroClass == HeroClass.RANGER || heroClass == HeroClass.ROGUE) {
            equipped[EquipSlot.BOW.name] = Item(
                id = newItemId(),
                templateKey = "bow_short",
                name = "Hunting Shortbow",
                category = ItemCategory.BOW,
                equipSlot = EquipSlot.BOW,
                minDmg = 4,
                maxDmg = 8,
                hitBonus = 2,
                valueGold = 35,
                material = MaterialTier.COPPER
            )
        }

        if (sandbox.miningSmithingEnabled) {
            bag += Item(
                id = newItemId(),
                templateKey = "pickaxe_iron",
                name = "Miner's Iron Pickaxe",
                category = ItemCategory.PICKAXE,
                material = MaterialTier.IRON,
                quantity = 1,
                identified = true,
                valueGold = 25,
                lore = "Carves ore seams (*), boulders, and soul crystal nodes."
            )
        }
        if (sandbox.soulEnchantingEnabled) {
            bag += emptySoulGem(SoulGemTier.PETTY, quantity = 2)
            bag += Item(
                id = newItemId(),
                templateKey = "scroll_soul_trap",
                name = "Scroll of Soul Trap",
                flavorName = "Scroll of Soul Trap",
                category = ItemCategory.SCROLL,
                effect = ItemEffect.TRAP_SOUL,
                quantity = if (heroClass == HeroClass.MAGE) 3 else 2,
                identified = true,
                valueGold = 28,
                lore = "Binds the soul of nearby foes for 10 turns into an empty Soul Gem."
            )
        }

        bag += Item(
            id = newItemId(),
            templateKey = "potion_heal_minor",
            name = "Potion of Cure Light Wounds",
            flavorName = "Potion of Cure Light Wounds",
            category = ItemCategory.POTION,
            effect = ItemEffect.HEAL_MINOR,
            quantity = 2,
            identified = true,
            valueGold = 15,
            lore = "Restores 22-32 HP immediately."
        )
        if (sandbox.survivalNeedsEnabled || sandbox.foragingCampcraftEnabled) {
            bag += Item(
                id = newItemId(),
                templateKey = "food_ration",
                name = "Waybread Ration",
                category = ItemCategory.FOOD,
                effect = ItemEffect.RATION,
                quantity = 2,
                identified = true,
                valueGold = 8,
                lore = "Dense travelers' loaf restoring 350 food."
            )
        }
        if (sandbox.foragingCampcraftEnabled) {
            bag += Item(
                id = newItemId(),
                templateKey = "mat_timber",
                name = "Dry Campfire Timber",
                category = ItemCategory.TIMBER,
                quantity = 2,
                identified = true,
                valueGold = 6,
                lore = "Kindling for pitching a wilderness Campfire."
            )
        }
        if (heroClass == HeroClass.MAGE || heroClass == HeroClass.PALADIN) {
            bag += Item(
                id = newItemId(),
                templateKey = "potion_mana",
                name = "Potion of Restore Mana",
                flavorName = "Potion of Restore Mana",
                category = ItemCategory.POTION,
                effect = ItemEffect.RESTORE_MANA,
                quantity = 2,
                identified = true,
                valueGold = 20,
                lore = "Replenishes arcane and spiritual reserves."
            )
        }
        if (rng.nextBoolean(0.65)) {
            bag += Item(
                id = newItemId(),
                templateKey = "scroll_identify",
                name = "Scroll of Identify",
                flavorName = "Scroll of Identify",
                category = ItemCategory.SCROLL,
                effect = ItemEffect.SCROLL_IDENTIFY,
                quantity = 1,
                identified = true,
                valueGold = 25,
                lore = "Reveals the true properties of all unknown gear in your pack."
            )
        }

        return equipped to bag
    }

    fun emptySoulGem(tier: SoulGemTier, quantity: Int = 1, posX: Int = -1, posY: Int = -1): Item {
        val rarity = when (tier) {
            SoulGemTier.PETTY -> ItemRarity.COMMON
            SoulGemTier.LESSER -> ItemRarity.UNCOMMON
            SoulGemTier.COMMON -> ItemRarity.UNCOMMON
            SoulGemTier.GREATER -> ItemRarity.RARE
            SoulGemTier.GRAND -> ItemRarity.EPIC
        }
        return Item(
            id = newItemId(),
            templateKey = "soulgem_${tier.name.lowercase()}",
            name = "${tier.displayName} (Empty)",
            category = ItemCategory.SOUL_GEM,
            rarity = rarity,
            soulGemTier = tier,
            quantity = quantity,
            identified = true,
            valueGold = tier.baseGold,
            lore = "Empty vessel capable of holding up to ${tier.maxPower} soul power.",
            posX = posX,
            posY = posY
        )
    }

    fun materialItem(templateKey: String, name: String, category: ItemCategory, material: MaterialTier = MaterialTier.NONE, quantity: Int = 1, valueGold: Int = 12, lore: String = ""): Item =
        Item(
            id = newItemId(),
            templateKey = templateKey,
            name = name,
            category = category,
            rarity = when {
                material.tierRank >= 5 -> ItemRarity.EPIC
                material.tierRank >= 4 -> ItemRarity.RARE
                material.tierRank >= 3 -> ItemRarity.UNCOMMON
                else -> ItemRarity.COMMON
            },
            material = material,
            quantity = quantity,
            identified = true,
            valueGold = valueGold,
            lore = lore
        )

    fun generateLoot(
        depth: Int,
        flavorMap: Map<String, String>,
        rng: SeededRng,
        forceRarity: ItemRarity? = null,
        posX: Int = -1,
        posY: Int = -1,
        sandbox: SandboxConfig = SandboxConfig()
    ): Item {
        val rarity = forceRarity ?: rollRarity(depth, rng)
        val table = mutableListOf(
            ItemCategory.POTION to 22,
            ItemCategory.SCROLL to 17,
            ItemCategory.WEAPON to 15,
            ItemCategory.ARMOR to 13,
            ItemCategory.RING to 6,
            ItemCategory.BOW to 5,
            ItemCategory.SHIELD to 5,
            ItemCategory.HELM to 4,
            ItemCategory.BOOTS to 4,
            ItemCategory.WAND to 5,
            ItemCategory.AMULET to 3,
            ItemCategory.LIGHT to 3
        )
        if (sandbox.soulEnchantingEnabled) table += ItemCategory.SOUL_GEM to 9
        if (sandbox.survivalNeedsEnabled) table += ItemCategory.FOOD to 7
        val category = rng.weightedPick(table)

        return when (category) {
            ItemCategory.SOUL_GEM -> {
                val tier = when {
                    depth >= 10 || rarity == ItemRarity.MYTHIC -> SoulGemTier.GRAND
                    depth >= 7 || rarity == ItemRarity.EPIC -> SoulGemTier.GREATER
                    depth >= 4 -> SoulGemTier.COMMON
                    depth >= 2 -> SoulGemTier.LESSER
                    else -> SoulGemTier.PETTY
                }
                emptySoulGem(tier, quantity = 1, posX = posX, posY = posY)
            }
            ItemCategory.POTION -> {
                val (key, pair) = rng.pick(potionTemplates)
                val (name, effect) = pair
                Item(
                    id = newItemId(),
                    templateKey = key,
                    name = name,
                    flavorName = flavorMap[key] ?: name,
                    category = ItemCategory.POTION,
                    rarity = if (effect == ItemEffect.HASTE || effect == ItemEffect.RESIST_ALL) ItemRarity.UNCOMMON else ItemRarity.COMMON,
                    effect = effect,
                    quantity = 1,
                    identified = false,
                    valueGold = 18 + depth * 2,
                    posX = posX,
                    posY = posY
                )
            }
            ItemCategory.SCROLL -> {
                val allowedScrolls = if (sandbox.soulEnchantingEnabled) {
                    scrollTemplates
                } else {
                    scrollTemplates.filterNot { it.second.second == ItemEffect.TRAP_SOUL }
                }
                val (key, pair) = rng.pick(allowedScrolls)
                val (name, effect) = pair
                Item(
                    id = newItemId(),
                    templateKey = key,
                    name = name,
                    flavorName = flavorMap[key] ?: name,
                    category = ItemCategory.SCROLL,
                    rarity = if (effect == ItemEffect.SCROLL_FIREBALL || effect == ItemEffect.SCROLL_MAPPING) ItemRarity.UNCOMMON else ItemRarity.COMMON,
                    effect = effect,
                    quantity = 1,
                    identified = false,
                    valueGold = 24 + depth * 3,
                    posX = posX,
                    posY = posY
                )
            }
            ItemCategory.WAND -> {
                val (key, pair) = rng.pick(wandTemplates)
                val (name, effect) = pair
                val charges = rng.nextInt(3, 6)
                Item(
                    id = newItemId(),
                    templateKey = key,
                    name = name,
                    flavorName = flavorMap[key] ?: name,
                    category = ItemCategory.WAND,
                    rarity = ItemRarity.UNCOMMON,
                    effect = effect,
                    charges = charges,
                    maxCharges = charges,
                    identified = false,
                    valueGold = 55 + depth * 6,
                    posX = posX,
                    posY = posY
                )
            }
            ItemCategory.FOOD -> {
                val names = listOf("Elven Lembas", "Salted Venison", "Waybread Ration", "Honeycomb Loaf")
                Item(
                    id = newItemId(),
                    templateKey = "food_ration",
                    name = rng.pick(names),
                    category = ItemCategory.FOOD,
                    effect = ItemEffect.RATION,
                    quantity = 1,
                    identified = true,
                    valueGold = 10,
                    lore = "Restores 350 food.",
                    posX = posX,
                    posY = posY
                )
            }
            ItemCategory.LIGHT -> {
                val isArtifact = rarity == ItemRarity.MYTHIC
                val baseName = if (depth >= 4 || rarity.ordinal >= 2) "Brass Lantern" else "Ever-Torch"
                val radius = if (isArtifact) 8 else if (baseName == "Brass Lantern") 7 else 5
                val (finalName, lore) = if (isArtifact) FlavorGenerator.generateArtifactTitle("Phial", rng) else (baseName to "Casts steady light across $radius tiles.")
                Item(
                    id = newItemId(),
                    templateKey = "light_${rarity.name}",
                    name = finalName,
                    category = ItemCategory.LIGHT,
                    rarity = rarity,
                    equipSlot = EquipSlot.LIGHT,
                    lightRadius = radius,
                    resistShadow = rarity.ordinal >= 2,
                    material = MaterialTier.COPPER,
                    valueGold = 35 * (rarity.ordinal + 1),
                    lore = lore,
                    posX = posX,
                    posY = posY
                )
            }
            ItemCategory.WEAPON -> generateWeapon(depth, rarity, rng, posX, posY)
            ItemCategory.BOW -> generateBow(depth, rarity, rng, posX, posY)
            ItemCategory.ARMOR, ItemCategory.SHIELD, ItemCategory.HELM, ItemCategory.BOOTS ->
                generateArmorPiece(category, depth, rarity, rng, posX, posY)
            ItemCategory.RING -> generateRing(depth, rarity, flavorMap, rng, posX, posY)
            ItemCategory.AMULET -> generateAmulet(depth, rarity, rng, posX, posY)
            else -> emptySoulGem(SoulGemTier.PETTY, 1, posX, posY)
        }
    }

    private fun rollMaterialFor(depth: Int, rarity: ItemRarity): MaterialTier = when {
        depth >= 12 || rarity == ItemRarity.MYTHIC -> MaterialTier.ADAMANTITE
        depth >= 8 || rarity == ItemRarity.EPIC -> MaterialTier.EBONY
        depth >= 5 || rarity == ItemRarity.RARE -> MaterialTier.MITHRIL
        depth >= 3 || rarity == ItemRarity.UNCOMMON -> MaterialTier.STEEL
        depth >= 1 -> MaterialTier.IRON
        else -> MaterialTier.COPPER
    }

    private fun rollRarity(depth: Int, rng: SeededRng): ItemRarity {
        val mythicWeight = (depth * 2).coerceAtMost(16)
        val epicWeight = (4 + depth * 3).coerceAtMost(24)
        val rareWeight = (10 + depth * 4).coerceAtMost(32)
        val uncommonWeight = 28
        val commonWeight = (50 - depth * 3).coerceAtLeast(10)
        return rng.weightedPick(
            listOf(
                ItemRarity.COMMON to commonWeight,
                ItemRarity.UNCOMMON to uncommonWeight,
                ItemRarity.RARE to rareWeight,
                ItemRarity.EPIC to epicWeight,
                ItemRarity.MYTHIC to mythicWeight
            )
        )
    }

    private fun generateWeapon(depth: Int, rarity: ItemRarity, rng: SeededRng, x: Int, y: Int): Item {
        val bases = listOf(
            Triple("Dagger", 3, 6),
            Triple("Broad Sword", 5, 10),
            Triple("Battle Axe", 6, 12),
            Triple("War Hammer", 6, 11),
            Triple("Bastard Sword", 7, 13),
            Triple("Runeblade", 8, 15)
        )
        val base = bases[rng.nextInt(0, (bases.size - 1).coerceAtMost(2 + depth / 2))]
        val tierScale = (1.0 + depth * 0.14) * rarity.multiplier
        val minDmg = (base.second * tierScale).roundToInt().coerceAtLeast(3)
        val maxDmg = (base.third * tierScale).roundToInt().coerceAtLeast(minDmg + 3)
        val hitBonus = rarity.ordinal * 2 + depth / 2
        val mat = rollMaterialFor(depth, rarity)

        val slayTags = listOf("Undead", "Dragon", "Demon", "Orc", "Beast")
        val slay = if (rarity.ordinal >= 2) rng.pick(slayTags) else ""
        val prefix = when (rarity) {
            ItemRarity.COMMON -> ""
            ItemRarity.UNCOMMON -> rng.pick(listOf("Fine ", "Tempered ", "Balanced "))
            ItemRarity.RARE -> rng.pick(listOf("Westernesse ", "Gondolin ", "Keen "))
            ItemRarity.EPIC -> rng.pick(listOf("Fury ", "Runed ", "Dragon-Steel "))
            ItemRarity.MYTHIC -> ""
        }
        val suffix = if (slay.isNotEmpty() && rarity != ItemRarity.MYTHIC) " of Slay $slay" else ""
        val (name, lore) = if (rarity == ItemRarity.MYTHIC) {
            FlavorGenerator.generateArtifactTitle(base.first, rng)
        } else {
            ("$prefix${base.first}$suffix" to "${mat.displayName} weapon ($minDmg-$maxDmg dmg).")
        }

        return Item(
            id = newItemId(),
            templateKey = "wpn_${base.first.lowercase()}",
            name = name,
            category = ItemCategory.WEAPON,
            rarity = rarity,
            equipSlot = EquipSlot.WEAPON,
            minDmg = minDmg,
            maxDmg = maxDmg,
            hitBonus = hitBonus,
            statBonus = if (rarity.ordinal >= 3) StatBlock(str = 2, dex = 1, intel = 0, wis = 0, con = 1, chr = 0) else StatBlock(0, 0, 0, 0, 0, 0),
            speedBonus = if (rarity == ItemRarity.MYTHIC) 4 else 0,
            resistFire = rarity == ItemRarity.MYTHIC && rng.nextBoolean(0.5),
            slayTag = slay,
            material = mat,
            valueGold = (25 + minDmg * 5 + rarity.ordinal * 45),
            lore = lore,
            posX = x,
            posY = y
        )
    }

    private fun generateBow(depth: Int, rarity: ItemRarity, rng: SeededRng, x: Int, y: Int): Item {
        val base = rng.pick(listOf(Triple("Shortbow", 4, 8), Triple("Longbow", 6, 11), Triple("Heavy Crossbow", 7, 13)))
        val scale = (1.0 + depth * 0.13) * rarity.multiplier
        val minDmg = (base.second * scale).roundToInt()
        val maxDmg = (base.third * scale).roundToInt().coerceAtLeast(minDmg + 3)
        val mat = rollMaterialFor(depth, rarity)
        val (name, lore) = if (rarity == ItemRarity.MYTHIC) {
            FlavorGenerator.generateArtifactTitle(base.first, rng)
        } else {
            val adj = if (rarity.ordinal >= 2) "Elven " else ""
            "$adj${base.first}" to "Ranged weapon ($minDmg-$maxDmg dmg)."
        }
        return Item(
            id = newItemId(),
            templateKey = "bow_${base.first.lowercase()}",
            name = name,
            category = ItemCategory.BOW,
            rarity = rarity,
            equipSlot = EquipSlot.BOW,
            minDmg = minDmg,
            maxDmg = maxDmg,
            hitBonus = 2 + rarity.ordinal * 2 + depth / 2,
            speedBonus = if (rarity == ItemRarity.MYTHIC) 3 else 0,
            material = mat,
            valueGold = 35 + minDmg * 5 + rarity.ordinal * 40,
            lore = lore,
            posX = x,
            posY = y
        )
    }

    private fun generateArmorPiece(
        category: ItemCategory,
        depth: Int,
        rarity: ItemRarity,
        rng: SeededRng,
        x: Int,
        y: Int
    ): Item {
        val (slot, baseName, baseAc) = when (category) {
            ItemCategory.ARMOR -> Triple(
                EquipSlot.ARMOR,
                rng.pick(listOf("Scale Mail", "Brigandine", "Mithril Coat", "Plate Armor")),
                rng.nextInt(4, 8)
            )
            ItemCategory.SHIELD -> Triple(EquipSlot.SHIELD, rng.pick(listOf("Oak Shield", "Steel Buckler", "Tower Shield")), rng.nextInt(2, 5))
            ItemCategory.HELM -> Triple(EquipSlot.HELM, rng.pick(listOf("Iron Helm", "Winged Crown", "Steel Cap")), rng.nextInt(2, 4))
            else -> Triple(EquipSlot.BOOTS, rng.pick(listOf("Leather Boots", "Greaves", "Elven Boots")), rng.nextInt(1, 3))
        }
        val mat = rollMaterialFor(depth, rarity)
        val ac = ((baseAc + depth / 2) * rarity.multiplier).roundToInt().coerceAtLeast(2)
        val resFire = rarity.ordinal >= 2 && rng.nextBoolean(0.4)
        val resFrost = rarity.ordinal >= 2 && rng.nextBoolean(0.4)
        val resPoison = rarity.ordinal >= 2 && rng.nextBoolean(0.4)
        val speed = if (category == ItemCategory.BOOTS && rarity.ordinal >= 2) rarity.ordinal * 2 else 0
        val (name, lore) = if (rarity == ItemRarity.MYTHIC) {
            FlavorGenerator.generateArtifactTitle(baseName, rng)
        } else {
            val prefix = when (rarity) {
                ItemRarity.COMMON -> ""
                ItemRarity.UNCOMMON -> "Sturdy "
                ItemRarity.RARE -> "Elven "
                ItemRarity.EPIC -> "Dwarven "
                ItemRarity.MYTHIC -> ""
            }
            val resSuffix = when {
                resFire && resFrost -> " of Resistance"
                resFire -> " of Flame Ward"
                resFrost -> " of Frost Ward"
                speed > 0 -> " of Speed"
                else -> ""
            }
            "$prefix$baseName$resSuffix" to "Grants +$ac AC (${mat.displayName})."
        }
        return Item(
            id = newItemId(),
            templateKey = "arm_${baseName.lowercase()}",
            name = name,
            category = category,
            rarity = rarity,
            equipSlot = slot,
            acBonus = ac,
            speedBonus = speed,
            resistFire = resFire,
            resistFrost = resFrost,
            resistPoison = resPoison,
            material = mat,
            statBonus = if (rarity == ItemRarity.MYTHIC) StatBlock(1, 1, 1, 1, 2, 1) else StatBlock(0, 0, 0, 0, 0, 0),
            valueGold = 25 + ac * 9 + rarity.ordinal * 35,
            lore = lore,
            posX = x,
            posY = y
        )
    }

    private fun generateRing(
        depth: Int,
        rarity: ItemRarity,
        flavorMap: Map<String, String>,
        rng: SeededRng,
        x: Int,
        y: Int
    ): Item {
        val (key, baseName) = rng.pick(ringTemplates)
        val effRarity = if (rarity == ItemRarity.COMMON) ItemRarity.UNCOMMON else rarity
        val bonus = (1 + depth / 3 + effRarity.ordinal)
        return Item(
            id = newItemId(),
            templateKey = key,
            name = if (effRarity == ItemRarity.MYTHIC) FlavorGenerator.generateArtifactTitle("Ring", rng).first else "$baseName (+$bonus)",
            flavorName = flavorMap[key] ?: "Engraved Ring",
            category = ItemCategory.RING,
            rarity = effRarity,
            equipSlot = EquipSlot.RING,
            acBonus = if (key == "ring_protection") bonus * 2 else 0,
            hitBonus = if (key == "ring_slaying") bonus * 2 else 0,
            minDmg = if (key == "ring_slaying") bonus else 0,
            maxDmg = if (key == "ring_slaying") bonus * 2 else 0,
            speedBonus = if (key == "ring_speed") bonus * 2 else 0,
            resistFire = key == "ring_fire" || effRarity == ItemRarity.MYTHIC,
            resistFrost = key == "ring_frost" || effRarity == ItemRarity.MYTHIC,
            material = MaterialTier.MITHRIL,
            statBonus = StatBlock(
                str = if (key == "ring_strength") bonus else 0,
                intel = if (key == "ring_intellect") bonus else 0,
                wis = 0, dex = 0, con = 0, chr = 0
            ),
            identified = false,
            valueGold = 60 + bonus * 20,
            posX = x,
            posY = y
        )
    }

    private fun generateAmulet(depth: Int, rarity: ItemRarity, rng: SeededRng, x: Int, y: Int): Item {
        val effRarity = if (rarity == ItemRarity.COMMON) ItemRarity.UNCOMMON else rarity
        val (name, lore) = if (effRarity == ItemRarity.MYTHIC) {
            FlavorGenerator.generateArtifactTitle("Amulet", rng)
        } else {
            rng.pick(listOf("Amulet of Wisdom", "Talisman of Shadows", "Amulet of Vitality")) to "Ancient charm worn about the neck."
        }
        return Item(
            id = newItemId(),
            templateKey = "amulet_${effRarity.name}",
            name = name,
            category = ItemCategory.AMULET,
            rarity = effRarity,
            equipSlot = EquipSlot.AMULET,
            acBonus = 2 + effRarity.ordinal,
            resistShadow = effRarity.ordinal >= 2,
            resistPoison = effRarity.ordinal >= 2,
            material = MaterialTier.EBONY,
            statBonus = StatBlock(0, 1, 2, 0, 2, 1),
            lightRadius = if (effRarity == ItemRarity.MYTHIC) 1 else 0,
            valueGold = 80 + depth * 12 + effRarity.ordinal * 40,
            lore = lore,
            posX = x,
            posY = y
        )
    }

    fun generateTownStock(
        flavorMap: Map<String, String>,
        playerLevel: Int,
        rng: SeededRng,
        sandbox: SandboxConfig = SandboxConfig()
    ): List<TownItemListing> {
        val listings = mutableListOf<TownItemListing>()
        listings += TownItemListing(
            Item(newItemId(), "potion_heal_minor", "Potion of Cure Light Wounds", "Potion of Cure Light Wounds", ItemCategory.POTION, effect = ItemEffect.HEAL_MINOR, identified = true, valueGold = 20, lore = "Restores 22-32 HP."),
            22
        )
        listings += TownItemListing(
            Item(newItemId(), "potion_heal_major", "Potion of Cure Critical Wounds", "Potion of Cure Critical Wounds", ItemCategory.POTION, ItemRarity.UNCOMMON, effect = ItemEffect.HEAL_MAJOR, identified = true, valueGold = 50, lore = "Restores 55-80 HP & cures poison."),
            55
        )
        listings += TownItemListing(
            Item(newItemId(), "potion_mana", "Potion of Restore Mana", "Potion of Restore Mana", ItemCategory.POTION, effect = ItemEffect.RESTORE_MANA, identified = true, valueGold = 30, lore = "Restores 25-40 MP."),
            32
        )
        if (sandbox.survivalNeedsEnabled || sandbox.foragingCampcraftEnabled) {
            listings += TownItemListing(
                Item(newItemId(), "food_ration", "Waybread Ration", category = ItemCategory.FOOD, effect = ItemEffect.RATION, identified = true, valueGold = 10, lore = "Restores 350 food."),
                12
            )
        }
        if (sandbox.soulEnchantingEnabled) {
            listings += TownItemListing(
                Item(newItemId(), "scroll_soul_trap", "Scroll of Soul Trap", "Scroll of Soul Trap", ItemCategory.SCROLL, effect = ItemEffect.TRAP_SOUL, identified = true, valueGold = 30, lore = "Binds dying monsters into empty Soul Gems."),
                32
            )
            listings += TownItemListing(emptySoulGem(SoulGemTier.LESSER), 55)
            listings += TownItemListing(emptySoulGem(SoulGemTier.COMMON), 105)
            if (playerLevel >= 4) {
                listings += TownItemListing(emptySoulGem(SoulGemTier.GREATER), 195)
            }
        }
        listings += TownItemListing(
            Item(newItemId(), "scroll_identify", "Scroll of Identify", "Scroll of Identify", ItemCategory.SCROLL, effect = ItemEffect.SCROLL_IDENTIFY, identified = true, valueGold = 28, lore = "Identifies all unknown items in pack."),
            30
        )
        listings += TownItemListing(
            Item(newItemId(), "scroll_recall", "Scroll of Word of Recall", "Scroll of Word of Recall", ItemCategory.SCROLL, effect = ItemEffect.SCROLL_RECALL, identified = true, valueGold = 45, lore = "Teleports between town and deepest dungeon recall point."),
            48
        )
        if (sandbox.miningSmithingEnabled || sandbox.soulEnchantingEnabled) {
            listings += TownItemListing(
                Item(newItemId(), "repair_kit", "Whetstone & Armor Kit", category = ItemCategory.PICKAXE, effect = ItemEffect.REPAIR_KIT, identified = true, valueGold = 35, lore = "Sharpens weapons or recharges magic items."),
                38
            )
        }
        listings += TownItemListing(
            Item(newItemId(), "light_lantern", "Brass Lantern", category = ItemCategory.LIGHT, rarity = ItemRarity.UNCOMMON, equipSlot = EquipSlot.LIGHT, lightRadius = 7, identified = true, valueGold = 75, lore = "Bright hooded lantern (+7 sight radius)."),
            75
        )
        repeat(4) {
            val item = when (it) {
                0 -> generateWeapon(playerLevel, ItemRarity.UNCOMMON, rng, -1, -1).copy(identified = true)
                1 -> generateArmorPiece(ItemCategory.ARMOR, playerLevel, ItemRarity.UNCOMMON, rng, -1, -1).copy(identified = true)
                2 -> generateBow(playerLevel, ItemRarity.UNCOMMON, rng, -1, -1).copy(identified = true)
                else -> generateLoot(playerLevel + 1, flavorMap, rng, forceRarity = ItemRarity.RARE, sandbox = sandbox).copy(identified = true)
            }
            listings += TownItemListing(item, (item.valueGold * 1.35).roundToInt().coerceAtLeast(30))
        }
        return listings
    }
}
