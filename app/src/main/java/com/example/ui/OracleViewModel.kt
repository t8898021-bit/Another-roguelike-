package com.example.ui

import androidx.lifecycle.ViewModel
import com.example.game.engine.CombatResolver
import com.example.game.model.GameState
import com.example.game.model.Item
import com.example.game.model.ItemCategory
import com.example.game.model.SeededRng
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class OracleMessage(
    val id: Long,
    val isUser: Boolean,
    val text: String
)

sealed interface OracleUiState {
    data object Idle : OracleUiState
    data object Loading : OracleUiState
    data class Streaming(val text: String) : OracleUiState
    data class Success(val text: String) : OracleUiState
    data class Error(val message: String) : OracleUiState
}

data class ProceduralProphecy(
    val questTitle: String,
    val omenSummary: String,
    val recommendedDepth: Int,
    val tacticalTip: String,
    val blessingFlavor: String
)

sealed interface ProphecyUiState {
    data object Idle : ProphecyUiState
    data object Loading : ProphecyUiState
    data class Success(val prophecy: ProceduralProphecy) : ProphecyUiState
    data class Error(val message: String) : ProphecyUiState
}

sealed interface CraftLoreUiState {
    data object Idle : CraftLoreUiState
    data class Loading(val itemId: String) : CraftLoreUiState
    data class Success(val itemId: String, val title: String, val lore: String) : CraftLoreUiState
}

/**
 * 100% offline Procedural Town Sage & Lorekeeper.
 * Evaluates live GameState telemetry, active modular features, visible threats,
 * and deterministic run seeds entirely on-device with zero network dependencies.
 */
class OracleViewModel : ViewModel() {

    private val _oracleUiState = MutableStateFlow<OracleUiState>(OracleUiState.Idle)
    val oracleUiState: StateFlow<OracleUiState> = _oracleUiState.asStateFlow()

    private val _prophecyUiState = MutableStateFlow<ProphecyUiState>(ProphecyUiState.Idle)
    val prophecyUiState: StateFlow<ProphecyUiState> = _prophecyUiState.asStateFlow()

    private val _craftLoreUiState = MutableStateFlow<CraftLoreUiState>(CraftLoreUiState.Idle)
    val craftLoreUiState: StateFlow<CraftLoreUiState> = _craftLoreUiState.asStateFlow()

    private val _messages = MutableStateFlow<List<OracleMessage>>(emptyList())
    val messages: StateFlow<List<OracleMessage>> = _messages.asStateFlow()

    private var activeRunKey: String? = null
    private var nextMessageId = 1L

    fun syncRunContext(state: GameState) {
        val key = "${state.worldSeed}:${state.player.name}"
        if (activeRunKey != key) {
            activeRunKey = key
            clearSession()
        }
    }

    fun clearSession() {
        _messages.value = emptyList()
        _oracleUiState.value = OracleUiState.Idle
        _prophecyUiState.value = ProphecyUiState.Idle
        _craftLoreUiState.value = CraftLoreUiState.Idle
    }

    fun askOracle(userVisiblePrompt: String, state: GameState) {
        val trimmed = userVisiblePrompt.trim()
        if (trimmed.isEmpty()) return
        syncRunContext(state)

        val userMsg = OracleMessage(id = nextMessageId++, isUser = true, text = trimmed)
        val replyText = composeOfflineSageReply(trimmed, state)
        val sageMsg = OracleMessage(id = nextMessageId++, isUser = false, text = replyText)

        _messages.value = _messages.value + userMsg + sageMsg
        _oracleUiState.value = OracleUiState.Success(replyText)
    }

    fun divineProphecy(state: GameState) {
        syncRunContext(state)
        val rng = SeededRng(state.worldSeed xor (state.turnCount.toLong() * 31337L) xor state.player.level.toLong())

        val targetDungeon = state.dungeons
            .filter { !it.bossDefeated }
            .minByOrNull { kotlin.math.abs(it.dangerTier - (state.player.level + 1)) }
            ?: state.dungeons.firstOrNull()

        val recDepth = ((state.maxDepthReached + 1).coerceAtLeast(targetDungeon?.dangerTier ?: 1)).coerceIn(1, 15)
        val bossName = targetDungeon?.bossName ?: "The Abyssal Sovereign"
        val dungeonName = targetDungeon?.name ?: "the Deep Wilds"

        val titles = listOf(
            "Omen of $dungeonName",
            "Reckoning of $bossName",
            "Bounty Upon Depth $recDepth",
            "Glyph-Seal of ${state.townName}"
        )
        val omenLead = when {
            state.player.hp * 100 / state.player.maxHp.coerceAtLeast(1) < 45 ->
                "Thy vitality flickers low at ${state.player.hp}/${state.player.maxHp} HP; seek hearth or healer before descending."
            targetDungeon != null ->
                "Deep beneath $dungeonName, $bossName marshals minions around Depth $recDepth."
            else ->
                "New horrors stir beyond Depth $recDepth as the uncharted labyrinth deepens."
        }

        val tip = buildList {
            if (state.sandbox.soulEnchantingEnabled && state.player.inventory.none { it.trappedSoulPower > 0 }) {
                add("Cast Soul Trap before slaying elites to charge empty Soul Gems.")
            }
            if (state.sandbox.miningSmithingEnabled) {
                add("Mine Mithril and Ebony seams (*) to raise Forged Enchant Capacity.")
            }
            if (state.sandbox.foragingCampcraftEnabled && state.sandbox.survivalNeedsEnabled) {
                add("Gather Timber (t) and Herbs (\") to pitch Campfires and brew Trail Stew.")
            }
            val derived = CombatResolver.computeDerived(state.player, state.currentLevel.isWilderness)
            if (!derived.resistFire || !derived.resistFrost) {
                add("Seek Elemental Wards or rings before challenging breath-wielding drakes.")
            }
        }.let { pool ->
            if (pool.isEmpty()) "Scout hallways carefully and search suspicious walls ('S') for secret doors."
            else rng.pick(pool)
        }

        val blessings = listOf(
            "\"Walk steady by lantern-light, ${state.player.name}.\"",
            "\"Steel bends, runes endure; trust thy glyph-sense.\"",
            "\"Even deep in stone, ${state.townName}'s bells remember thee.\""
        )

        _prophecyUiState.value = ProphecyUiState.Success(
            ProceduralProphecy(
                questTitle = rng.pick(titles),
                omenSummary = omenLead,
                recommendedDepth = recDepth,
                tacticalTip = tip,
                blessingFlavor = rng.pick(blessings)
            )
        )
    }

    fun generateCustomGearLore(
        item: Item,
        state: GameState,
        onLoreReady: (title: String, lore: String) -> Unit
    ) {
        syncRunContext(state)
        val rng = SeededRng(state.worldSeed xor item.id.hashCode().toLong() xor state.turnCount.toLong())

        val matWord = if (item.material.displayName != "Standard") item.material.displayName else "Runed"
        val effectWord = item.enchantEffects.firstOrNull()?.displayName ?: item.rarity.displayName
        val epithets = listOf("of the Wilds", "of Ash & Iron", "Bane of Night", "of ${state.townName}", "Glyph-Bound")
        val prefixes = listOf("Vow", "Spite", "Edge", "Ward", "Oath", "Cinder", "Star")

        val generatedTitle = when {
            item.enchantEffects.isNotEmpty() -> "$matWord ${rng.pick(prefixes)} $effectWord"
            else -> "$matWord Relic ${rng.pick(epithets)}"
        }.trim().take(46)

        val soulClause = if (item.trappedSoulName.isNotBlank()) {
            "sealed with the captured essence of ${item.trappedSoulName}"
        } else {
            "tempered under wild starlight"
        }
        val loreText = "Inscribed by ${state.player.name} (${state.player.race.displayName} ${state.player.heroClass.displayName}) " +
            "near ${state.townName}; $soulClause."

        _craftLoreUiState.value = CraftLoreUiState.Success(item.id, generatedTitle, loreText)
        onLoreReady(generatedTitle, loreText)
    }

    fun clearCraftLoreState() {
        _craftLoreUiState.value = CraftLoreUiState.Idle
    }

    private fun composeOfflineSageReply(prompt: String, state: GameState): String {
        val q = prompt.lowercase()
        val p = state.player
        val lvl = state.currentLevel
        val derived = CombatResolver.computeDerived(p, lvl.isWilderness)
        val visibleFoes = lvl.monsters.filter { lvl.isVisible(it.posX, it.posY) }
        val hpPct = (p.hp * 100) / p.maxHp.coerceAtLeast(1)

        return when {
            "boss" in q || "overlord" in q || "pit" in q || "angband" in q || "dungeon" in q -> {
                val nextTarget = state.dungeons.firstOrNull { !it.bossDefeated }
                val targetNote = if (nextTarget != null) {
                    "Nearest undefeated citadel: ${nextTarget.name} at (${nextTarget.worldX}, ${nextTarget.worldY}), Tier ${nextTarget.dangerTier}, guarded by ${nextTarget.bossName}."
                } else {
                    "All charted lords have fallen! Delve deeper past max depths if Endless Depths is enabled."
                }
                buildString {
                    appendLine("[SAGE TACTICAL BRIEFING]")
                    appendLine(targetNote)
                    append("Readiness: Level ${p.level} | AC ${derived.ac} | Melee ${derived.meleeMin}-${derived.meleeMax}. ")
                    if (hpPct < 60) append("Rest or heal before crossing boss thresholds.")
                    else append("Keep Word of Recall or Teleport scrolls ready for emergencies.")
                }
            }
            "soul" in q || "enchant" in q || "gem" in q || "morrowind" in q -> {
                if (!state.sandbox.soulEnchantingEnabled) {
                    "Soul-Trapping & Enchanting is toggled OFF in this expedition's rules."
                } else {
                    val emptyGems = p.inventory.filter { it.category == ItemCategory.SOUL_GEM && it.trappedSoulPower == 0 }.sumOf { it.quantity }
                    val filledGems = p.inventory.filter { it.category == ItemCategory.SOUL_GEM && it.trappedSoulPower > 0 }
                    val highestCap = (p.inventory + p.equipment.values).maxOfOrNull { it.material.enchantCapacity } ?: 20
                    buildString {
                        appendLine("[ARCANE ENCHANTING LEDGER]")
                        appendLine("Pack holds $emptyGems empty gem(s) and ${filledGems.size} bound soul(s). Peak gear capacity: $highestCap.")
                        append("Cast Soul Trap before killing tougher foes; only Greater/Grand gems support Constant Effect bindings at the Enchanter (=).")
                    }
                }
            }
            "mine" in q || "smith" in q || "craft" in q || "ore" in q || "forag" in q || "camp" in q -> {
                buildString {
                    appendLine("[ARTISAN & SURVIVAL NOTES]")
                    if (state.sandbox.miningSmithingEnabled) {
                        appendLine("- Mining (*): Stand beside ore veins with a Pickaxe, smelt at Anvil (&), and forge high-capacity bases.")
                    } else {
                        appendLine("- Mining & Smithing is disabled in this run.")
                    }
                    if (state.sandbox.foragingCampcraftEnabled) {
                        appendLine("- Campcraft (\"): Harvest herbs, fungi, and timber (t) to pitch Campfires (^) for safe healing & Trail Stew.")
                    } else {
                        appendLine("- Foraging & Campcraft is disabled in this run.")
                    }
                }.trim()
            }
            "threat" in q || "enemy" in q || "monster" in q || "fight" in q || visibleFoes.isNotEmpty() -> {
                val foeList = if (visibleFoes.isEmpty()) {
                    "No foes are currently in line of sight."
                } else {
                    "Visible threats: " + visibleFoes.take(4).joinToString("; ") { "${it.name} (${it.hp}/${it.maxHp} HP, AC ${it.ac})" }
                }
                buildString {
                    appendLine("[COMBAT ASSESSMENT]")
                    appendLine(foeList)
                    append("Resistances active -> Fire:${yesNo(derived.resistFire)} Frost:${yesNo(derived.resistFrost)} Poison:${yesNo(derived.resistPoison)} Shadow:${yesNo(derived.resistShadow)}.")
                }
            }
            else -> {
                buildString {
                    appendLine("[SAGE CONSULTATION — ${lvl.title.uppercase()}]")
                    appendLine("Hero ${p.name} (${p.race.displayName} ${p.heroClass.displayName} Lv ${p.level}) stands at (${p.posX}, ${p.posY}).")
                    appendLine("Vitals: $hpPct% HP (${p.hp}/${p.maxHp}), MP ${p.mp}/${p.maxMp}, AC ${derived.ac}, Speed ${derived.speed}.")
                    if (state.sandbox.survivalNeedsEnabled && (p.food < 300 || p.thirst < 300)) {
                        appendLine("Warning: Rations or hydration are running low—drink at streams (~) or cook Trail Stew.")
                    }
                    append("Tip: Ask about 'bosses', 'souls', 'crafting', or tap [DIVINE BOUNTY] for a seeded expedition target.")
                }
            }
        }
    }

    private fun yesNo(flag: Boolean): String = if (flag) "YES" else "no"
}
