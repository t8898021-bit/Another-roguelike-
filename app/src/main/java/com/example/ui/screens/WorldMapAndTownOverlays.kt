package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.data.AsciiPalette
import com.example.game.engine.TownService
import com.example.game.model.BiomeType
import com.example.game.model.GameState
import com.example.game.procgen.WorldChunkStreamer
import com.example.ui.theme.LocalAsciiPalette
import com.example.ui.theme.LocalTerminalColors

@Composable
fun WorldMapDialog(
    state: GameState,
    onFastTravel: (Int, Int, String) -> Unit,
    onDismiss: () -> Unit
) {
    val wild = state.levels["wilderness"] ?: state.currentLevel
    val inWilderness = state.currentLevel.isWilderness
    val tc = LocalTerminalColors.current
    val palette = LocalAsciiPalette.current
    val townX = WorldChunkStreamer.TOWN_X
    val townY = WorldChunkStreamer.TOWN_Y + 1

    OverlayShell(
        title = "Atlas of ${state.townName}",
        subtitle = "Seed ${state.seedLabel} | Chunk [${state.centerChunkX},${state.centerChunkY}] | ${state.dungeons.count { it.discovered }}/${state.dungeons.size} Gates",
        onDismiss = onDismiss
    ) {
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .background(tc.bg)
                        .border(1.dp, tc.border)
                ) {
                    val cellW = size.width / wild.width
                    val cellH = size.height / wild.height
                    for (ly in 0 until wild.height step 2) {
                        val wy = wild.originY + ly
                        for (lx in 0 until wild.width step 2) {
                            val wx = wild.originX + lx
                            if (!wild.isExplored(wx, wy)) continue
                            val col = if (palette == AsciiPalette.VIVID) {
                                when (wild.biomeAt(wx, wy)) {
                                    BiomeType.TOWN -> tc.gold
                                    BiomeType.MEADOW -> Color(0xFF3E6B47)
                                    BiomeType.FOREST -> Color(0xFF234D32)
                                    BiomeType.SWAMP -> Color(0xFF3D5236)
                                    BiomeType.WASTELAND -> Color(0xFF5C352C)
                                    BiomeType.MOUNTAINS -> Color(0xFF636B7D)
                                    BiomeType.RUINS -> Color(0xFF4F465E)
                                }
                            } else {
                                when (wild.biomeAt(wx, wy)) {
                                    BiomeType.TOWN -> tc.gold
                                    BiomeType.MOUNTAINS -> tc.muted
                                    BiomeType.WASTELAND -> tc.danger.copy(alpha = 0.45f)
                                    else -> tc.borderDim
                                }
                            }
                            drawRect(
                                color = col,
                                topLeft = Offset(lx * cellW, ly * cellH),
                                size = Size(cellW * 2.1f, cellH * 2.1f)
                            )
                        }
                    }
                    if (wild.inBounds(townX, townY)) {
                        drawCircle(
                            color = tc.gold,
                            radius = cellW * 2.8f,
                            center = Offset((townX - wild.originX) * cellW, (townY - wild.originY) * cellH)
                        )
                    }
                    state.dungeons.filter { it.discovered && wild.inBounds(it.worldX, it.worldY) }.forEach { d ->
                        drawCircle(
                            color = if (d.bossDefeated) tc.tertiary else if (d.isFinalPit) tc.danger else tc.mythic,
                            radius = cellW * 2.5f,
                            center = Offset((d.worldX - wild.originX) * cellW, (d.worldY - wild.originY) * cellH)
                        )
                    }
                    if (inWilderness && wild.inBounds(state.player.posX, state.player.posY)) {
                        drawCircle(
                            color = tc.text,
                            radius = cellW * 2.6f,
                            center = Offset(
                                (state.player.posX - wild.originX) * cellW,
                                (state.player.posY - wild.originY) * cellH
                            )
                        )
                    }
                }
            }

            if (inWilderness) {
                item {
                    OutlinedButton(
                        onClick = { onFastTravel(townX, townY, state.townName) },
                        shape = RoundedCornerShape(0.dp),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) {
                        Text("[FAST TRAVEL -> ${state.townName.uppercase()} ($townX,$townY)]")
                    }
                }
            }

            items(state.dungeons) { d ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(tc.surfaceVariant)
                        .border(1.dp, tc.borderDim)
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (d.discovered) d.name else "Uncharted ${d.theme.displayName} (Tier ${d.dangerTier})",
                            style = MaterialTheme.typography.titleSmall,
                            color = if (d.bossDefeated) tc.tertiary else if (d.isFinalPit) tc.danger else tc.text
                        )
                        Text(
                            text = if (d.discovered) {
                                "Coords (${d.worldX},${d.worldY}) | Boss: ${d.bossName}" + if (d.bossDefeated) " [SLAIN]" else ""
                            } else {
                                "Coords (${d.worldX},${d.worldY}) -- venture outward to chart"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = tc.muted
                        )
                    }
                    if (d.discovered && inWilderness) {
                        Button(
                            onClick = { onFastTravel(d.worldX, d.worldY, d.name) },
                            shape = RoundedCornerShape(0.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = tc.secondary, contentColor = tc.bg),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("[GO]", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TownServicesDialog(
    state: GameState,
    onBuy: (Int) -> Unit,
    onSell: (String) -> Unit,
    onService: (TownService) -> Unit,
    onDismiss: () -> Unit
) {
    var tab by remember { mutableIntStateOf(0) }
    val tc = LocalTerminalColors.current

    OverlayShell(
        title = "${state.townName} Square",
        subtitle = "Purse: ${state.player.gold} gp",
        onDismiss = onDismiss
    ) {
        Column {
            TabRow(selectedTabIndex = tab, containerColor = tc.surface, contentColor = tc.primary) {
                Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("[SERVICES]") })
                Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("[BUY:${state.townStock.size}]") })
                Tab(selected = tab == 2, onClick = { tab = 2 }, text = { Text("[SELL]") })
            }
            Spacer(Modifier.height(10.dp))

            when (tab) {
                0 -> LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        ServiceCard("Tavern & Inn", "Rest to restore HP, MP, Food, Thirst, Fatigue & cure poison.", "15 gp") {
                            onService(TownService.INN)
                        }
                    }
                    item {
                        ServiceCard("Temple Healer", "Immediate blessing restoring full HP and purging toxins.", "20 gp") {
                            onService(TownService.HEALER)
                        }
                    }
                    item {
                        val unknowns = state.player.inventory.count { !it.identified }
                        ServiceCard("Town Sage Identify", "Identify all $unknowns unknown items in your pack.", "${unknowns * 10} gp") {
                            onService(TownService.SAGE)
                        }
                    }
                    item {
                        val stockDesc = buildList {
                            if (state.sandbox.miningSmithingEnabled) add("Pickaxes")
                            if (state.sandbox.soulEnchantingEnabled) add("Soul Gems")
                            add("Gear & Consumables")
                        }.joinToString(", ")
                        ServiceCard("Call Trade Caravan", "Refresh merchant stock ($stockDesc).", "FREE") {
                            onService(TownService.RESTOCK)
                        }
                    }
                }

                1 -> LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    itemsIndexed(state.townStock) { idx, listing ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(tc.surfaceVariant)
                                .border(1.dp, tc.borderDim)
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(listing.item.name, style = MaterialTheme.typography.titleSmall, color = rarityColor(listing.item.rarity))
                                Text(listing.item.lore.ifEmpty { listing.item.category.name }, style = MaterialTheme.typography.labelSmall, color = tc.muted)
                            }
                            Button(
                                onClick = { onBuy(idx) },
                                enabled = state.player.gold >= listing.price,
                                shape = RoundedCornerShape(0.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = tc.primary, contentColor = tc.bg),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("${listing.price} gp", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }

                2 -> LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (state.player.inventory.isEmpty()) {
                        item { Text("No items in pack to sell.", style = MaterialTheme.typography.bodyMedium, color = tc.muted) }
                    } else {
                        items(state.player.inventory, key = { it.id }) { item ->
                            val price = (item.valueGold / 2).coerceAtLeast(4)
                            val label = if (item.identified || item.templateKey in state.identifiedKeys) item.name else item.flavorName
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(tc.surfaceVariant)
                                    .border(1.dp, tc.borderDim)
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(label, style = MaterialTheme.typography.bodyMedium, color = tc.text, modifier = Modifier.weight(1f))
                                OutlinedButton(
                                    onClick = { onSell(item.id) },
                                    shape = RoundedCornerShape(0.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text("+$price gp", style = MaterialTheme.typography.labelMedium, color = tc.gold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ServiceCard(title: String, desc: String, cost: String, onClick: () -> Unit) {
    val tc = LocalTerminalColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(tc.surfaceVariant)
            .border(1.dp, tc.border)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = tc.primary)
            Text(desc, style = MaterialTheme.typography.bodyMedium, color = tc.muted)
        }
        Button(
            onClick = onClick,
            shape = RoundedCornerShape(0.dp),
            colors = ButtonDefaults.buttonColors(containerColor = tc.tertiary, contentColor = tc.bg),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
            modifier = Modifier.heightIn(min = 48.dp)
        ) {
            Text(cost, style = MaterialTheme.typography.labelMedium)
        }
    }
}
