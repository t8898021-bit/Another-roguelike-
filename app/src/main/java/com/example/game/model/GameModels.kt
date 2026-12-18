package com.example.game.model

import com.squareup.moshi.JsonClass

enum class Race(
    val displayName: String,
    val description: String,
    val strMod: Int,
    val intMod: Int,
    val wisMod: Int,
    val dexMod: Int,
    val conMod: Int,
    val chrMod: Int,
    val baseHpBonus: Int,
    val baseLightBonus: Int,
    val speedBonus: Int
) {
    HUMAN("Human", "Versatile wanderers with balanced potential.", 0, 0, 0, 0, 0, 0, 10, 0, 0),
    HIGH_ELF("High-Elf", "Keen-eyed immortals attuned to arcana and light.", -1, 3, 2, 2, -1, 3, 6, 1, 5),
    DWARF("Dwarf", "Stout stone-delvers resistant to poison and fear (+Mining).", 2, -2, 1, -1, 3, -2, 16, 0, -2),
    HOBBIT("Hobbit", "Nimble scouts with uncanny luck and stealth (+Foraging).", -2, 1, 1, 3, 1, 1, 4, 0, 4),
    HALF_ORC("Half-Orc", "Brutal frontier fighters built for relentless melee.", 3, -2, -2, 0, 2, -3, 15, 0, 0),
    DUNADAN("Dunadan", "Long-lived rangers blessed with heroic vitality.", 2, 1, 1, 2, 2, 2, 14, 0, 3),
    HALF_TITAN("Half-Titan", "Colossal variant bloodline wielding crushing strength.", 5, -1, 0, -2, 4, 0, 24, 0, -4),
    VAMPIRE("Vampire", "Undead nightstalker sustaining on life-drain & shadow wards.", 2, 2, -1, 2, 1, -2, 12, -1, 6),
    KLACKON("Klackon", "Chitinous hive-scout with swift limbs and natural armor.", 1, 0, -1, 3, 2, -3, 11, 0, 8),
    SPECTRE("Spectre", "Translucent spirit-kin gifted in Soul Enchanting & Arcana.", -3, 4, 3, 2, -2, 0, 4, 1, 5)
}

enum class HeroClass(
    val displayName: String,
    val description: String,
    val strMod: Int,
    val intMod: Int,
    val wisMod: Int,
    val dexMod: Int,
    val conMod: Int,
    val hitDie: Int,
    val manaDie: Int,
    val skillTitle: String
) {
    WARRIOR("Warrior", "Master of steel, shields, and devastating cleaves.", 3, -2, -1, 2, 2, 12, 0, "Battle Arts"),
    MAGE("Mage", "Wielder of arcane bolts, soul traps, and elemental blasts.", -2, 4, 1, 1, -1, 6, 10, "Sorcery"),
    RANGER("Ranger", "Wilderness tracker skilled with bow, foraging, and campcraft.", 1, 1, 1, 3, 1, 9, 5, "Wildcraft"),
    ROGUE("Rogue", "Trap-finder and backstabber thriving in shadows.", 0, 1, -1, 4, 0, 8, 4, "Subterfuge"),
    PALADIN("Paladin", "Holy champion blending heavy armor with smiting prayers.", 2, -1, 3, 0, 2, 11, 6, "Crusade")
}

@JsonClass(generateAdapter = true)
data class BirthTrait(
    val id: String,
    val name: String,
    val description: String,
    val hpBonus: Int = 0,
    val mpBonus: Int = 0,
    val speedBonus: Int = 0,
    val lightBonus: Int = 0,
    val acBonus: Int = 0,
    val goldBonus: Int = 0
)

@JsonClass(generateAdapter = true)
data class StatBlock(
    val str: Int = 12,
    val intel: Int = 12,
    val wis: Int = 12,
    val dex: Int = 12,
    val con: Int = 12,
    val chr: Int = 12
)

enum class GameplayPreset(
    val title: String,
    val tag: String,
    val summary: String
) {
    FULL_GLYPHWILDS(
        "Full GlyphWilds",
        "ALL",
        "All systems on: mining, smithing, campcraft, souls, chaos, vaults, endless depths."
    ),
    CLASSIC_ANGBAND(
        "Classic Angband",
        "ANGBAND",
        "Pure dungeon delving with vaults & permadeath; no gathering or survival meters."
    ),
    WILDERNESS_CRAFTER(
        "Wilds Crafter",
        "CRAFTER",
        "Focus on mining, smithing, foraging, campfires & soul enchanting in Adventure mode."
    ),
    CHAOS_ENDLESS(
        "Chaos Endless",
        "CHAOS",
        "Dense vaults, chaos shrines, wild mutations & unbounded infinite scaling."
    )
}

@JsonClass(generateAdapter = true)
data class SandboxConfig(
    val presetTag: String = GameplayPreset.FULL_GLYPHWILDS.tag,
    val dangerScale: Float = 1.0f,
    val resourceAbundance: Float = 1.0f,
    val vaultFrequency: Float = 1.0f,
    val chaosRate: Float = 1.0f,
    val xpScale: Float = 1.0f,
    val permadeathEnabled: Boolean = true,
    val survivalNeedsEnabled: Boolean = true,
    val infiniteScalingEnabled: Boolean = true,
    val miningSmithingEnabled: Boolean = true,
    val foragingCampcraftEnabled: Boolean = true,
    val soulEnchantingEnabled: Boolean = true,
    val chaosMutationsEnabled: Boolean = true,
    val specialVaultsEnabled: Boolean = true
) {
    fun modeLabel(): String {
        val deathTag = if (permadeathEnabled) "PERM" else "ADV"
        return "$presetTag·$deathTag"
    }

    fun activeFeaturesCount(): Int = listOf(
        miningSmithingEnabled,
        foragingCampcraftEnabled,
        soulEnchantingEnabled,
        chaosMutationsEnabled,
        specialVaultsEnabled,
        survivalNeedsEnabled,
        infiniteScalingEnabled,
        permadeathEnabled
    ).count { it }

    companion object {
        fun fromPreset(preset: GameplayPreset): SandboxConfig = when (preset) {
            GameplayPreset.FULL_GLYPHWILDS -> SandboxConfig(
                presetTag = preset.tag,
                permadeathEnabled = true,
                survivalNeedsEnabled = true,
                infiniteScalingEnabled = true,
                miningSmithingEnabled = true,
                foragingCampcraftEnabled = true,
                soulEnchantingEnabled = true,
                chaosMutationsEnabled = true,
                specialVaultsEnabled = true
            )
            GameplayPreset.CLASSIC_ANGBAND -> SandboxConfig(
                presetTag = preset.tag,
                dangerScale = 1.05f,
                vaultFrequency = 1.25f,
                chaosRate = 0.0f,
                permadeathEnabled = true,
                survivalNeedsEnabled = false,
                infiniteScalingEnabled = false,
                miningSmithingEnabled = false,
                foragingCampcraftEnabled = false,
                soulEnchantingEnabled = false,
                chaosMutationsEnabled = false,
                specialVaultsEnabled = true
            )
            GameplayPreset.WILDERNESS_CRAFTER -> SandboxConfig(
                presetTag = preset.tag,
                dangerScale = 0.9f,
                resourceAbundance = 1.4f,
                chaosRate = 0.5f,
                permadeathEnabled = false,
                survivalNeedsEnabled = true,
                infiniteScalingEnabled = true,
                miningSmithingEnabled = true,
                foragingCampcraftEnabled = true,
                soulEnchantingEnabled = true,
                chaosMutationsEnabled = false,
                specialVaultsEnabled = true
            )
            GameplayPreset.CHAOS_ENDLESS -> SandboxConfig(
                presetTag = preset.tag,
                dangerScale = 1.15f,
                resourceAbundance = 1.1f,
                vaultFrequency = 1.5f,
                chaosRate = 1.6f,
                xpScale = 1.2f,
                permadeathEnabled = true,
                survivalNeedsEnabled = false,
                infiniteScalingEnabled = true,
                miningSmithingEnabled = true,
                foragingCampcraftEnabled = false,
                soulEnchantingEnabled = true,
                chaosMutationsEnabled = true,
                specialVaultsEnabled = true
            )
        }
    }
}

enum class SurvivalSkill(val displayName: String, val summary: String) {
    MINING("Mining", "Yields higher-tier ore & faster vein extraction."),
    FORAGING("Foraging", "Boosts herbs, timber, and wild mushroom yields."),
    SMITHING("Smithing", "Improves forged base stats & material mastery."),
    ALCHEMY("Alchemy", "Brews stronger elixirs & poisons at campfires."),
    ENCHANTING("Enchanting", "Raises Morrowind soul-binding success & charge capacity."),
    SURVIVAL("Survival", "Extends campfire rest, nutrition, and trap intuition.")
}

@JsonClass(generateAdapter = true)
data class SkillProgress(
    val level: Int = 1,
    val xp: Int = 0
)

fun defaultSkillMap(): Map<String, SkillProgress> =
    SurvivalSkill.entries.associate { it.name to SkillProgress(level = 1, xp = 0) }

enum class ChaosMutation(val title: String, val summary: String) {
    THIRD_EYE("Third Eye", "Sense hidden foes & gain +2 Light Radius."),
    CHITIN_SCALES("Chitin Carapace", "Hardened plates grant +5 AC."),
    WARP_STEP("Chaos Blink", "Chaotic velocity grants +8 Speed."),
    FIRE_BLOOD("Demon Ichor", "Grants Fire Resistance and +3 Melee Damage."),
    ARCANE_FOUNTAIN("Mana Fountain", "+14 Max MP and brisk mana flow."),
    VAMPIRIC_FANGS("Crimson Fangs", "Melee strikes drain +3 HP."),
    IRON_STOMACH("Iron Stomach", "+350 Max Food & Resist Poison."),
    CHAOS_HORNS("Jagged Horns", "Goring strikes add +4 Max Melee Damage.")
}

enum class DamageType {
    PHYSICAL, FIRE, FROST, POISON, SHADOW, ARCANE, HOLY
}

enum class BiomeType(val displayName: String) {
    MEADOW("Borderland Meadow"),
    FOREST("Whispering Woods"),
    SWAMP("Misty Fen"),
    WASTELAND("Ashen Wastes"),
    MOUNTAINS("Frostfang Peaks"),
    RUINS("Shattered Ruins"),
    TOWN("Frontier Town")
}

enum class DungeonTheme(val displayName: String, val flavorNote: String) {
    CRYPT("Sunken Crypt", "Chilling drafts carry whispers of restless dead."),
    CAVERN("Cinder Cavern", "Sulfur heat rises from magma-lit fissures."),
    WARREN("Bramble Warren", "Thick webs and fungal spores choke the tunnels."),
    SPIRE("Arcane Vault", "Runic wards hum through fractured obsidian halls."),
    ABYSS("Pit of Angband", "The dread seat of the Dark Overlord awaits below.")
}

enum class VaultType(val displayName: String) {
    PILLARED_TREASURY("Pillared Treasury"),
    DRAGON_LAIR("Dragon Lair"),
    BUBBLE_VAULT("Bubble Vault"),
    CHECKERBOARD("Checkerboard Sanctum"),
    SUNKEN_TOMB("Sunken Chaos Tomb")
}

enum class TileType(val walkable: Boolean, val opaque: Boolean, val glyph: Char, val label: String) {
    FLOOR(true, false, '.', "Stone Floor"),
    WALL(false, true, '#', "Granite Wall"),
    SECRET_DOOR(false, true, '#', "Granite Wall"),
    CLOSED_DOOR(false, true, '+', "Closed Door"),
    OPEN_DOOR(true, false, '\'', "Open Door"),
    STAIRS_DOWN(true, false, '>', "Stairs Down"),
    STAIRS_UP(true, false, '<', "Stairs Up"),
    TREE(true, true, 'T', "Ancient Tree"),
    GRASS(true, false, ',', "Wild Grass"),
    SHALLOW_WATER(true, false, '~', "Shallow Ford"),
    WATER(false, false, '~', "Deep River"),
    LAVA(false, false, '^', "Molten Magma"),
    MOUNTAIN(false, true, '^', "Jagged Peak"),
    ROAD(true, false, ':', "Cobble Road"),
    TOWN_INN(true, false, 'I', "Tavern & Inn"),
    TOWN_SHOP(true, false, 'M', "Merchant Guild"),
    TOWN_HEALER(true, false, 'H', "Temple Healer"),
    TOWN_SAGE(true, false, 'S', "Arcane Sage"),
    SHRINE(true, false, '&', "Ancient Wayshrine"),
    CACHE(true, false, '$', "Hidden Cache"),
    RUBBLE(true, true, '%', "Crumbled Rubble"),
    TRAP_DART(true, false, '^', "Dart Trap"),
    TRAP_PIT(true, false, '^', "Spiked Pit"),
    TRAP_TELEPORT(true, false, '^', "Phase Trap"),
    FOUNTAIN(true, false, '_', "Mystic Fountain"),
    DUNGEON_ENTRANCE(true, false, '>', "Dungeon Gate"),
    // Expanded mining, foraging, survival, and Angband variant tiles
    ORE_COPPER(true, false, '*', "Copper Vein"),
    ORE_IRON(true, false, '*', "Iron Seam"),
    ORE_MITHRIL(true, false, '*', "Mithril Vein"),
    ORE_EBONY(true, false, '*', "Ebony Deposit"),
    ORE_ADAMANTITE(true, false, '*', "Adamantite Lode"),
    ORE_SOUL_SHARD(true, false, '*', "Soul-Crystal Seam"),
    HERB_BUSH(true, false, '"', "Medicinal Herbs"),
    TIMBER_GROVE(true, false, 't', "Seasoned Timber"),
    MUSHROOM_PATCH(true, false, ',', "Luminous Fungi"),
    CAMPFIRE(true, false, '^', "Blazing Campfire"),
    ANVIL_FORGE(true, false, '&', "Blacksmith Anvil"),
    ENCHANT_ALTAR(true, false, '=', "Soul Enchanter"),
    CHAOS_ALTAR(true, false, '&', "Altar of Chaos"),
    VAULT_FLOOR(true, false, '.', "Vault Flagstone")
}

enum class MaterialTier(val displayName: String, val tierRank: Int, val powerMult: Double, val enchantCapacity: Int) {
    NONE("Standard", 0, 1.0, 20),
    COPPER("Copper", 1, 1.05, 25),
    IRON("Iron", 2, 1.15, 35),
    STEEL("Steel", 3, 1.3, 45),
    MITHRIL("Mithril", 4, 1.55, 75),
    EBONY("Ebony", 5, 1.75, 110),
    ADAMANTITE("Adamantite", 6, 2.0, 150)
}

enum class SoulGemTier(val displayName: String, val maxPower: Int, val baseGold: Int) {
    PETTY("Petty Soul Gem", 40, 22),
    LESSER("Lesser Soul Gem", 85, 50),
    COMMON("Common Soul Gem", 150, 95),
    GREATER("Greater Soul Gem", 260, 175),
    GRAND("Grand Soul Gem", 450, 320)
}

enum class EnchantTrigger(val displayName: String) {
    NONE("None"),
    ON_STRIKE("Cast When Strikes"),
    ON_USE("Cast When Used"),
    CONSTANT("Constant Effect")
}

enum class EnchantEffectType(
    val displayName: String,
    val baseCost: Int,
    val summary: String,
    val allowConstant: Boolean = true
) {
    FIRE_BRAND("Fire Brand", 16, "+6-12 fire dmg & ignites foes", allowConstant = false),
    FROST_BRAND("Frost Bite", 16, "+5-10 frost dmg & chills foes", allowConstant = false),
    SOUL_TRAP("Soul Trap", 12, "Binds slain foes into Soul Gems", allowConstant = false),
    VAMPIRIC_DRAIN("Absorb Health", 24, "Drains 5-9 HP from struck foes", allowConstant = false),
    FORTIFY_STR("Fortify Might", 22, "+2 STR & +3 Melee Damage"),
    FORTIFY_INT("Fortify Arcana", 22, "+2 INT & +10 Max MP"),
    FORTIFY_AC("Sanctuary Ward", 18, "+4 Armor Class"),
    WARD_ELEMENTS("Elemental Shield", 28, "Grants Fire & Frost Resistance"),
    SWIFTNESS("Feather Swiftness", 26, "+6 Speed"),
    TELEPATHY("Mystic Sight", 24, "+2 Light Radius & Sense Traps")
}

enum class ItemCategory {
    WEAPON, BOW, ARMOR, SHIELD, HELM, BOOTS, RING, AMULET, LIGHT,
    POTION, SCROLL, WAND, FOOD,
    PICKAXE, ORE, INGOT, HERB, TIMBER, SOUL_GEM
}

enum class ItemRarity(val displayName: String, val multiplier: Double) {
    COMMON("Common", 1.0),
    UNCOMMON("Uncommon", 1.25),
    RARE("Rare", 1.6),
    EPIC("Epic", 2.1),
    MYTHIC("Mythic Artifact", 2.8)
}

enum class EquipSlot {
    WEAPON, BOW, ARMOR, SHIELD, HELM, BOOTS, RING, AMULET, LIGHT
}

enum class ItemEffect {
    NONE,
    HEAL_MINOR,
    HEAL_MAJOR,
    RESTORE_MANA,
    HASTE,
    BERSERK,
    RESIST_ALL,
    CURE_POISON,
    SCROLL_IDENTIFY,
    SCROLL_TELEPORT,
    SCROLL_MAPPING,
    SCROLL_RECALL,
    SCROLL_FIREBALL,
    WAND_BOLT,
    WAND_FROST,
    WAND_TELEPORT_MONSTER,
    RATION,
    TRAP_SOUL,
    COOKED_MEAL,
    CRAFTED_ELIXIR,
    REPAIR_KIT,
    CUSTOM_ENCHANT_USE
}

@JsonClass(generateAdapter = true)
data class Item(
    val id: String,
    val templateKey: String,
    val name: String,
    val flavorName: String = "",
    val category: ItemCategory,
    val rarity: ItemRarity = ItemRarity.COMMON,
    val equipSlot: EquipSlot? = null,
    val minDmg: Int = 0,
    val maxDmg: Int = 0,
    val hitBonus: Int = 0,
    val acBonus: Int = 0,
    val statBonus: StatBlock = StatBlock(0, 0, 0, 0, 0, 0),
    val speedBonus: Int = 0,
    val lightRadius: Int = 0,
    val resistFire: Boolean = false,
    val resistFrost: Boolean = false,
    val resistPoison: Boolean = false,
    val resistShadow: Boolean = false,
    val slayTag: String = "",
    val effect: ItemEffect = ItemEffect.NONE,
    val charges: Int = 0,
    val maxCharges: Int = 0,
    val quantity: Int = 1,
    val identified: Boolean = true,
    val valueGold: Int = 10,
    val lore: String = "",
    val posX: Int = -1,
    val posY: Int = -1,
    // Morrowind & Crafting extensions
    val material: MaterialTier = MaterialTier.NONE,
    val soulGemTier: SoulGemTier? = null,
    val trappedSoulName: String = "",
    val trappedSoulPower: Int = 0,
    val enchantTrigger: EnchantTrigger = EnchantTrigger.NONE,
    val enchantEffects: List<EnchantEffectType> = emptyList(),
    val enchantMagnitude: Int = 0,
    val enchantCharge: Int = 0,
    val enchantMaxCharge: Int = 0,
    val isCustomCrafted: Boolean = false
)

enum class MonsterMutation(val prefix: String, val hpMult: Double, val dmgMult: Double, val speedDelta: Int) {
    NONE("", 1.0, 1.0, 0),
    FRENZIED("Frenzied", 1.0, 1.3, 10),
    VENOMOUS("Venomous", 1.1, 1.15, 0),
    SHADOW_CLOAKED("Shadow-Cloaked", 1.05, 1.2, 8),
    ARCANE("Arcane", 1.15, 1.2, 5),
    ARMORED("Iron-Scaled", 1.35, 1.05, -5),
    ELDER("Elder", 1.5, 1.35, 5),
    CHAOS_TOUCHED("Chaos-Touched", 1.3, 1.25, 8)
}

enum class MonsterAbility {
    NONE,
    FIRE_BREATH,
    FROST_BOLT,
    POISON_SPIT,
    SHADOW_BOLT,
    BLINK,
    REGENERATE,
    STEAL_GOLD,
    CHAOS_BLAST
}

@JsonClass(generateAdapter = true)
data class Monster(
    val id: String,
    val name: String,
    val glyph: String,
    val colorHex: Long,
    val level: Int,
    val maxHp: Int,
    val hp: Int,
    val ac: Int,
    val speed: Int,
    val energy: Int = 0,
    val minDmg: Int,
    val maxDmg: Int,
    val xpValue: Int,
    val posX: Int,
    val posY: Int,
    val isUnique: Boolean = false,
    val isBoss: Boolean = false,
    val isOverlord: Boolean = false,
    val mutation: MonsterMutation = MonsterMutation.NONE,
    val ability: MonsterAbility = MonsterAbility.NONE,
    val tags: List<String> = emptyList(),
    val alert: Boolean = false,
    val poisonTurns: Int = 0,
    val stunTurns: Int = 0,
    val soulTrapTurns: Int = 0,
    val soulPower: Int = 25
)

@JsonClass(generateAdapter = true)
data class Player(
    val name: String,
    val race: Race,
    val heroClass: HeroClass,
    val trait: BirthTrait,
    val stats: StatBlock,
    val level: Int = 1,
    val xp: Int = 0,
    val nextLevelXp: Int = 40,
    val maxHp: Int,
    val hp: Int,
    val maxMp: Int,
    val mp: Int,
    val gold: Int = 80,
    val food: Int = 1000,
    val maxFood: Int = 1000,
    val thirst: Int = 1000,
    val maxThirst: Int = 1000,
    val fatigue: Int = 1000,
    val maxFatigue: Int = 1000,
    val posX: Int,
    val posY: Int,
    val energy: Int = 100,
    val kills: Int = 0,
    val poisonTurns: Int = 0,
    val hasteTurns: Int = 0,
    val shieldTurns: Int = 0,
    val resistTurns: Int = 0,
    val soulTrapCastTurns: Int = 0,
    val recallLevelId: String = "wilderness",
    val recallX: Int = 0,
    val recallY: Int = 0,
    val mutations: List<ChaosMutation> = emptyList(),
    val skills: Map<String, SkillProgress> = defaultSkillMap(),
    val inventory: List<Item> = emptyList(),
    val equipment: Map<String, Item> = emptyMap()
) {
    fun skillLevel(skill: SurvivalSkill): Int = skills[skill.name]?.level ?: 1
}

@JsonClass(generateAdapter = true)
data class DungeonDefinition(
    val id: String,
    val name: String,
    val theme: DungeonTheme,
    val maxDepth: Int,
    val dangerTier: Int,
    val worldX: Int,
    val worldY: Int,
    val bossName: String,
    val bossDefeated: Boolean = false,
    val discovered: Boolean = false,
    val isFinalPit: Boolean = false,
    val isInfiniteAbyss: Boolean = false
)

@JsonClass(generateAdapter = true)
data class ChunkDelta(
    val chunkKey: String,
    val modifiedTiles: Map<String, TileType> = emptyMap(),
    val usedFeatures: Set<String> = emptySet(),
    val clearedMonsters: Set<String> = emptySet(),
    val pickedLootKeys: Set<String> = emptySet(),
    val droppedItems: List<Item> = emptyList(),
    val exploredHex: String = ""
)

@JsonClass(generateAdapter = true)
data class LevelMap(
    val levelId: String,
    val title: String,
    val depth: Int,
    val width: Int,
    val height: Int,
    val isWilderness: Boolean,
    val dungeonId: String? = null,
    val originX: Int = 0,
    val originY: Int = 0,
    val feeling: String = "",
    val tileData: String,
    val biomeData: String,
    val exploredData: String,
    val visibleData: String,
    val stairsUpX: Int = -1,
    val stairsUpY: Int = -1,
    val stairsDownX: Int = -1,
    val stairsDownY: Int = -1,
    val monsters: List<Monster> = emptyList(),
    val groundItems: List<Item> = emptyList(),
    val usedFeatures: Set<String> = emptySet(),
    val revealedTraps: Set<String> = emptySet(),
    val entranceMapping: Map<String, String> = emptyMap()
) {
    fun localX(x: Int): Int = x - originX
    fun localY(y: Int): Int = y - originY

    fun index(x: Int, y: Int): Int = (y - originY) * width + (x - originX)

    fun inBounds(x: Int, y: Int): Boolean =
        x >= originX && x < originX + width && y >= originY && y < originY + height

    fun tileAt(x: Int, y: Int): TileType {
        if (!inBounds(x, y)) return TileType.WALL
        val ord = tileData[index(x, y)].code - 'A'.code
        return TileType.entries.getOrElse(ord) { TileType.WALL }
    }

    fun biomeAt(x: Int, y: Int): BiomeType {
        if (!inBounds(x, y)) return BiomeType.MOUNTAINS
        val ord = biomeData[index(x, y)].code - 'A'.code
        return BiomeType.entries.getOrElse(ord) { BiomeType.MEADOW }
    }

    fun isExplored(x: Int, y: Int): Boolean =
        inBounds(x, y) && exploredData[index(x, y)] == '1'

    fun isVisible(x: Int, y: Int): Boolean =
        inBounds(x, y) && visibleData[index(x, y)] == '1'

    fun withTile(x: Int, y: Int, tile: TileType): LevelMap {
        if (!inBounds(x, y)) return this
        val chars = tileData.toCharArray()
        chars[index(x, y)] = ('A'.code + tile.ordinal).toChar()
        return copy(tileData = String(chars))
    }
}

enum class LogCategory {
    COMBAT, LOOT, LORE, DANGER, LEVEL_UP, SYSTEM
}

@JsonClass(generateAdapter = true)
data class LogEntry(
    val turn: Int,
    val text: String,
    val category: LogCategory
)

@JsonClass(generateAdapter = true)
data class TownItemListing(
    val item: Item,
    val price: Int
)

@JsonClass(generateAdapter = true)
data class GameState(
    val worldSeed: Long,
    val seedLabel: String,
    val townName: String,
    val sandbox: SandboxConfig = SandboxConfig(),
    val turnCount: Int = 1,
    val player: Player,
    val currentLevelId: String = "wilderness",
    val centerChunkX: Int = 0,
    val centerChunkY: Int = 0,
    val maxDepthReached: Int = 0,
    val levels: Map<String, LevelMap>,
    val chunkDeltas: Map<String, ChunkDelta> = emptyMap(),
    val dungeons: List<DungeonDefinition>,
    val flavorMap: Map<String, String>,
    val identifiedKeys: Set<String> = emptySet(),
    val townStock: List<TownItemListing> = emptyList(),
    val townRestockedTurn: Int = 1,
    val logs: List<LogEntry> = emptyList(),
    val artifactsFound: List<String> = emptyList(),
    val gameOver: Boolean = false,
    val victory: Boolean = false,
    val deathCause: String = "",
    val score: Long = 0L
) {
    val currentLevel: LevelMap
        get() = levels[currentLevelId] ?: levels.values.first()
}
