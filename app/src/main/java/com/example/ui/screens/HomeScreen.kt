package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ArtifactCodexEntry
import com.example.data.AsciiPalette
import com.example.data.GameRepository
import com.example.data.HallOfFameEntry
import com.example.data.SavedRunSummary
import com.example.game.model.BirthTrait
import com.example.game.model.GameplayPreset
import com.example.game.model.HeroClass
import com.example.game.model.Race
import com.example.game.model.SandboxConfig
import com.example.game.procgen.FlavorGenerator
import com.example.ui.CharacterDraft
import com.example.ui.theme.AsciiPaletteSelectorRow
import com.example.ui.theme.LocalTerminalColors
import com.example.ui.theme.WildsPanel
import kotlin.math.roundToInt

@Composable
fun HomeScreen(
    draft: CharacterDraft,
    selectedSlot: Int,
    savedRuns: List<SavedRunSummary>,
    hallOfFame: List<HallOfFameEntry>,
    codex: List<ArtifactCodexEntry>,
    statusMessage: String?,
    asciiPalette: AsciiPalette,
    onSelectPalette: (AsciiPalette) -> Unit,
    onDismissStatusMessage: () -> Unit,
    onSelectSlot: (Int) -> Unit,
    onContinueSlot: (Int) -> Unit,
    onDeleteSlot: (Int) -> Unit,
    onNameChange: (String) -> Unit,
    onSeedChange: (String) -> Unit,
    onRandomizeSeed: () -> Unit,
    onRandomizeAll: () -> Unit,
    onRerollStats: () -> Unit,
    onSelectRace: (Race) -> Unit,
    onSelectClass: (HeroClass) -> Unit,
    onSelectTrait: (BirthTrait) -> Unit,
    onSelectPreset: (GameplayPreset) -> Unit,
    onSandboxChange: (SandboxConfig) -> Unit,
    onStartNewRunInSlot: (Int) -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val tc = LocalTerminalColors.current

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(tc.bg)
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
        ) {
            // Pure ASCII Terminal Header
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(tc.surface)
                    .border(1.dp, tc.border)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "+== GLYPHWILDS ==+",
                            style = MaterialTheme.typography.headlineMedium,
                            color = tc.primary
                        )
                        Text(
                            text = "OFFLINE ASCII ROGUELIKE • LOCAL DEVICE SAVES",
                            style = MaterialTheme.typography.labelSmall,
                            color = tc.tertiary
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "PALETTE:",
                        style = MaterialTheme.typography.labelSmall,
                        color = tc.muted
                    )
                    AsciiPaletteSelectorRow(
                        selectedPalette = asciiPalette,
                        onSelectPalette = onSelectPalette
                    )
                }
            }

            if (statusMessage != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                        .background(tc.danger.copy(alpha = 0.16f))
                        .border(1.dp, tc.danger)
                        .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = statusMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = tc.text,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = onDismissStatusMessage,
                        modifier = Modifier.size(48.dp).testTag("dismiss_status_message_button")
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = "Dismiss notice", tint = tc.text, modifier = Modifier.size(18.dp))
                    }
                }
            }

            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = tc.bg,
                contentColor = tc.primary,
                indicator = { tabPositions ->
                    TabRowDefaults.SecondaryIndicator(
                        modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                        color = tc.primary
                    )
                }
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("[PLAY]") },
                    modifier = Modifier.testTag("tab_expedition")
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("[HALL:${hallOfFame.size}]") },
                    modifier = Modifier.testTag("tab_hall")
                )
                Tab(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    text = { Text("[CODEX:${codex.size}]") },
                    modifier = Modifier.testTag("tab_codex")
                )
            }

            when (selectedTab) {
                0 -> ExpeditionBuilderTab(
                    draft = draft,
                    selectedSlot = selectedSlot,
                    savedRuns = savedRuns,
                    onSelectSlot = onSelectSlot,
                    onContinueSlot = onContinueSlot,
                    onDeleteSlot = onDeleteSlot,
                    onNameChange = onNameChange,
                    onSeedChange = onSeedChange,
                    onRandomizeSeed = onRandomizeSeed,
                    onRandomizeAll = onRandomizeAll,
                    onRerollStats = onRerollStats,
                    onSelectRace = onSelectRace,
                    onSelectClass = onSelectClass,
                    onSelectTrait = onSelectTrait,
                    onSelectPreset = onSelectPreset,
                    onSandboxChange = onSandboxChange,
                    onStartNewRunInSlot = onStartNewRunInSlot
                )
                1 -> HallOfFameTab(hallOfFame)
                2 -> ArtifactCodexTab(codex)
            }
        }
    }
}

@Composable
private fun ExpeditionBuilderTab(
    draft: CharacterDraft,
    selectedSlot: Int,
    savedRuns: List<SavedRunSummary>,
    onSelectSlot: (Int) -> Unit,
    onContinueSlot: (Int) -> Unit,
    onDeleteSlot: (Int) -> Unit,
    onNameChange: (String) -> Unit,
    onSeedChange: (String) -> Unit,
    onRandomizeSeed: () -> Unit,
    onRandomizeAll: () -> Unit,
    onRerollStats: () -> Unit,
    onSelectRace: (Race) -> Unit,
    onSelectClass: (HeroClass) -> Unit,
    onSelectTrait: (BirthTrait) -> Unit,
    onSelectPreset: (GameplayPreset) -> Unit,
    onSandboxChange: (SandboxConfig) -> Unit,
    onStartNewRunInSlot: (Int) -> Unit
) {
    val tc = LocalTerminalColors.current
    val savesBySlot = remember(savedRuns) { savedRuns.associateBy { it.slotIndex } }
    val activeSaveForSlot = savesBySlot[selectedSlot]
    var rulesExpanded by remember { mutableStateOf(true) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Multi-Slot Local Saves (Slots 1..5)
        item {
            WildsPanel(
                title = "Local Save Slots (1-${GameRepository.MAX_SAVE_SLOTS})",
                accentColor = tc.primary,
                containerColor = tc.surface
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (slot in 1..GameRepository.MAX_SAVE_SLOTS) {
                        val save = savesBySlot[slot]
                        val isSelected = slot == selectedSlot
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(if (isSelected) tc.primary.copy(alpha = 0.14f) else tc.surfaceVariant)
                                .border(1.dp, if (isSelected) tc.primary else tc.borderDim)
                                .clickable { onSelectSlot(slot) }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                .testTag("save_slot_row_$slot"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                if (save != null) {
                                    Text(
                                        text = "[$slot] ${save.heroName} Lv${save.level} ${save.raceName} ${save.className}",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (isSelected) tc.primary else tc.text,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${save.locationTitle} | Turn ${save.turnCount} | [${save.presetTag}]",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = tc.muted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                } else {
                                    Text(
                                        text = "[$slot] <EMPTY SAVE SLOT>",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (isSelected) tc.primary else tc.muted
                                    )
                                }
                            }
                            if (save != null) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Button(
                                        onClick = { onContinueSlot(slot) },
                                        shape = RoundedCornerShape(0.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = tc.tertiary, contentColor = tc.bg),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                        modifier = Modifier.heightIn(min = 48.dp).testTag("resume_slot_$slot")
                                    ) {
                                        Icon(Icons.Filled.PlayArrow, contentDescription = "Resume Slot $slot", modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("PLAY", style = MaterialTheme.typography.labelMedium)
                                    }
                                    IconButton(
                                        onClick = { onDeleteSlot(slot) },
                                        modifier = Modifier.size(48.dp).testTag("delete_slot_$slot")
                                    ) {
                                        Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete Slot $slot", tint = tc.danger, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2. Diverse Feature Presets & Individual System Toggles
        item {
            WildsPanel(
                title = "Diverse Systems (${draft.sandbox.activeFeaturesCount()}/8 ON | ${draft.sandbox.modeLabel()})",
                accentColor = tc.secondary,
                containerColor = tc.surface
            ) {
                Text(
                    text = "Quick Presets:",
                    style = MaterialTheme.typography.labelSmall,
                    color = tc.muted
                )
                Spacer(Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(GameplayPreset.entries) { preset ->
                        val active = draft.sandbox.presetTag == preset.tag
                        FilterChip(
                            selected = active,
                            onClick = { onSelectPreset(preset) },
                            label = { Text("[${preset.tag}] ${preset.title}") },
                            shape = RoundedCornerShape(0.dp),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = tc.secondary.copy(alpha = 0.22f),
                                selectedLabelColor = tc.secondary
                            ),
                            modifier = Modifier.heightIn(min = 48.dp).testTag("preset_chip_${preset.tag.lowercase()}")
                        )
                    }
                }

                val currentPreset = GameplayPreset.entries.firstOrNull { it.tag == draft.sandbox.presetTag }
                if (currentPreset != null) {
                    Text(
                        text = currentPreset.summary,
                        style = MaterialTheme.typography.bodySmall,
                        color = tc.muted,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }

                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .background(tc.surfaceVariant)
                        .border(1.dp, tc.borderDim)
                        .clickable { rulesExpanded = !rulesExpanded }
                        .padding(horizontal = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.Tune, contentDescription = "Customize Systems", tint = tc.secondary, modifier = Modifier.size(18.dp))
                        Text(
                            text = "Individual Toggles & World Sliders",
                            style = MaterialTheme.typography.labelMedium,
                            color = tc.text
                        )
                    }
                    Icon(
                        imageVector = if (rulesExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = "Expand features",
                        tint = tc.secondary
                    )
                }

                if (rulesExpanded) {
                    Spacer(Modifier.height(8.dp))
                    val sb = draft.sandbox
                    FeatureToggleRow(
                        label = "Mining & Smithing (*)",
                        detail = "Ore seams, pickaxes, smelting & forged weapons",
                        checked = sb.miningSmithingEnabled,
                        tag = "toggle_mining"
                    ) { onSandboxChange(sb.copy(presetTag = "CUSTOM", miningSmithingEnabled = it)) }

                    FeatureToggleRow(
                        label = "Foraging & Campcraft (\")",
                        detail = "Herbs, fungi, timber groves, campfires & alchemy",
                        checked = sb.foragingCampcraftEnabled,
                        tag = "toggle_foraging"
                    ) { onSandboxChange(sb.copy(presetTag = "CUSTOM", foragingCampcraftEnabled = it)) }

                    FeatureToggleRow(
                        label = "Soul-Trapping & Enchanting ($)",
                        detail = "Trap monster souls & craft On-Strike/Use/Constant relics",
                        checked = sb.soulEnchantingEnabled,
                        tag = "toggle_soul_enchant"
                    ) { onSandboxChange(sb.copy(presetTag = "CUSTOM", soulEnchantingEnabled = it)) }

                    FeatureToggleRow(
                        label = "Chaos Mutations (&)",
                        detail = "Warp-born blessings & abyssal chaos altars",
                        checked = sb.chaosMutationsEnabled,
                        tag = "toggle_chaos_mut"
                    ) { onSandboxChange(sb.copy(presetTag = "CUSTOM", chaosMutationsEnabled = it)) }

                    FeatureToggleRow(
                        label = "Special Angband Vaults (#)",
                        detail = "Guarded treasure chambers packed with high-tier loot",
                        checked = sb.specialVaultsEnabled,
                        tag = "toggle_vaults"
                    ) { onSandboxChange(sb.copy(presetTag = "CUSTOM", specialVaultsEnabled = it)) }

                    FeatureToggleRow(
                        label = "Survival Needs (Food/Thirst/Fatigue)",
                        detail = "Track hunger, hydration & exhaustion over turns",
                        checked = sb.survivalNeedsEnabled,
                        tag = "toggle_survival"
                    ) { onSandboxChange(sb.copy(presetTag = "CUSTOM", survivalNeedsEnabled = it)) }

                    FeatureToggleRow(
                        label = "Endless World & Infinite Depths",
                        detail = "Unbounded wilderness chunks & limitless dungeon floors",
                        checked = sb.infiniteScalingEnabled,
                        tag = "toggle_endless"
                    ) { onSandboxChange(sb.copy(presetTag = "CUSTOM", infiniteScalingEnabled = it)) }

                    FeatureToggleRow(
                        label = "Permadeath (Classic Roguelike)",
                        detail = "Off = respawn in town on defeat; On = true tombstone",
                        checked = sb.permadeathEnabled,
                        tag = "toggle_permadeath"
                    ) { onSandboxChange(sb.copy(presetTag = "CUSTOM", permadeathEnabled = it)) }

                    Spacer(Modifier.height(6.dp))
                    SandboxSlider("Danger Scaling", sb.dangerScale, 0.5f..2.5f) {
                        onSandboxChange(sb.copy(dangerScale = it))
                    }
                    SandboxSlider("Ore & Herb Abundance", sb.resourceAbundance, 0.5f..2.5f) {
                        onSandboxChange(sb.copy(resourceAbundance = it))
                    }
                    SandboxSlider("Vault Frequency", sb.vaultFrequency, 0.5f..2.5f) {
                        onSandboxChange(sb.copy(vaultFrequency = it))
                    }
                    SandboxSlider("Chaos Mutation Rate", sb.chaosRate, 0.25f..2.5f) {
                        onSandboxChange(sb.copy(chaosRate = it))
                    }
                    SandboxSlider("XP Multiplier", sb.xpScale, 0.5f..3.0f) {
                        onSandboxChange(sb.copy(xpScale = it))
                    }
                }
            }
        }

        // 3. Character Creation Panel
        item {
            WildsPanel(title = "Forge New Wanderer -> Slot $selectedSlot", accentColor = tc.primary, containerColor = tc.surface) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Hero & Seed",
                            style = MaterialTheme.typography.titleMedium,
                            color = tc.text
                        )
                        OutlinedButton(
                            onClick = onRandomizeAll,
                            shape = RoundedCornerShape(0.dp),
                            modifier = Modifier.heightIn(min = 48.dp).testTag("randomize_hero_button")
                        ) {
                            Icon(Icons.Filled.Casino, contentDescription = "Randomize hero", modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("[RANDOMIZE]")
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = draft.name,
                            onValueChange = onNameChange,
                            label = { Text("Hero Name") },
                            singleLine = true,
                            shape = RoundedCornerShape(0.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = tc.primary,
                                unfocusedBorderColor = tc.border
                            ),
                            modifier = Modifier.weight(1f).testTag("hero_name_input")
                        )
                        OutlinedTextField(
                            value = draft.seedText,
                            onValueChange = onSeedChange,
                            label = { Text("World Seed") },
                            singleLine = true,
                            shape = RoundedCornerShape(0.dp),
                            trailingIcon = {
                                IconButton(
                                    onClick = onRandomizeSeed,
                                    modifier = Modifier.size(48.dp).testTag("randomize_seed_button")
                                ) {
                                    Icon(Icons.Filled.Refresh, contentDescription = "New random seed", tint = tc.primary)
                                }
                            },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = tc.secondary,
                                unfocusedBorderColor = tc.border
                            ),
                            modifier = Modifier.weight(1f).testTag("world_seed_input")
                        )
                    }

                    Text("Race (${Race.entries.size} Lineages)", style = MaterialTheme.typography.titleSmall, color = tc.primary)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(Race.entries) { race ->
                            FilterChip(
                                selected = draft.race == race,
                                onClick = { onSelectRace(race) },
                                label = { Text(race.displayName) },
                                shape = RoundedCornerShape(0.dp),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = tc.primary.copy(alpha = 0.22f),
                                    selectedLabelColor = tc.primary
                                ),
                                modifier = Modifier.heightIn(min = 48.dp).testTag("race_chip_${race.name.lowercase()}")
                            )
                        }
                    }
                    Text(draft.race.description, style = MaterialTheme.typography.bodyMedium, color = tc.muted)

                    Text("Class", style = MaterialTheme.typography.titleSmall, color = tc.secondary)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(HeroClass.entries) { cls ->
                            FilterChip(
                                selected = draft.heroClass == cls,
                                onClick = { onSelectClass(cls) },
                                label = { Text(cls.displayName) },
                                shape = RoundedCornerShape(0.dp),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = tc.secondary.copy(alpha = 0.22f),
                                    selectedLabelColor = tc.secondary
                                ),
                                modifier = Modifier.heightIn(min = 48.dp).testTag("class_chip_${cls.name.lowercase()}")
                            )
                        }
                    }
                    Text("${draft.heroClass.description} (${draft.heroClass.skillTitle})", style = MaterialTheme.typography.bodyMedium, color = tc.muted)

                    Text("Birth Quirk", style = MaterialTheme.typography.titleSmall, color = tc.tertiary)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(FlavorGenerator.birthTraits) { trait ->
                            FilterChip(
                                selected = draft.trait.id == trait.id,
                                onClick = { onSelectTrait(trait) },
                                label = { Text(trait.name) },
                                shape = RoundedCornerShape(0.dp),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = tc.tertiary.copy(alpha = 0.22f),
                                    selectedLabelColor = tc.tertiary
                                ),
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }
                    Text(draft.trait.description, style = MaterialTheme.typography.bodyMedium, color = tc.muted)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Rolled Attributes", style = MaterialTheme.typography.titleSmall, color = tc.text)
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .border(1.dp, tc.primary)
                                .clickable { onRerollStats() }
                                .padding(horizontal = 12.dp)
                                .testTag("reroll_stats_button")
                        ) {
                            Text("[RE-ROLL]", style = MaterialTheme.typography.labelLarge, color = tc.primary)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        StatBadge("STR", draft.stats.str, Modifier.weight(1f))
                        StatBadge("INT", draft.stats.intel, Modifier.weight(1f))
                        StatBadge("WIS", draft.stats.wis, Modifier.weight(1f))
                        StatBadge("DEX", draft.stats.dex, Modifier.weight(1f))
                        StatBadge("CON", draft.stats.con, Modifier.weight(1f))
                        StatBadge("CHR", draft.stats.chr, Modifier.weight(1f))
                    }

                    Spacer(Modifier.height(4.dp))
                    Button(
                        onClick = { onStartNewRunInSlot(selectedSlot) },
                        shape = RoundedCornerShape(0.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = tc.primary, contentColor = tc.bg),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("start_expedition_button")
                    ) {
                        Icon(Icons.Filled.Explore, contentDescription = "Embark")
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (activeSaveForSlot != null) {
                                "[OVERWRITE SLOT $selectedSlot & EMBARK]"
                            } else {
                                "[EMBARK IN SLOT $selectedSlot]"
                            },
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

private fun fmt(v: Float): String = ((v * 100f).roundToInt() / 100f).toString()

@Composable
private fun FeatureToggleRow(
    label: String,
    detail: String,
    checked: Boolean,
    tag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    val tc = LocalTerminalColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp)
            .testTag(tag),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(label, style = MaterialTheme.typography.labelLarge, color = if (checked) tc.text else tc.muted)
            Text(detail, style = MaterialTheme.typography.labelSmall, color = tc.muted)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun SandboxSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit
) {
    val tc = LocalTerminalColors.current
    Column(modifier = Modifier.padding(top = 6.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = tc.text)
            Text("${fmt(value)}x", style = MaterialTheme.typography.labelSmall, color = tc.primary)
        }
        Slider(
            value = value,
            onValueChange = { raw ->
                val snapped = (raw * 10f).roundToInt() / 10f
                onChange(snapped.coerceIn(range.start, range.endInclusive))
            },
            valueRange = range,
            colors = SliderDefaults.colors(thumbColor = tc.primary, activeTrackColor = tc.primary)
        )
    }
}

@Composable
private fun StatBadge(label: String, value: Int, modifier: Modifier = Modifier) {
    val tc = LocalTerminalColors.current
    Column(
        modifier = modifier
            .background(tc.surfaceVariant)
            .border(1.dp, tc.border)
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = tc.muted)
        Text(
            value.toString(),
            style = MaterialTheme.typography.titleMedium,
            color = if (value >= 16) tc.primary else tc.text
        )
    }
}

@Composable
private fun HallOfFameTab(entries: List<HallOfFameEntry>) {
    val tc = LocalTerminalColors.current
    if (entries.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("[ HALL OF FAME ]", style = MaterialTheme.typography.headlineSmall, color = tc.primary)
                Text(
                    "Venture into GlyphWilds and conquer the Pit of Angband to etch your local legend here.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = tc.muted
                )
            }
        }
        return
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(entries) { entry ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(tc.surface)
                    .border(1.dp, if (entry.victory) tc.gold else tc.border)
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = if (entry.victory) "[WIN]" else "[RIP]",
                    style = MaterialTheme.typography.titleSmall,
                    color = if (entry.victory) tc.gold else tc.danger
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${entry.heroName} | Lv ${entry.level} ${entry.raceName} ${entry.className}",
                        style = MaterialTheme.typography.titleSmall,
                        color = tc.text
                    )
                    Text(
                        text = entry.causeOfDeath,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (entry.victory) tc.tertiary else tc.muted
                    )
                    Text(
                        text = "Depth ${entry.maxDepth} | ${entry.kills} Kills | ${entry.artifactsCount} Relics | Seed ${entry.seedLabel}",
                        style = MaterialTheme.typography.labelSmall,
                        color = tc.muted
                    )
                }
                Text(
                    text = "${entry.score}",
                    style = MaterialTheme.typography.titleMedium,
                    color = tc.primary
                )
            }
        }
    }
}

@Composable
private fun ArtifactCodexTab(items: List<ArtifactCodexEntry>) {
    val tc = LocalTerminalColors.current
    if (items.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("[ RELIC CODEX ]", style = MaterialTheme.typography.headlineSmall, color = tc.mythic)
                Text(
                    "Discover Mythic Relics or forge soul-bound gear to record artifacts in your local Codex.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = tc.muted
                )
            }
        }
        return
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(items) { art ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(tc.surface)
                    .border(1.dp, tc.mythic.copy(alpha = 0.65f))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(art.artifactName, style = MaterialTheme.typography.titleSmall, color = tc.mythic)
                Text(art.lore, style = MaterialTheme.typography.bodyMedium, color = tc.text)
                Text("Discovered at Depth ${art.depthFound}", style = MaterialTheme.typography.labelSmall, color = tc.muted)
            }
        }
    }
}
