package com.example.game.procgen

import com.example.game.model.BirthTrait
import com.example.game.model.DungeonTheme
import com.example.game.model.HeroClass
import com.example.game.model.Race
import com.example.game.model.SeededRng
import com.example.game.model.StatBlock

object FlavorGenerator {

    private val heroPrefixes = listOf(
        "Ald", "Beren", "Cael", "Dor", "El", "Fing", "Gal", "Hal",
        "Isil", "Kael", "Lor", "Maed", "Nol", "Or", "Rath", "Sil", "Thar", "Vor"
    )
    private val heroSuffixes = listOf(
        "ric", "ion", "orn", "wen", "mir", "grim", "dor", "eth",
        "ias", "vain", "bold", "oth", "wyn", "ard", "helm", "thorn"
    )

    private val townPrefixes = listOf(
        "Oak", "Iron", "Briar", "Torch", "Amber", "Raven", "Stone", "Silver", "Mist", "Thorn"
    )
    private val townSuffixes = listOf(
        "haven", "ford", "watch", "hold", "hearth", "gate", "hollow", "stead", "crest"
    )

    private val potionColors = listOf(
        "Crimson", "Emerald", "Amber", "Azure", "Violet", "Silvery",
        "Obsidian", "Murky Ochre", "Bubbling Ruby", "Phosphorescent",
        "Smoky Ash", "Golden", "Teal", "Sepia", "Frost-Blue"
    )

    private val scrollSyllables = listOf(
        "XYZZY", "VEX", "KHAZ", "MOR", "VAL", "THOR", "AEN", "ZUL",
        "DRAK", "NUL", "SOL", "YRG", "ORN", "FEAN", "GOND", "ELEN"
    )

    private val wandMaterials = listOf(
        "Ashwood", "Obsidian", "Runed Brass", "Ivory", "Ebony", "Silver-Inlaid", "Rowan", "Quartz"
    )

    private val ringStones = listOf(
        "Garnet", "Moonstone", "Onyx", "Jade", "Sapphire", "Bloodstone", "Opal", "Topaz"
    )

    val birthTraits = listOf(
        BirthTrait(
            id = "night_eyed",
            name = "Cat-Eyed",
            description = "Keen darkvision (+1 Light Radius, +2 Speed).",
            lightBonus = 1,
            speedBonus = 2
        ),
        BirthTrait(
            id = "iron_blooded",
            name = "Iron-Blooded",
            description = "Stout constitution forged in harsh winters (+10 HP, +1 AC).",
            hpBonus = 10,
            acBonus = 1
        ),
        BirthTrait(
            id = "arcane_spark",
            name = "Star-Touched",
            description = "Born beneath a comet's arc (+8 MP, +1 Light Radius).",
            mpBonus = 8,
            lightBonus = 1
        ),
        BirthTrait(
            id = "guild_heir",
            name = "Guild Heir",
            description = "Carries a modest purse from a ruined caravan (+90 Gold).",
            goldBonus = 90
        ),
        BirthTrait(
            id = "swift_step",
            name = "Wind-Footed",
            description = "Light on gravel and forest moss (+5 Speed).",
            speedBonus = 5
        ),
        BirthTrait(
            id = "bastion_born",
            name = "Bastion-Born",
            description = "Raised on frontier ramparts (+5 HP, +2 AC).",
            hpBonus = 5,
            acBonus = 2
        )
    )

    fun randomHeroName(rng: SeededRng): String =
        "${rng.pick(heroPrefixes)}${rng.pick(heroSuffixes)}"

    fun rollStats(race: Race, heroClass: HeroClass, rng: SeededRng): StatBlock {
        fun rollStat(mod: Int): Int {
            val rolls = listOf(rng.nextInt(1, 6), rng.nextInt(1, 6), rng.nextInt(1, 6), rng.nextInt(1, 6))
                .sortedDescending().take(3).sum()
            return (rolls + mod).coerceIn(6, 20)
        }
        return StatBlock(
            str = rollStat(race.strMod + heroClass.strMod),
            intel = rollStat(race.intMod + heroClass.intMod),
            wis = rollStat(race.wisMod + heroClass.wisMod),
            dex = rollStat(race.dexMod + heroClass.dexMod),
            con = rollStat(race.conMod + heroClass.conMod),
            chr = rollStat(race.chrMod)
        )
    }

    fun generateTownName(rng: SeededRng): String =
        "${rng.pick(townPrefixes)}${rng.pick(townSuffixes)}"

    fun generateDungeonName(theme: DungeonTheme, rng: SeededRng): String {
        val adj = when (theme) {
            DungeonTheme.CRYPT -> listOf("Sunken", "Wailing", "Ossuary", "Forgotten", "Dread")
            DungeonTheme.CAVERN -> listOf("Cindermaw", "Molten", "Smoldering", "Brimstone", "Scorched")
            DungeonTheme.WARREN -> listOf("Brambleheart", "Spore-Choked", "Tangled", "Venomous", "Deep")
            DungeonTheme.SPIRE -> listOf("Shattered", "Starfall", "Runebound", "Obsidian", "Astral")
            DungeonTheme.ABYSS -> listOf("Pit of", "Throne of", "Maw of", "Abyss of")
        }
        val noun = when (theme) {
            DungeonTheme.CRYPT -> listOf("Vaults", "Catacombs", "Barrows", "Tombs")
            DungeonTheme.CAVERN -> listOf("Chasm", "Hollows", "Caverns", "Caldera")
            DungeonTheme.WARREN -> listOf("Warren", "Labyrinth", "Dens", "Burrows")
            DungeonTheme.SPIRE -> listOf("Sanctum", "Vaults", "Citadel", "Halls")
            DungeonTheme.ABYSS -> listOf("Angband", "Thangorodrim", "Iron Hell")
        }
        val suffix = listOf("of Morgul", "of Shadow", "of Old", "of Sorrows", "of Ash", "of the First Age")
        return if (theme == DungeonTheme.ABYSS) {
            "${rng.pick(adj)} ${rng.pick(noun)}"
        } else if (rng.nextBoolean(0.6)) {
            "${rng.pick(adj)} ${rng.pick(noun)} ${rng.pick(suffix)}"
        } else {
            "The ${rng.pick(adj)} ${rng.pick(noun)}"
        }
    }

    fun generateBossName(theme: DungeonTheme, isOverlord: Boolean, rng: SeededRng): String {
        if (isOverlord) {
            val lords = listOf("Morgaroth", "Carcharoth", "Gothmog", "Valkarion", "Drakgorath")
            val titles = listOf("Lord of the Iron Abyss", "Scourge of Angband", "the Undying Flame")
            return "${rng.pick(lords)}, ${rng.pick(titles)}"
        }
        val names = listOf("Azog", "Ugluk", "Shelob-Kin", "Draugluin", "Khamul", "Bolg", "Vornak", "Malakor", "Thuringwethil")
        val epithets = when (theme) {
            DungeonTheme.CRYPT -> listOf("the Pale Lich", "Barrow-Wight", "Grave-Lord")
            DungeonTheme.CAVERN -> listOf("the Flame-Belcher", "Magma-Wyrm", "Ash-Tyrant")
            DungeonTheme.WARREN -> listOf("the Brood-Queen", "Venom-Fang", "Spore-Fiend")
            DungeonTheme.SPIRE -> listOf("the Fallen Archmage", "Runebreaker", "Void-Seer")
            DungeonTheme.ABYSS -> listOf("Captain of the Pit", "the Dread Balrog")
        }
        return "${rng.pick(names)} ${rng.pick(epithets)}"
    }

    fun generateFlavorMap(
        potionKeys: List<String>,
        scrollKeys: List<String>,
        wandKeys: List<String>,
        ringKeys: List<String>,
        rng: SeededRng
    ): Map<String, String> {
        val map = mutableMapOf<String, String>()
        val colors = rng.shuffled(potionColors)
        potionKeys.forEachIndexed { idx, key ->
            val col = colors[idx % colors.size]
            map[key] = "$col Potion"
        }
        scrollKeys.forEach { key ->
            val syl1 = rng.pick(scrollSyllables)
            val syl2 = rng.pick(scrollSyllables)
            map[key] = "Scroll titled '$syl1 $syl2'"
        }
        val materials = rng.shuffled(wandMaterials)
        wandKeys.forEachIndexed { idx, key ->
            map[key] = "${materials[idx % materials.size]} Wand"
        }
        val stones = rng.shuffled(ringStones)
        ringKeys.forEachIndexed { idx, key ->
            map[key] = "${stones[idx % stones.size]} Ring"
        }
        return map
    }

    fun generateArtifactTitle(baseName: String, rng: SeededRng): Pair<String, String> {
        val proper = listOf(
            "Glamdring", "Orcrist", "Ringil", "Anduril", "Aeglos", "Grond",
            "Narsil", "Gurthang", "Belthronding", "Barahir", "Narya", "Vilya",
            "Mithril-Crest", "Dawnforge", "Starlight", "Shadowbane"
        )
        val epithets = listOf(
            "Bane of Shadows", "the Star-Forged", "of Gondolin", "of the Elder Days",
            "Flame of the West", "the Undying", "Warden of the Wilds", "Dragon-Biter"
        )
        val loreLines = listOf(
            "Forged in secret mountain forges before the sun first rose.",
            "Runes along its edge flare pale cyan whenever evil draws near.",
            "Said to have been carried by a fallen ranger of the northern wastes.",
            "Hums softly with ancient wards that turn dragon-fire aside."
        )
        val name = "${rng.pick(proper)}, $baseName ${rng.pick(epithets)}"
        return name to rng.pick(loreLines)
    }
}
