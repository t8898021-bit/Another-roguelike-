package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.ArtifactCodexEntry
import com.example.data.GameRepository
import com.example.data.HallOfFameEntry
import com.example.data.SavedRunSummary
import com.example.game.engine.CombatResolver
import com.example.game.engine.GameEngine
import com.example.game.engine.SurvivalCraftingEngine
import com.example.game.engine.TownAndSkillsEngine
import com.example.game.engine.TownService
import com.example.game.model.BiomeType
import com.example.game.model.BirthTrait
import com.example.game.model.EnchantEffectType
import com.example.game.model.EnchantTrigger
import com.example.game.model.EquipSlot
import com.example.game.model.GameState
import com.example.game.model.GameplayPreset
import com.example.game.model.HeroClass
import com.example.game.model.Item
import com.example.game.model.ItemCategory
import com.example.game.model.ItemEffect
import com.example.game.model.LogCategory
import com.example.game.model.Race
import com.example.game.model.SandboxConfig
import com.example.game.model.SeededRng
import com.example.game.model.StatBlock
import com.example.game.model.TileType
import com.example.game.procgen.FlavorGenerator
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface GameOverlay {
    data object Inventory : GameOverlay
    data object Character : GameOverlay
    data object WorldMap : GameOverlay
    data object Town : GameOverlay
    data object Skills : GameOverlay
    data object Chronicle : GameOverlay
    data object Guide : GameOverlay
    data object Oracle : GameOverlay
    data class CraftingWorkbench(val initialTab: Int = 0) : GameOverlay
    data class Inspect(val x: Int, val y: Int) : GameOverlay
}

sealed interface TargetingMode {
    data object RangedBow : TargetingMode
    data class ClassSkill(val skillIndex: Int, val label: String) : TargetingMode
    data class WandZap(val itemId: String, val label: String) : TargetingMode
}

data class CharacterDraft(
    val name: String,
    val race: Race,
    val heroClass: HeroClass,
    val trait: BirthTrait,
    val stats: StatBlock,
    val seedText: String,
    val sandbox: SandboxConfig = SandboxConfig()
)

class GameViewModel(
    private val repository: GameRepository
) : ViewModel() {

    private val initialRng = SeededRng(System.currentTimeMillis())

    private val _draft = MutableStateFlow(createRandomDraft(initialRng))
    val draft: StateFlow<CharacterDraft> = _draft.asStateFlow()

    private val _selectedSlot = MutableStateFlow(1)
    val selectedSlot: StateFlow<Int> = _selectedSlot.asStateFlow()

    private val _activeSlot = MutableStateFlow(1)

    private val _gameState = MutableStateFlow<GameState?>(null)
    val gameState: StateFlow<GameState?> = _gameState.asStateFlow()

    private val _activeOverlay = MutableStateFlow<GameOverlay?>(null)
    val activeOverlay: StateFlow<GameOverlay?> = _activeOverlay.asStateFlow()

    private val _targetingMode = MutableStateFlow<TargetingMode?>(null)
    val targetingMode: StateFlow<TargetingMode?> = _targetingMode.asStateFlow()

    private val _inspectMode = MutableStateFlow(false)
    val inspectMode: StateFlow<Boolean> = _inspectMode.asStateFlow()

    private val _zoom = MutableStateFlow(1.15f)
    val zoom: StateFlow<Float> = _zoom.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    val savedRuns: StateFlow<List<SavedRunSummary>> = repository.savedRuns
        .catch { error ->
            if (error is CancellationException) throw error
            _statusMessage.value = error.localizedMessage ?: "Unable to read local save slots."
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val hallOfFame: StateFlow<List<HallOfFameEntry>> = repository.hallOfFame
        .catch { error ->
            if (error is CancellationException) throw error
            _statusMessage.value = error.localizedMessage ?: "Unable to read local Hall of Fame."
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val artifactCodex: StateFlow<List<ArtifactCodexEntry>> = repository.codex
        .catch { error ->
            if (error is CancellationException) throw error
            _statusMessage.value = error.localizedMessage ?: "Unable to read Artifact Codex."
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private var recordedEndForCurrentRun = false

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    private fun actionRng(state: GameState): SeededRng =
        SeededRng(state.worldSeed xor (state.turnCount.toLong() * 1103515245L) xor System.nanoTime())

    private fun createRandomDraft(rng: SeededRng): CharacterDraft {
        val race = rng.pick(Race.entries)
        val heroClass = rng.pick(HeroClass.entries)
        val trait = rng.pick(FlavorGenerator.birthTraits)
        val stats = FlavorGenerator.rollStats(race, heroClass, rng)
        return CharacterDraft(
            name = FlavorGenerator.randomHeroName(rng),
            race = race,
            heroClass = heroClass,
            trait = trait,
            stats = stats,
            seedText = SeededRng.randomSeedString()
        )
    }

    fun selectSlot(slotIndex: Int) {
        _selectedSlot.value = slotIndex.coerceIn(1, GameRepository.MAX_SAVE_SLOTS)
    }

    fun randomizeDraft() {
        val existingSandbox = _draft.value.sandbox
        _draft.value = createRandomDraft(SeededRng(System.nanoTime())).copy(sandbox = existingSandbox)
    }

    fun rerollStats() {
        val d = _draft.value
        val rng = SeededRng(System.nanoTime())
        _draft.value = d.copy(stats = FlavorGenerator.rollStats(d.race, d.heroClass, rng))
    }

    fun updateDraftName(name: String) {
        _draft.value = _draft.value.copy(name = name.take(20))
    }

    fun updateDraftSeed(seed: String) {
        _draft.value = _draft.value.copy(seedText = seed.take(24))
    }

    fun randomizeSeed() {
        _draft.value = _draft.value.copy(seedText = SeededRng.randomSeedString())
    }

    fun selectRace(race: Race) {
        val d = _draft.value
        val rng = SeededRng(System.nanoTime())
        _draft.value = d.copy(race = race, stats = FlavorGenerator.rollStats(race, d.heroClass, rng))
    }

    fun selectClass(heroClass: HeroClass) {
        val d = _draft.value
        val rng = SeededRng(System.nanoTime())
        _draft.value = d.copy(heroClass = heroClass, stats = FlavorGenerator.rollStats(d.race, heroClass, rng))
    }

    fun selectTrait(trait: BirthTrait) {
        _draft.value = _draft.value.copy(trait = trait)
    }

    fun applyPreset(preset: GameplayPreset) {
        _draft.value = _draft.value.copy(sandbox = SandboxConfig.fromPreset(preset))
    }

    fun updateSandbox(sandbox: SandboxConfig) {
        _draft.value = _draft.value.copy(sandbox = sandbox)
    }

    fun startNewExpedition(slotIndex: Int = _selectedSlot.value) {
        val targetSlot = slotIndex.coerceIn(1, GameRepository.MAX_SAVE_SLOTS)
        val d = _draft.value
        recordedEndForCurrentRun = false
        _activeSlot.value = targetSlot
        _selectedSlot.value = targetSlot
        val newState = GameEngine.createNewGame(
            heroName = d.name,
            race = d.race,
            heroClass = d.heroClass,
            trait = d.trait,
            stats = d.stats,
            seedText = d.seedText,
            sandbox = d.sandbox
        )
        _activeOverlay.value = null
        _targetingMode.value = null
        _inspectMode.value = false
        _statusMessage.value = null
        _gameState.value = newState
        viewModelScope.launch {
            repository.saveRun(targetSlot, newState).onFailure { err ->
                _statusMessage.value = err.localizedMessage ?: "Failed to save to local slot $targetSlot."
            }
        }
    }

    fun continueSavedExpedition(slotIndex: Int = _selectedSlot.value) {
        val targetSlot = slotIndex.coerceIn(1, GameRepository.MAX_SAVE_SLOTS)
        viewModelScope.launch {
            repository.loadSavedRun(targetSlot)
                .onSuccess { loaded ->
                    if (loaded == null) {
                        _statusMessage.value = "Save slot $targetSlot is empty."
                        return@onSuccess
                    }
                    _activeSlot.value = targetSlot
                    _selectedSlot.value = targetSlot
                    recordedEndForCurrentRun = loaded.gameOver
                    _activeOverlay.value = null
                    _targetingMode.value = null
                    _inspectMode.value = false
                    _statusMessage.value = null
                    _gameState.value = loaded
                }
                .onFailure { err ->
                    _statusMessage.value = err.localizedMessage ?: "Failed to load slot $targetSlot."
                }
        }
    }

    fun deleteSavedSlot(slotIndex: Int) {
        val targetSlot = slotIndex.coerceIn(1, GameRepository.MAX_SAVE_SLOTS)
        viewModelScope.launch {
            repository.deleteSavedRun(targetSlot).onFailure { err ->
                _statusMessage.value = err.localizedMessage ?: "Failed to clear slot $targetSlot."
            }
        }
    }

    fun saveAndExitToTitle() {
        val current = _gameState.value
        val slot = _activeSlot.value
        if (current != null) {
            viewModelScope.launch {
                if (!current.gameOver) {
                    repository.saveRun(slot, current).onFailure { err ->
                        _statusMessage.value = err.localizedMessage ?: "Local save failed."
                    }
                } else {
                    repository.deleteSavedRun(slot)
                }
                _activeOverlay.value = null
                _targetingMode.value = null
                _gameState.value = null
            }
        } else {
            _gameState.value = null
        }
    }

    fun move(dx: Int, dy: Int) {
        val s = _gameState.value ?: return
        _targetingMode.value = null
        applyState(GameEngine.moveOrAttack(s, dx, dy, actionRng(s)))
    }

    fun waitTurn() {
        val s = _gameState.value ?: return
        applyState(GameEngine.waitTurn(s, actionRng(s)))
    }

    fun searchArea() {
        val s = _gameState.value ?: return
        applyState(GameEngine.searchArea(s, actionRng(s)))
    }

    fun restUntilHealed() {
        val s = _gameState.value ?: return
        applyState(GameEngine.restUntilHealed(s, actionRng(s)))
    }

    fun interactTile() {
        val s = _gameState.value ?: return
        val lvl = s.currentLevel
        val px = s.player.posX
        val py = s.player.posY
        val hereTile = lvl.tileAt(px, py)
        if (lvl.groundItems.none { it.posX == px && it.posY == py }) {
            if (hereTile == TileType.ANVIL_FORGE && s.sandbox.miningSmithingEnabled) {
                _activeOverlay.value = GameOverlay.CraftingWorkbench(0)
                return
            }
            if (hereTile == TileType.ENCHANT_ALTAR && s.sandbox.soulEnchantingEnabled) {
                _activeOverlay.value = GameOverlay.CraftingWorkbench(2)
                return
            }
            if (hereTile == TileType.TOWN_SAGE) {
                _activeOverlay.value = GameOverlay.Oracle
                return
            }
            if (lvl.isWilderness && lvl.biomeAt(px, py) == BiomeType.TOWN) {
                _activeOverlay.value = GameOverlay.Town
                return
            }
        }
        applyState(GameEngine.interactCurrentTile(s, actionRng(s)))
    }

    fun mineNearby() {
        val s = _gameState.value ?: return
        applyState(SurvivalCraftingEngine.mineCurrentOrAdjacent(s, actionRng(s)))
    }

    fun forageNearby() {
        val s = _gameState.value ?: return
        applyState(SurvivalCraftingEngine.forageCurrentOrAdjacent(s, actionRng(s)))
    }

    fun pitchCampfire() {
        val s = _gameState.value ?: return
        applyState(SurvivalCraftingEngine.pitchCampfire(s, actionRng(s)))
    }

    fun restAtCampfire() {
        val s = _gameState.value ?: return
        applyState(SurvivalCraftingEngine.restAtCampfire(s, actionRng(s)))
    }

    fun craftRecipe(recipeId: String) {
        val s = _gameState.value ?: return
        applyState(SurvivalCraftingEngine.craftRecipe(s, recipeId, actionRng(s)))
    }

    fun enchantItem(
        targetItemId: String,
        soulGemId: String,
        trigger: EnchantTrigger,
        effects: List<EnchantEffectType>,
        customName: String
    ): Item? {
        val s = _gameState.value ?: return null
        val (nextState, enchantedItem) = SurvivalCraftingEngine.enchantCustomItem(
            state = s,
            targetItemId = targetItemId,
            soulGemId = soulGemId,
            trigger = trigger,
            effects = effects,
            customName = customName,
            rng = actionRng(s)
        )
        applyState(nextState)
        return enchantedItem
    }

    fun applyCustomLore(itemId: String, title: String, lore: String) {
        val s = _gameState.value ?: return
        applyState(SurvivalCraftingEngine.applyCustomLoreToItem(s, itemId, title, lore))
    }

    fun reviveAdventureMode() {
        val s = _gameState.value ?: return
        if (s.sandbox.permadeathEnabled) return
        recordedEndForCurrentRun = false
        _activeOverlay.value = null
        applyState(GameEngine.reviveInTown(s))
    }

    fun onTileTapped(x: Int, y: Int) {
        val s = _gameState.value ?: return
        if (_inspectMode.value) {
            _inspectMode.value = false
            _activeOverlay.value = GameOverlay.Inspect(x, y)
            return
        }
        val target = _targetingMode.value
        if (target != null) {
            _targetingMode.value = null
            val next = when (target) {
                is TargetingMode.RangedBow -> GameEngine.fireRangedAt(s, x, y, actionRng(s))
                is TargetingMode.ClassSkill -> TownAndSkillsEngine.castSkill(s, target.skillIndex, x, y, actionRng(s))
                is TargetingMode.WandZap -> TownAndSkillsEngine.useItem(s, target.itemId, x, y, actionRng(s))
            }
            applyState(next)
            return
        }

        val monster = s.currentLevel.monsters.find { it.posX == x && it.posY == y }
        val dist = kotlin.math.max(kotlin.math.abs(x - s.player.posX), kotlin.math.abs(y - s.player.posY))
        if (monster != null && s.currentLevel.isVisible(x, y) && dist > 1) {
            _activeOverlay.value = GameOverlay.Inspect(x, y)
            return
        }
        applyState(GameEngine.stepToward(s, x, y, actionRng(s)))
    }

    fun startRangedTargeting() {
        val s = _gameState.value ?: return
        val bow = s.player.equipment[EquipSlot.BOW.name]
        if (bow == null) {
            applyState(
                CombatResolver.addLog(
                    s,
                    "No bow equipped! Find or buy a bow in ${s.townName}.",
                    LogCategory.SYSTEM
                )
            )
            return
        }
        _targetingMode.value = if (_targetingMode.value is TargetingMode.RangedBow) null else TargetingMode.RangedBow
    }

    fun triggerClassSkill(skillIndex: Int) {
        val s = _gameState.value ?: return
        val specs = TownAndSkillsEngine.skillsFor(s.player.heroClass, s.sandbox)
        val spec = specs.getOrNull(skillIndex) ?: return
        _activeOverlay.value = null
        if (spec.needsTarget) {
            _targetingMode.value = TargetingMode.ClassSkill(skillIndex, spec.name)
        } else {
            applyState(TownAndSkillsEngine.castSkill(s, skillIndex, null, null, actionRng(s)))
        }
    }

    fun useQuickHealPotion() {
        val s = _gameState.value ?: return
        val pot = s.player.inventory.firstOrNull {
            it.category == ItemCategory.POTION && (it.effect == ItemEffect.HEAL_MAJOR || it.effect == ItemEffect.HEAL_MINOR)
        }
        if (pot == null) {
            applyState(
                CombatResolver.addLog(
                    s,
                    "No healing potions left in your pack!",
                    LogCategory.SYSTEM
                )
            )
            return
        }
        applyState(TownAndSkillsEngine.useItem(s, pot.id, null, null, actionRng(s)))
    }

    fun useOrEquipInventoryItem(itemId: String) {
        val s = _gameState.value ?: return
        val item = s.player.inventory.find { it.id == itemId } ?: return
        if (item.category == ItemCategory.WAND) {
            _activeOverlay.value = null
            val label = if (item.identified) item.name else item.flavorName
            _targetingMode.value = TargetingMode.WandZap(item.id, label)
            return
        }
        applyState(TownAndSkillsEngine.useItem(s, itemId, null, null, actionRng(s)))
    }

    fun dropInventoryItem(itemId: String) {
        val s = _gameState.value ?: return
        val item = s.player.inventory.find { it.id == itemId } ?: return
        val newBag = s.player.inventory.filterNot { it.id == itemId }
        val dropped = item.copy(posX = s.player.posX, posY = s.player.posY)
        val lvl = s.currentLevel.copy(groundItems = s.currentLevel.groundItems + dropped)
        applyState(
            s.copy(
                player = s.player.copy(inventory = newBag),
                levels = s.levels + (lvl.levelId to lvl)
            )
        )
    }

    fun buyTownItem(index: Int) {
        val s = _gameState.value ?: return
        applyState(TownAndSkillsEngine.buyTownItem(s, index))
    }

    fun sellTownItem(itemId: String) {
        val s = _gameState.value ?: return
        applyState(TownAndSkillsEngine.sellItem(s, itemId))
    }

    fun useTownService(service: TownService) {
        val s = _gameState.value ?: return
        applyState(TownAndSkillsEngine.useTownService(s, service, actionRng(s)))
    }

    fun fastTravelWilderness(x: Int, y: Int, label: String) {
        val s = _gameState.value ?: return
        _activeOverlay.value = null
        applyState(GameEngine.fastTravelWilderness(s, x, y, label))
    }

    fun openOverlay(overlay: GameOverlay?) {
        _activeOverlay.value = overlay
    }

    fun toggleInspectMode() {
        _inspectMode.value = !_inspectMode.value
        _targetingMode.value = null
    }

    fun cancelTargeting() {
        _targetingMode.value = null
        _inspectMode.value = false
    }

    fun adjustZoom(delta: Float) {
        _zoom.value = (_zoom.value + delta).coerceIn(0.75f, 1.85f)
    }

    private fun applyState(next: GameState) {
        val prevLevel = _gameState.value?.currentLevelId
        val prevArtifactsCount = _gameState.value?.artifactsFound?.size ?: 0
        val slot = _activeSlot.value
        _gameState.value = next

        if (next.gameOver && !recordedEndForCurrentRun) {
            recordedEndForCurrentRun = true
            viewModelScope.launch {
                repository.recordDiscoveredArtifacts(next).onFailure { err ->
                    _statusMessage.value = err.localizedMessage ?: "Failed to record Codex entry."
                }
                repository.recordRunEnd(slot, next).onFailure { err ->
                    _statusMessage.value = err.localizedMessage ?: "Failed to record Hall of Fame."
                }
            }
        } else if (!next.gameOver && (
                next.turnCount % 5 == 0 ||
                    next.currentLevelId != prevLevel ||
                    next.artifactsFound.size != prevArtifactsCount
                )
        ) {
            viewModelScope.launch {
                repository.saveRun(slot, next).onFailure { err ->
                    _statusMessage.value = err.localizedMessage ?: "Local auto-save failed."
                }
                repository.recordDiscoveredArtifacts(next)
            }
        }
    }

    companion object {
        fun factory(repository: GameRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return GameViewModel(repository) as T
                }
            }
    }
}
