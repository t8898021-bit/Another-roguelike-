package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.unit.dp
import com.example.game.model.GameState
import com.example.ui.OracleMessage
import com.example.ui.OracleUiState
import com.example.ui.ProphecyUiState
import com.example.ui.theme.LocalTerminalColors

@Composable
fun OracleDialog(
    state: GameState,
    oracleUiState: OracleUiState,
    prophecyUiState: ProphecyUiState,
    messages: List<OracleMessage>,
    onAskOracle: (String) -> Unit,
    onDivineProphecy: () -> Unit,
    onClearOracle: () -> Unit,
    onDismiss: () -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var promptText by remember { mutableStateOf("") }
    val tc = LocalTerminalColors.current

    val quickPrompts = remember(state.currentLevel.levelId, state.turnCount) {
        listOf(
            "Threats" to "Assess visible monsters and my combat readiness.",
            "Bosses" to "Which dungeon bosses and depths remain ahead?",
            "Souls" to "How are my soul gems and enchanting setup?",
            "Crafting" to "Summarize my mining, foraging, and campfire options."
        )
    }

    OverlayShell(
        title = "Town Sage (Offline)",
        subtitle = "${state.player.name} | ${state.currentLevel.title}",
        onDismiss = onDismiss
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = tc.surface,
                contentColor = tc.mythic,
                indicator = { tabPositions ->
                    TabRowDefaults.SecondaryIndicator(
                        modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                        color = tc.mythic
                    )
                }
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("[ASK SAGE]") },
                    modifier = Modifier.testTag("oracle_tab_chat")
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("[PROPHECY]") },
                    modifier = Modifier.testTag("oracle_tab_prophecy")
                )
            }

            Spacer(Modifier.height(10.dp))

            if (selectedTab == 0) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    LazyRow(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(quickPrompts) { (label, fullPrompt) ->
                            AssistChip(
                                onClick = { onAskOracle(fullPrompt) },
                                label = { Text("[$label]", style = MaterialTheme.typography.labelMedium) },
                                shape = RoundedCornerShape(0.dp),
                                colors = AssistChipDefaults.assistChipColors(
                                    containerColor = tc.surfaceVariant,
                                    labelColor = tc.secondary
                                ),
                                modifier = Modifier.heightIn(min = 48.dp).testTag("oracle_quick_${label.lowercase()}")
                            )
                        }
                    }
                    if (messages.isNotEmpty()) {
                        IconButton(
                            onClick = onClearOracle,
                            modifier = Modifier.size(48.dp).testTag("oracle_clear_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = "Clear sage log",
                                tint = tc.muted
                            )
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 180.dp, max = 300.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(vertical = 4.dp)
                ) {
                    if (messages.isEmpty() && oracleUiState is OracleUiState.Idle) {
                        item {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(tc.surfaceVariant)
                                    .border(1.dp, tc.mythic.copy(alpha = 0.55f))
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "+-- OFFLINE SAGE CHRONICLE --+",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = tc.mythic
                                )
                                Text(
                                    text = "Ask about 'threats', 'bosses', 'souls', or 'crafting' for live procedural guidance based on your pack and active run rules.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = tc.muted
                                )
                            }
                        }
                    }

                    items(messages, key = { it.id }) { msg ->
                        val border = if (msg.isUser) tc.primary else tc.border
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(if (msg.isUser) tc.primary.copy(alpha = 0.12f) else tc.surfaceVariant)
                                .border(1.dp, border)
                                .padding(10.dp)
                        ) {
                            Text(
                                text = if (msg.isUser) "> ${state.player.name.uppercase()}" else "< TOWN SAGE",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (msg.isUser) tc.primary else tc.mythic
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = msg.text,
                                style = MaterialTheme.typography.bodyMedium,
                                color = tc.text
                            )
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = promptText,
                        onValueChange = { promptText = it.take(240) },
                        placeholder = { Text("Ask Town Sage...") },
                        singleLine = true,
                        shape = RoundedCornerShape(0.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = tc.mythic,
                            unfocusedBorderColor = tc.border
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("oracle_prompt_input")
                    )
                    Button(
                        onClick = {
                            val q = promptText.trim()
                            if (q.isNotEmpty()) {
                                promptText = ""
                                onAskOracle(q)
                            }
                        },
                        enabled = promptText.isNotBlank(),
                        shape = RoundedCornerShape(0.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = tc.mythic, contentColor = tc.bg),
                        contentPadding = PaddingValues(horizontal = 14.dp),
                        modifier = Modifier
                            .height(52.dp)
                            .testTag("oracle_send_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Ask Town Sage"
                        )
                    }
                }
            } else {
                ProphecyTabContent(
                    prophecyUiState = prophecyUiState,
                    onDivineProphecy = onDivineProphecy
                )
            }
        }
    }
}

@Composable
private fun ProphecyTabContent(
    prophecyUiState: ProphecyUiState,
    onDivineProphecy: () -> Unit
) {
    val tc = LocalTerminalColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 240.dp, max = 360.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Draw a seeded tactical omen tailored to your current level, active modules, and uncharted citadels.",
            style = MaterialTheme.typography.bodyMedium,
            color = tc.muted
        )

        Button(
            onClick = onDivineProphecy,
            shape = RoundedCornerShape(0.dp),
            colors = ButtonDefaults.buttonColors(containerColor = tc.gold, contentColor = tc.bg),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("oracle_prophecy_button")
        ) {
            Icon(Icons.Filled.AutoAwesome, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("[DIVINE BOUNTY]", fontWeight = FontWeight.Bold)
        }

        when (prophecyUiState) {
            is ProphecyUiState.Idle -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(tc.surfaceVariant)
                        .border(1.dp, tc.border)
                        .padding(18.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No omen drawn for this turn yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = tc.muted
                    )
                }
            }

            is ProphecyUiState.Success -> {
                val p = prophecyUiState.prophecy
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(tc.surfaceVariant)
                        .border(1.dp, tc.gold)
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = p.questTitle,
                            style = MaterialTheme.typography.titleMedium,
                            color = tc.gold,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "Depth ${p.recommendedDepth}",
                            style = MaterialTheme.typography.labelMedium,
                            color = tc.secondary
                        )
                    }
                    Text(p.omenSummary, style = MaterialTheme.typography.bodyMedium, color = tc.text)
                    Text("Tactic: ${p.tacticalTip}", style = MaterialTheme.typography.bodySmall, color = tc.tertiary)
                    Text(p.blessingFlavor, style = MaterialTheme.typography.labelMedium, color = tc.mythic)
                }
            }

            else -> {}
        }
    }
}
