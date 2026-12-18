package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Backpack
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Hardware
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.NorthEast
import androidx.compose.material.icons.filled.NorthWest
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SouthEast
import androidx.compose.material.icons.filled.SouthWest
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AsciiPalette
import com.example.game.engine.CombatResolver
import com.example.game.engine.SurvivalCraftingEngine
import com.example.game.model.BiomeType
import com.example.game.model.GameState
import com.example.game.model.LogCategory
import com.example.game.model.TileType
import com.example.ui.GameOverlay
import com.example.ui.TargetingMode
import com.example.ui.components.DungeonCanvas
import com.example.ui.theme.LocalTerminalColors
import com.example.ui.theme.WildsBar

@Composable
fun GameScreen(
    state: GameState,
    asciiPalette: AsciiPalette,
    zoom: Float,
    targetingMode: TargetingMode?,
    inspectMode: Boolean,
    activeOverlay: GameOverlay?,
    onCyclePalette: () -> Unit,
    onMove: (Int, Int) -> Unit,
    onWait: () -> Unit,
    onInteract: () -> Unit,
    onSearch: () -> Unit,
    onRest: () -> Unit,
    onRanged: () -> Unit,
    onQuickHeal: () -> Unit,
    onMine: () -> Unit,
    onForage: () -> Unit,
    onPitchCamp: () -> Unit,
    onRestCamp: () -> Unit,
    onTileTapped: (Int, Int) -> Unit,
    onAdjustZoom: (Float) -> Unit,
    onToggleInspect: () -> Unit,
    onCancelTargeting: () -> Unit,
    onOpenOverlay: (GameOverlay?) -> Unit,
    onSaveAndExit: () -> Unit
) {
    BackHandler {
        when {
            activeOverlay != null -> onOpenOverlay(null)
            targetingMode != null || inspectMode -> onCancelTargeting()
            else -> onSaveAndExit()
        }
    }

    val tc = LocalTerminalColors.current
    val sb = state.sandbox
    val level = state.currentLevel
    val derived = CombatResolver.computeDerived(state.player, level.isWilderness)
    val inTown = level.isWilderness && level.biomeAt(state.player.posX, state.player.posY) == BiomeType.TOWN
    val itemsHere = level.groundItems.filter { it.posX == state.player.posX && it.posY == state.player.posY }
    val tileHere = level.tileAt(state.player.posX, state.player.posY)
    val onCampfire = tileHere == TileType.CAMPFIRE

    val contextLabel = when {
        itemsHere.isNotEmpty() -> "PICK UP (${itemsHere.size})"
        tileHere == TileType.DUNGEON_ENTRANCE -> "ENTER GATE >"
        tileHere == TileType.STAIRS_DOWN -> "DESCEND >"
        tileHere == TileType.STAIRS_UP -> "ASCEND <"
        tileHere == TileType.ANVIL_FORGE && sb.miningSmithingEnabled -> "FORGE &"
        tileHere == TileType.ENCHANT_ALTAR && sb.soulEnchantingEnabled -> "ENCHANTER ="
        tileHere == TileType.TOWN_SAGE -> "TOWN SAGE S"
        tileHere == TileType.CHAOS_ALTAR && sb.chaosMutationsEnabled -> "CHAOS ALTAR &"
        SurvivalCraftingEngine.isOreTile(tileHere) && (sb.miningSmithingEnabled || sb.soulEnchantingEnabled) -> "MINE ORE *"
        SurvivalCraftingEngine.isForageTile(tileHere) && sb.foragingCampcraftEnabled -> "FORAGE"
        tileHere == TileType.CAMPFIRE && sb.foragingCampcraftEnabled -> "CAMP REST ^"
        tileHere == TileType.SHRINE -> "PRAY &"
        tileHere == TileType.FOUNTAIN -> "DRINK _"
        inTown -> "TOWN HUB"
        else -> "WAIT ."
    }

    val locationSubtitle = if (level.isWilderness) {
        val biome = level.biomeAt(state.player.posX, state.player.posY)
        "${biome.displayName} (${state.player.posX},${state.player.posY}) C[${state.centerChunkX},${state.centerChunkY}]"
    } else {
        "${level.title} | Depth ${level.depth}"
    }

    val showFieldcraftRibbon = sb.miningSmithingEnabled || sb.foragingCampcraftEnabled || sb.soulEnchantingEnabled

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(tc.bg)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        // 1. Top Compact Pure ASCII HUD
        Surface(
            color = tc.surface,
            shape = RoundedCornerShape(0.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, tc.border)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${state.player.name} Lv${state.player.level} ${state.player.race.displayName} ${state.player.heroClass.displayName}",
                            style = MaterialTheme.typography.titleSmall,
                            color = tc.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = locationSubtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = tc.muted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .border(1.dp, tc.secondary)
                                .clickable(onClick = onCyclePalette)
                                .padding(horizontal = 8.dp)
                                .testTag("hud_palette_toggle")
                        ) {
                            Text(
                                text = "[${asciiPalette.shortTag}]",
                                style = MaterialTheme.typography.labelSmall,
                                color = tc.secondary
                            )
                        }
                        if (inTown) {
                            IconButton(
                                onClick = { onOpenOverlay(GameOverlay.Town) },
                                modifier = Modifier.size(48.dp).testTag("hud_town_button")
                            ) {
                                Icon(Icons.Filled.Storefront, contentDescription = "Town Services", tint = tc.tertiary, modifier = Modifier.size(20.dp))
                            }
                        }
                        IconButton(
                            onClick = { onOpenOverlay(GameOverlay.WorldMap) },
                            modifier = Modifier.size(48.dp).testTag("hud_map_button")
                        ) {
                            Icon(Icons.Filled.Explore, contentDescription = "World Map", tint = tc.secondary, modifier = Modifier.size(20.dp))
                        }
                        IconButton(
                            onClick = { onOpenOverlay(GameOverlay.Inventory) },
                            modifier = Modifier.size(48.dp).testTag("hud_inventory_button")
                        ) {
                            Icon(Icons.Filled.Backpack, contentDescription = "Inventory", tint = tc.primary, modifier = Modifier.size(20.dp))
                        }
                        IconButton(
                            onClick = { onOpenOverlay(GameOverlay.Character) },
                            modifier = Modifier.size(48.dp).testTag("hud_character_button")
                        ) {
                            Icon(Icons.Filled.Person, contentDescription = "Character Sheet", tint = tc.text, modifier = Modifier.size(20.dp))
                        }
                        IconButton(
                            onClick = onSaveAndExit,
                            modifier = Modifier.size(48.dp).testTag("hud_exit_button")
                        ) {
                            Icon(Icons.Filled.Home, contentDescription = "Save and Exit to Title", tint = tc.muted, modifier = Modifier.size(20.dp))
                        }
                    }
                }

                // HP & MP Bars + Survival Telemetry
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    WildsBar("HP", state.player.hp, state.player.maxHp, tc.danger, Modifier.weight(1f))
                    if (state.player.maxMp > 0) {
                        WildsBar("MP", state.player.mp, state.player.maxMp, tc.secondary, Modifier.weight(0.85f))
                    }
                    val survivalText = if (sb.survivalNeedsEnabled) {
                        "F:${state.player.food / 10}% T:${state.player.thirst / 10}% S:${state.player.fatigue / 10}%"
                    } else {
                        "AC:${derived.ac}"
                    }
                    Text(
                        text = if (sb.survivalNeedsEnabled) "AC:${derived.ac} ${state.player.gold}g $survivalText" else "${state.player.gold}g $survivalText",
                        style = MaterialTheme.typography.labelSmall,
                        color = tc.gold,
                        maxLines = 1
                    )
                }

                // Active Status & Chaos Badges
                val showSoulTrap = sb.soulEnchantingEnabled && state.player.soulTrapCastTurns > 0
                val showMutations = sb.chaosMutationsEnabled && state.player.mutations.isNotEmpty()
                val hasStatuses = state.player.poisonTurns > 0 || state.player.hasteTurns > 0 ||
                    state.player.shieldTurns > 0 || state.player.resistTurns > 0 ||
                    showSoulTrap || showMutations
                if (hasStatuses) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (state.player.poisonTurns > 0) StatusTag("POISON ${state.player.poisonTurns}", tc.danger)
                        if (state.player.hasteTurns > 0) StatusTag("HASTE ${state.player.hasteTurns}", tc.secondary)
                        if (state.player.shieldTurns > 0) StatusTag("WARD ${state.player.shieldTurns}", tc.primary)
                        if (state.player.resistTurns > 0) StatusTag("RESIST ${state.player.resistTurns}", tc.tertiary)
                        if (showSoulTrap) StatusTag("SOUL TRAP ${state.player.soulTrapCastTurns}", tc.mythic)
                        if (showMutations) StatusTag("MUT:${state.player.mutations.size}", tc.mythic)
                    }
                }
            }
        }

        // 2. Center Pure ASCII Viewport
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            DungeonCanvas(
                state = state,
                zoom = zoom,
                targetingMode = targetingMode,
                inspectMode = inspectMode,
                onTileTapped = onTileTapped,
                modifier = Modifier.fillMaxSize().testTag("dungeon_canvas")
            )

            // Floating Zoom, Inspect, Town Sage & Guide Controls
            Column(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp)
                    .background(tc.bg.copy(alpha = 0.88f))
                    .border(1.dp, tc.border),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                IconButton(onClick = { onAdjustZoom(0.2f) }, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Filled.ZoomIn, contentDescription = "Zoom In", tint = tc.text, modifier = Modifier.size(20.dp))
                }
                IconButton(onClick = { onAdjustZoom(-0.2f) }, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Filled.ZoomOut, contentDescription = "Zoom Out", tint = tc.text, modifier = Modifier.size(20.dp))
                }
                IconButton(onClick = onToggleInspect, modifier = Modifier.size(48.dp)) {
                    Icon(
                        Icons.Filled.CenterFocusStrong,
                        contentDescription = "Inspect Tile",
                        tint = if (inspectMode) tc.gold else tc.muted,
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(
                    onClick = { onOpenOverlay(GameOverlay.Oracle) },
                    modifier = Modifier.size(48.dp).testTag("hud_oracle_button")
                ) {
                    Icon(Icons.Filled.AutoAwesome, contentDescription = "Town Sage", tint = tc.mythic, modifier = Modifier.size(20.dp))
                }
                IconButton(onClick = { onOpenOverlay(GameOverlay.Guide) }, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.AutoMirrored.Filled.MenuBook, contentDescription = "ASCII Field Guide", tint = tc.muted, modifier = Modifier.size(20.dp))
                }
            }

            if (targetingMode != null || inspectMode) {
                val promptText = when {
                    inspectMode -> "INSPECT: Tap visible tile or foe"
                    targetingMode is TargetingMode.RangedBow -> "BOW: Tap visible monster"
                    targetingMode is TargetingMode.ClassSkill -> "CAST ${targetingMode.label.uppercase()}: Tap foe"
                    targetingMode is TargetingMode.WandZap -> "ZAP ${targetingMode.label.uppercase()}: Tap foe"
                    else -> ""
                }
                Row(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(10.dp)
                        .background(tc.surfaceVariant)
                        .border(1.dp, if (inspectMode) tc.gold else tc.secondary)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(promptText, style = MaterialTheme.typography.labelMedium, color = tc.text)
                    Icon(
                        Icons.Filled.Close,
                        contentDescription = "Cancel",
                        tint = tc.danger,
                        modifier = Modifier.size(24.dp).clickable { onCancelTargeting() }
                    )
                }
            }
        }

        // 3. Live Chronicle Strip (tap to expand)
        Surface(
            color = tc.surface,
            shape = RoundedCornerShape(0.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, tc.border)
                .clickable { onOpenOverlay(GameOverlay.Chronicle) }
                .testTag("chronicle_strip")
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                state.logs.take(2).reversed().forEach { entry ->
                    val col = when (entry.category) {
                        LogCategory.COMBAT -> tc.primary
                        LogCategory.DANGER -> tc.danger
                        LogCategory.LOOT -> tc.tertiary
                        LogCategory.LORE -> tc.secondary
                        LogCategory.LEVEL_UP -> tc.gold
                        LogCategory.SYSTEM -> tc.muted
                    }
                    Text(
                        text = "[${entry.turn}] ${entry.text}",
                        style = MaterialTheme.typography.bodySmall,
                        color = col,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // 4. Modular Fieldcraft Ribbon (only shows enabled features!)
        if (showFieldcraftRibbon) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(tc.surface)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (sb.miningSmithingEnabled || sb.soulEnchantingEnabled) {
                    FieldStripButton(Icons.Filled.Hardware, "MINE", tc.primary, Modifier.weight(1f).testTag("action_mine_button"), onMine)
                }
                if (sb.foragingCampcraftEnabled) {
                    FieldStripButton(Icons.Filled.Eco, "FORAGE", tc.tertiary, Modifier.weight(1f).testTag("action_forage_button"), onForage)
                    FieldStripButton(
                        icon = Icons.Filled.LocalFireDepartment,
                        label = if (onCampfire) "WARM" else "CAMP",
                        accent = if (onCampfire) tc.gold else tc.primary,
                        modifier = Modifier.weight(1f).testTag("action_camp_button"),
                        onClick = if (onCampfire) onRestCamp else onPitchCamp
                    )
                }
                FieldStripButton(
                    icon = Icons.Filled.Build,
                    label = if (sb.soulEnchantingEnabled && !sb.miningSmithingEnabled && !sb.foragingCampcraftEnabled) "SOUL" else "CRAFT",
                    accent = tc.mythic,
                    modifier = Modifier.weight(1f).testTag("action_craft_button"),
                    onClick = {
                        val defaultTab = when {
                            sb.miningSmithingEnabled || sb.soulEnchantingEnabled && !sb.foragingCampcraftEnabled -> 0
                            sb.foragingCampcraftEnabled -> 1
                            else -> 2
                        }
                        onOpenOverlay(GameOverlay.CraftingWorkbench(defaultTab))
                    }
                )
            }
        }

        // 5. Bottom Tactical Control Dock (8-Way D-Pad + Action Grid)
        Surface(
            color = tc.surface,
            shape = RoundedCornerShape(0.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        DPadButton(Icons.Filled.NorthWest, "Move North-West", "dpad_nw") { onMove(-1, -1) }
                        DPadButton(Icons.Filled.ArrowUpward, "Move North", "dpad_n") { onMove(0, -1) }
                        DPadButton(Icons.Filled.NorthEast, "Move North-East", "dpad_ne") { onMove(1, -1) }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        DPadButton(Icons.AutoMirrored.Filled.ArrowBack, "Move West", "dpad_w") { onMove(-1, 0) }
                        DPadButton(Icons.Filled.CenterFocusStrong, "Wait Turn", "dpad_wait", tint = tc.primary) { onWait() }
                        DPadButton(Icons.AutoMirrored.Filled.ArrowForward, "Move East", "dpad_e") { onMove(1, 0) }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        DPadButton(Icons.Filled.SouthWest, "Move South-West", "dpad_sw") { onMove(-1, 1) }
                        DPadButton(Icons.Filled.ArrowDownward, "Move South", "dpad_s") { onMove(0, 1) }
                        DPadButton(Icons.Filled.SouthEast, "Move South-East", "dpad_se") { onMove(1, 1) }
                    }
                }

                Spacer(Modifier.width(8.dp))

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Button(
                        onClick = onInteract,
                        shape = RoundedCornerShape(0.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = tc.primary, contentColor = tc.bg),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("action_interact_button")
                    ) {
                        Text("[$contextLabel]", fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        ActionMiniButton(
                            icon = Icons.Filled.GpsFixed,
                            label = "BOW",
                            accent = if (targetingMode is TargetingMode.RangedBow) tc.secondary else tc.text,
                            modifier = Modifier.weight(1f).testTag("action_bow_button"),
                            onClick = onRanged
                        )
                        ActionMiniButton(
                            icon = Icons.Filled.AutoFixHigh,
                            label = "SKILL",
                            accent = tc.secondary,
                            modifier = Modifier.weight(1f).testTag("action_skill_button"),
                            onClick = { onOpenOverlay(GameOverlay.Skills) }
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        ActionMiniButton(
                            icon = Icons.Filled.LocalHospital,
                            label = "HEAL",
                            accent = tc.tertiary,
                            modifier = Modifier.weight(1f).testTag("action_heal_button"),
                            onClick = onQuickHeal
                        )
                        ActionMiniButton(
                            icon = Icons.Filled.Search,
                            label = "SEARCH",
                            accent = tc.primary,
                            modifier = Modifier.weight(1f).testTag("action_search_button"),
                            onClick = onSearch
                        )
                        ActionMiniButton(
                            icon = Icons.Filled.Bedtime,
                            label = "REST",
                            accent = tc.muted,
                            modifier = Modifier.weight(1f).testTag("action_rest_button"),
                            onClick = onRest
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DPadButton(
    icon: ImageVector,
    description: String,
    tag: String,
    tint: Color = LocalTerminalColors.current.text,
    onClick: () -> Unit
) {
    val tc = LocalTerminalColors.current
    Box(
        modifier = Modifier
            .size(48.dp)
            .background(tc.surfaceVariant)
            .border(1.dp, tc.border)
            .clickable(onClick = onClick)
            .testTag(tag),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = description, tint = tint, modifier = Modifier.size(22.dp))
    }
}

@Composable
private fun FieldStripButton(
    icon: ImageVector,
    label: String,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val tc = LocalTerminalColors.current
    Row(
        modifier = modifier
            .heightIn(min = 48.dp)
            .background(tc.surfaceVariant)
            .border(1.dp, tc.border)
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = label, tint = accent, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(4.dp))
        Text("[$label]", style = MaterialTheme.typography.labelSmall, color = accent, maxLines = 1)
    }
}

@Composable
private fun ActionMiniButton(
    icon: ImageVector,
    label: String,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val tc = LocalTerminalColors.current
    FilledTonalButton(
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
        colors = ButtonDefaults.filledTonalButtonColors(
            containerColor = tc.surfaceVariant,
            contentColor = accent
        ),
        shape = RoundedCornerShape(0.dp),
        modifier = modifier.height(48.dp).border(1.dp, tc.borderDim)
    ) {
        Icon(icon, contentDescription = label, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(3.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1)
    }
}

@Composable
private fun StatusTag(text: String, color: Color) {
    Text(
        text = "[$text]",
        style = MaterialTheme.typography.labelSmall,
        color = color,
        modifier = Modifier
            .background(color.copy(alpha = 0.14f))
            .border(1.dp, color.copy(alpha = 0.55f))
            .padding(horizontal = 6.dp, vertical = 2.dp)
    )
}
