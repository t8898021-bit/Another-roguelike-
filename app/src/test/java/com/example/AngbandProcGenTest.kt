package com.example

import com.example.game.engine.CombatResolver
import com.example.game.engine.GameEngine
import com.example.game.engine.Pathfinder
import com.example.game.engine.SurvivalCraftingEngine
import com.example.game.model.ChaosMutation
import com.example.game.model.EnchantEffectType
import com.example.game.model.EnchantTrigger
import com.example.game.model.EquipSlot
import com.example.game.model.HeroClass
import com.example.game.model.Item
import com.example.game.model.ItemCategory
import com.example.game.model.MaterialTier
import com.example.game.model.Race
import com.example.game.model.SandboxConfig
import com.example.game.model.SeededRng
import com.example.game.model.SoulGemTier
import com.example.game.model.StatBlock
import com.example.game.model.SurvivalSkill
import com.example.game.model.TileType
import com.example.game.procgen.DungeonGenerator
import com.example.game.procgen.FlavorGenerator
import com.example.game.procgen.LootGenerator
import com.example.game.procgen.WorldChunkStreamer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AngbandProcGenTest {

    @Test
    fun `new game generates deterministic chunked wilderness and pit of angband`() {
        val trait = FlavorGenerator.birthTraits.first()
        val stats = StatBlock(14, 12, 12, 14, 14, 10)
        val stateA = GameEngine.createNewGame("Beren", Race.HUMAN, HeroClass.RANGER, trait, stats, "ANGBAND-101")
        val stateB = GameEngine.createNewGame("Beren", Race.HUMAN, HeroClass.RANGER, trait, stats, "ANGBAND-101")
        val stateC = GameEngine.createNewGame("Beren", Race.HUMAN, HeroClass.RANGER, trait, stats, "MORGOTH-999")

        assertEquals(WorldChunkStreamer.WINDOW_TILES, stateA.currentLevel.width)
        assertEquals(WorldChunkStreamer.WINDOW_TILES, stateA.currentLevel.height)
        assertEquals(WorldChunkStreamer.TOWN_X, stateA.player.posX)
        assertEquals(stateA.townName, stateB.townName)
        assertEquals(stateA.dungeons.map { it.name }, stateB.dungeons.map { it.name })
        assertNotEquals(stateA.dungeons.map { it.name }, stateC.dungeons.map { it.name })
        assertTrue(stateA.dungeons.isNotEmpty())
        assertTrue(stateA.currentLevel.monsters.isNotEmpty())
    }

    @Test
    fun `crossing chunk boundary streams seamless chunks and rehydrates cleanly`() {
        val trait = FlavorGenerator.birthTraits.first()
        val stats = StatBlock(14, 12, 12, 14, 14, 10)
        val state = GameEngine.createNewGame("Elwing", Race.KLACKON, HeroClass.ROGUE, trait, stats, "CHUNK-99")

        val shifted = GameEngine.fastTravelWilderness(state, WorldChunkStreamer.CHUNK_SIZE + 8, 12, "East Wilds")
        assertEquals(1, shifted.centerChunkX)
        assertEquals(0, shifted.centerChunkY)
        assertTrue(shifted.currentLevel.inBounds(WorldChunkStreamer.CHUNK_SIZE + 8, 12))

        // Simulate Firestore compaction + rehydration
        val compacted = shifted.copy(
            levels = shifted.levels + (
                "wilderness" to shifted.currentLevel.copy(
                    tileData = "",
                    biomeData = "",
                    exploredData = "",
                    visibleData = ""
                )
            )
        )
        val rehydrated = GameEngine.rehydrateWildernessIfNeeded(compacted)
        assertTrue(rehydrated.currentLevel.tileData.isNotEmpty())
        assertEquals(1, rehydrated.centerChunkX)
    }

    @Test
    fun `dungeon level has connected stairs, boss on maxDepth, and endless stairs deeper`() {
        val trait = FlavorGenerator.birthTraits.first()
        val stats = StatBlock(16, 10, 10, 14, 15, 10)
        val state = GameEngine.createNewGame("Turin", Race.HALF_TITAN, HeroClass.WARRIOR, trait, stats, "KHAZAD-777")
        val dungeon = state.dungeons.first()

        val floor1 = DungeonGenerator.generateLevel(dungeon, 1, state.worldSeed, state.flavorMap, state.sandbox)
        assertEquals(TileType.STAIRS_UP, floor1.tileAt(floor1.stairsUpX, floor1.stairsUpY))
        assertEquals(TileType.STAIRS_DOWN, floor1.tileAt(floor1.stairsDownX, floor1.stairsDownY))
        val pathStep = Pathfinder.nextStepToward(
            floor1,
            floor1.stairsUpX,
            floor1.stairsUpY,
            floor1.stairsDownX,
            floor1.stairsDownY,
            requireExplored = false,
            maxVisited = 3000
        )
        assertNotNull("Stairs up and down must be connected", pathStep)

        val bossFloor = DungeonGenerator.generateLevel(dungeon, dungeon.maxDepth, state.worldSeed, state.flavorMap, state.sandbox)
        assertTrue("Max depth floor should spawn dungeon boss", bossFloor.monsters.any { it.isBoss })

        val endlessFloor = DungeonGenerator.generateLevel(dungeon, dungeon.maxDepth + 2, state.worldSeed, state.flavorMap, state.sandbox)
        assertEquals(TileType.STAIRS_DOWN, endlessFloor.tileAt(endlessFloor.stairsDownX, endlessFloor.stairsDownY))

        val abyssalMilestone = if (dungeon.maxDepth < 10) 10 else 20
        val wardenFloor = DungeonGenerator.generateLevel(dungeon, abyssalMilestone, state.worldSeed, state.flavorMap, state.sandbox)
        assertTrue("Endless milestone floor $abyssalMilestone should spawn Abyssal Warden", wardenFloor.monsters.any { it.isBoss })
    }

    @Test
    fun `mining smelting forging and morrowind soul enchanting work end to end`() {
        val trait = FlavorGenerator.birthTraits.first()
        val stats = StatBlock(14, 18, 12, 14, 14, 12)
        val rng = SeededRng(1234L)
        var state = GameEngine.createNewGame("Nerevar", Race.SPECTRE, HeroClass.MAGE, trait, stats, "MORROWIND-3E")

        // Give player iron ore, timber, and a filled Greater Soul Gem
        val ore = LootGenerator.materialItem("ore_iron", "Iron Ore", ItemCategory.ORE, MaterialTier.IRON, 4, 18)
        val timber = LootGenerator.materialItem("mat_timber", "Dry Campfire Timber", ItemCategory.TIMBER, MaterialTier.NONE, 2, 6)
        val filledGem = LootGenerator.emptySoulGem(SoulGemTier.GREATER).copy(
            name = "Greater Soul Gem [Dread Lich]",
            trappedSoulName = "Dread Lich",
            trappedSoulPower = 240,
            identified = true
        )
        state = state.copy(
            player = state.player.copy(
                inventory = state.player.inventory + listOf(ore, timber, filledGem),
                skills = state.player.skills + (SurvivalSkill.ENCHANTING.name to com.example.game.model.SkillProgress(level = 9, xp = 0))
            )
        )

        // Smelt 4 Iron Ore -> 2 Iron Ingots, then forge Iron Broadblade
        state = SurvivalCraftingEngine.craftRecipe(state, "smelt_iron", rng)
        state = SurvivalCraftingEngine.craftRecipe(state, "smelt_iron", rng)
        state = SurvivalCraftingEngine.craftRecipe(state, "forge_iron_blade", rng)
        val forged = state.player.inventory.firstOrNull { it.templateKey == "craft_iron_blade" }
        assertNotNull("Forged Iron Broadblade should appear in pack", forged)

        // Enchant with On-Strike Fire Brand
        val (enchantedState, boundItem) = SurvivalCraftingEngine.enchantCustomItem(
            state = state,
            targetItemId = forged!!.id,
            soulGemId = filledGem.id,
            trigger = EnchantTrigger.ON_STRIKE,
            effects = listOf(EnchantEffectType.FIRE_BRAND),
            customName = "Trueflame",
            rng = SeededRng(999L)
        )
        assertNotNull("Morrowind enchanting should succeed at high skill", boundItem)
        assertEquals("Trueflame", boundItem!!.name)
        assertEquals(EnchantTrigger.ON_STRIKE, boundItem.enchantTrigger)
        assertTrue(boundItem.enchantMaxCharge > 0)

        // Check Adventure Mode non-permadeath revive
        val adventureState = enchantedState.copy(sandbox = SandboxConfig(permadeathEnabled = false), gameOver = true, deathCause = "Slain")
        val revived = GameEngine.reviveInTown(adventureState)
        assertFalse(revived.gameOver)
        assertEquals("wilderness", revived.currentLevelId)
        assertEquals(WorldChunkStreamer.TOWN_X, revived.player.posX)

        // Check Chaos Mutation application
        val mutated = SurvivalCraftingEngine.grantRandomMutation(revived, rng, "Chaos Altar")
        assertTrue(mutated.player.mutations.isNotEmpty())
        assertTrue(ChaosMutation.entries.contains(mutated.player.mutations.first()))
    }

    @Test
    fun `movement and wait advance turn count and fov`() {
        val trait = FlavorGenerator.birthTraits.first()
        val stats = StatBlock(14, 14, 12, 14, 14, 12)
        val initial = GameEngine.createNewGame("Elrond", Race.HIGH_ELF, HeroClass.MAGE, trait, stats, "GONDOLIN-42")
        val rng = SeededRng(42L)

        val afterWait = GameEngine.waitTurn(initial, rng)
        assertEquals(2, afterWait.turnCount)

        val afterMove = GameEngine.moveOrAttack(afterWait, 0, 1, rng)
        assertEquals(3, afterMove.turnCount)
        assertTrue(afterMove.currentLevel.isVisible(afterMove.player.posX, afterMove.player.posY))
    }

    @Test
    fun `modular gameplay presets and individual toggles customize starter kit skills and world bounds`() {
        val trait = FlavorGenerator.birthTraits.first()
        val stats = StatBlock(15, 13, 12, 14, 14, 10)
        val classic = SandboxConfig.fromPreset(com.example.game.model.GameplayPreset.CLASSIC_ANGBAND)
        assertFalse(classic.miningSmithingEnabled)
        assertFalse(classic.foragingCampcraftEnabled)
        assertFalse(classic.soulEnchantingEnabled)
        assertFalse(classic.chaosMutationsEnabled)
        assertFalse(classic.infiniteScalingEnabled)
        assertTrue(classic.specialVaultsEnabled)
        assertTrue(classic.permadeathEnabled)

        val state = GameEngine.createNewGame("Fingolfin", Race.HIGH_ELF, HeroClass.MAGE, trait, stats, "CLASSIC-1", classic)
        assertTrue(state.player.inventory.none { it.category == ItemCategory.PICKAXE })
        assertTrue(state.player.inventory.none { it.category == ItemCategory.SOUL_GEM })
        assertTrue(SurvivalCraftingEngine.recipesFor(classic).isEmpty())

        val mageSkills = com.example.game.engine.TownAndSkillsEngine.skillsFor(HeroClass.MAGE, classic)
        assertEquals("Runic Ward", mageSkills[2].name)

        // Bounded world chunks should clamp at most 1 chunk from origin when infiniteScalingEnabled == false
        val clamped = GameEngine.fastTravelWilderness(state, WorldChunkStreamer.CHUNK_SIZE * 3, 12, "Edge")
        assertTrue(clamped.centerChunkX <= 1)
    }

    @Test
    fun `offline town sage generates tactical replies prophecy and custom gear lore`() {
        val trait = FlavorGenerator.birthTraits.first()
        val stats = StatBlock(14, 16, 12, 14, 14, 10)
        val state = GameEngine.createNewGame("Feanor", Race.HIGH_ELF, HeroClass.MAGE, trait, stats, "SILMARIL-1")

        val oracleVm = com.example.ui.OracleViewModel()
        oracleVm.askOracle("bosses", state)
        assertEquals(2, oracleVm.messages.value.size)
        assertTrue(oracleVm.messages.value.last().text.contains("SAGE TACTICAL BRIEFING"))

        oracleVm.divineProphecy(state)
        assertTrue(oracleVm.prophecyUiState.value is com.example.ui.ProphecyUiState.Success)

        val forgedBlade = Item(
            id = "test_blade",
            templateKey = "craft_mithril_blade",
            name = "Mithril Runeblade",
            flavorName = "Gleaming Blade",
            category = ItemCategory.WEAPON,
            equipSlot = EquipSlot.WEAPON,
            material = MaterialTier.MITHRIL,
            minDmg = 8,
            maxDmg = 16,
            isCustomCrafted = true
        )
        var capturedTitle = ""
        var capturedLore = ""
        oracleVm.generateCustomGearLore(forgedBlade, state) { t, l ->
            capturedTitle = t
            capturedLore = l
        }
        assertTrue(capturedTitle.isNotBlank())
        assertTrue(capturedLore.contains(state.townName))
    }
}

