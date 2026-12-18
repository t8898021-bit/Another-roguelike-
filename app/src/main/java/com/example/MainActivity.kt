package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.AsciiPalette
import com.example.data.GameRepository
import com.example.data.ThemePreferences
import com.example.ui.GameOverlay
import com.example.ui.GameViewModel
import com.example.ui.OracleViewModel
import com.example.ui.screens.CharacterSheetDialog
import com.example.ui.screens.ChronicleDialog
import com.example.ui.screens.CraftingAndEnchantOverlay
import com.example.ui.screens.GameScreen
import com.example.ui.screens.GuideDialog
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.InspectDialog
import com.example.ui.screens.InventoryDialog
import com.example.ui.screens.OracleDialog
import com.example.ui.screens.RunEndDialog
import com.example.ui.screens.SkillsDialog
import com.example.ui.screens.TownServicesDialog
import com.example.ui.screens.WorldMapDialog
import com.example.ui.theme.GlyphWildsTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val context = LocalContext.current
            val appContext = context.applicationContext
            val scope = rememberCoroutineScope()
            val themePrefs = remember { ThemePreferences(appContext) }
            val asciiPalette by themePrefs.asciiPaletteFlow
                .collectAsStateWithLifecycle(initialValue = AsciiPalette.VIVID)

            val selectPalette: (AsciiPalette) -> Unit = { palette ->
                scope.launch { themePrefs.setAsciiPalette(palette) }
            }
            val cyclePalette: () -> Unit = {
                val entries = AsciiPalette.entries
                val next = entries[(entries.indexOf(asciiPalette) + 1) % entries.size]
                scope.launch { themePrefs.setAsciiPalette(next) }
            }

            GlyphWildsTheme(palette = asciiPalette) {
                val repository = remember { GameRepository(appContext) }
                val vm: GameViewModel = viewModel(
                    factory = GameViewModel.factory(repository = repository)
                )
                val oracleVm: OracleViewModel = viewModel()

                val draft by vm.draft.collectAsStateWithLifecycle()
                val selectedSlot by vm.selectedSlot.collectAsStateWithLifecycle()
                val savedRuns by vm.savedRuns.collectAsStateWithLifecycle()
                val hallOfFame by vm.hallOfFame.collectAsStateWithLifecycle()
                val codex by vm.artifactCodex.collectAsStateWithLifecycle()
                val statusMessage by vm.statusMessage.collectAsStateWithLifecycle()
                val gameState by vm.gameState.collectAsStateWithLifecycle()
                val activeOverlay by vm.activeOverlay.collectAsStateWithLifecycle()
                val targetingMode by vm.targetingMode.collectAsStateWithLifecycle()
                val inspectMode by vm.inspectMode.collectAsStateWithLifecycle()
                val zoom by vm.zoom.collectAsStateWithLifecycle()
                val oracleUiState by oracleVm.oracleUiState.collectAsStateWithLifecycle()
                val prophecyUiState by oracleVm.prophecyUiState.collectAsStateWithLifecycle()
                val craftLoreUiState by oracleVm.craftLoreUiState.collectAsStateWithLifecycle()
                val oracleMessages by oracleVm.messages.collectAsStateWithLifecycle()

                val current = gameState
                if (current == null) {
                    HomeScreen(
                        draft = draft,
                        selectedSlot = selectedSlot,
                        savedRuns = savedRuns,
                        hallOfFame = hallOfFame,
                        codex = codex,
                        statusMessage = statusMessage,
                        asciiPalette = asciiPalette,
                        onSelectPalette = selectPalette,
                        onDismissStatusMessage = vm::clearStatusMessage,
                        onSelectSlot = vm::selectSlot,
                        onContinueSlot = vm::continueSavedExpedition,
                        onDeleteSlot = vm::deleteSavedSlot,
                        onNameChange = vm::updateDraftName,
                        onSeedChange = vm::updateDraftSeed,
                        onRandomizeSeed = vm::randomizeSeed,
                        onRandomizeAll = vm::randomizeDraft,
                        onRerollStats = vm::rerollStats,
                        onSelectRace = vm::selectRace,
                        onSelectClass = vm::selectClass,
                        onSelectTrait = vm::selectTrait,
                        onSelectPreset = vm::applyPreset,
                        onSandboxChange = vm::updateSandbox,
                        onStartNewRunInSlot = vm::startNewExpedition
                    )
                } else {
                    if (activeOverlay != null) {
                        BackHandler {
                            oracleVm.clearCraftLoreState()
                            vm.openOverlay(null)
                        }
                    }

                    GameScreen(
                        state = current,
                        asciiPalette = asciiPalette,
                        zoom = zoom,
                        targetingMode = targetingMode,
                        inspectMode = inspectMode,
                        activeOverlay = activeOverlay,
                        onCyclePalette = cyclePalette,
                        onMove = vm::move,
                        onWait = vm::waitTurn,
                        onInteract = vm::interactTile,
                        onSearch = vm::searchArea,
                        onRest = vm::restUntilHealed,
                        onRanged = vm::startRangedTargeting,
                        onQuickHeal = vm::useQuickHealPotion,
                        onMine = vm::mineNearby,
                        onForage = vm::forageNearby,
                        onPitchCamp = vm::pitchCampfire,
                        onRestCamp = vm::restAtCampfire,
                        onTileTapped = vm::onTileTapped,
                        onAdjustZoom = vm::adjustZoom,
                        onToggleInspect = vm::toggleInspectMode,
                        onCancelTargeting = vm::cancelTargeting,
                        onOpenOverlay = vm::openOverlay,
                        onSaveAndExit = vm::saveAndExitToTitle
                    )

                    when (val overlay = activeOverlay) {
                        GameOverlay.Inventory -> InventoryDialog(
                            state = current,
                            onUseOrEquip = vm::useOrEquipInventoryItem,
                            onDrop = vm::dropInventoryItem,
                            onDismiss = { vm.openOverlay(null) }
                        )
                        GameOverlay.Character -> CharacterSheetDialog(
                            state = current,
                            onDismiss = { vm.openOverlay(null) }
                        )
                        GameOverlay.WorldMap -> WorldMapDialog(
                            state = current,
                            onFastTravel = vm::fastTravelWilderness,
                            onDismiss = { vm.openOverlay(null) }
                        )
                        GameOverlay.Town -> TownServicesDialog(
                            state = current,
                            onBuy = vm::buyTownItem,
                            onSell = vm::sellTownItem,
                            onService = vm::useTownService,
                            onDismiss = { vm.openOverlay(null) }
                        )
                        GameOverlay.Skills -> SkillsDialog(
                            state = current,
                            onSelectSkill = vm::triggerClassSkill,
                            onDismiss = { vm.openOverlay(null) }
                        )
                        GameOverlay.Chronicle -> ChronicleDialog(
                            state = current,
                            onDismiss = { vm.openOverlay(null) }
                        )
                        GameOverlay.Guide -> GuideDialog(
                            state = current,
                            onDismiss = { vm.openOverlay(null) }
                        )
                        GameOverlay.Oracle -> OracleDialog(
                            state = current,
                            oracleUiState = oracleUiState,
                            prophecyUiState = prophecyUiState,
                            messages = oracleMessages,
                            onAskOracle = { prompt -> oracleVm.askOracle(prompt, current) },
                            onDivineProphecy = { oracleVm.divineProphecy(current) },
                            onClearOracle = oracleVm::clearSession,
                            onDismiss = { vm.openOverlay(null) }
                        )
                        is GameOverlay.CraftingWorkbench -> CraftingAndEnchantOverlay(
                            state = current,
                            initialTab = overlay.initialTab,
                            craftLoreUiState = craftLoreUiState,
                            onCraftRecipe = vm::craftRecipe,
                            onPitchCampfire = vm::pitchCampfire,
                            onRestCampfire = vm::restAtCampfire,
                            onEnchantItem = vm::enchantItem,
                            onGenerateSageLore = { item ->
                                oracleVm.generateCustomGearLore(item, current) { newTitle, newLore ->
                                    vm.applyCustomLore(item.id, newTitle, newLore)
                                }
                            },
                            onDismiss = {
                                oracleVm.clearCraftLoreState()
                                vm.openOverlay(null)
                            }
                        )
                        is GameOverlay.Inspect -> InspectDialog(
                            state = current,
                            x = overlay.x,
                            y = overlay.y,
                            onDismiss = { vm.openOverlay(null) }
                        )
                        null -> {}
                    }

                    if (current.gameOver) {
                        RunEndDialog(
                            state = current,
                            onReturnToTitle = vm::saveAndExitToTitle,
                            onPlayAgain = { vm.startNewExpedition(selectedSlot) },
                            onReviveAdventure = vm::reviveAdventureMode
                        )
                    }
                }
            }
        }
    }
}
