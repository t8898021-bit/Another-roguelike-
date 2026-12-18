package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.game.engine.CraftRecipe
import com.example.game.engine.SurvivalCraftingEngine
import com.example.game.model.EnchantEffectType
import com.example.game.model.EnchantTrigger
import com.example.game.model.GameState
import com.example.game.model.Item
import com.example.game.model.ItemCategory
import com.example.game.model.SoulGemTier
import com.example.game.model.SurvivalSkill
import com.example.game.model.TileType
import com.example.ui.CraftLoreUiState
import com.example.ui.theme.LocalTerminalColors

private enum class WorkbenchTab(val label: String, val tag: String) {
    FORGE("[FORGE]", "craft_tab_forge"),
    CAMP("[CAMP]", "craft_tab_camp"),
    SOUL("[SOUL]", "craft_tab_enchant")
}

@Composable
fun CraftingAndEnchantOverlay(
    state: GameState,
    initialTab: Int,
    craftLoreUiState: CraftLoreUiState,
    onCraftRecipe: (String) -> Unit,
    onPitchCampfire: () -> Unit,
    onRestCampfire: () -> Unit,
    onEnchantItem: (
        targetItemId: String,
        soulGemId: String,
        trigger: EnchantTrigger,
        effects: List<EnchantEffectType>,
        customName: String
    ) -> Item?,
    onGenerateSageLore: (Item) -> Unit,
    onDismiss: () -> Unit
) {
    val tc = LocalTerminalColors.current
    val sb = state.sandbox

    val tabs = remember(sb) {
        buildList {
            if (sb.miningSmithingEnabled || sb.soulEnchantingEnabled) add(WorkbenchTab.FORGE)
            if (sb.foragingCampcraftEnabled) add(WorkbenchTab.CAMP)
            if (sb.soulEnchantingEnabled) add(WorkbenchTab.SOUL)
        }
    }

    val defaultTabIndex = remember(tabs, initialTab) {
        val target = when (initialTab) {
            1 -> WorkbenchTab.CAMP
            2 -> WorkbenchTab.SOUL
            else -> WorkbenchTab.FORGE
        }
        tabs.indexOf(target).let { if (it >= 0) it else 0 }
    }
    var selectedTab by remember(tabs, defaultTabIndex) { mutableIntStateOf(defaultTabIndex) }

    val smithLv = state.player.skillLevel(SurvivalSkill.SMITHING)
    val alchLv = state.player.skillLevel(SurvivalSkill.ALCHEMY)
    val enchLv = state.player.skillLevel(SurvivalSkill.ENCHANTING)

    OverlayShell(
        title = "Artisan Forge & Enchanter",
        subtitle = "Smith Lv $smithLv | Alch Lv $alchLv | Enchant Lv $enchLv",
        onDismiss = onDismiss
    ) {
        if (tabs.isEmpty()) {
            Text(
                text = "Mining, Campcraft, and Soul Enchanting are all disabled in this run's rules.",
                style = MaterialTheme.typography.bodyMedium,
                color = tc.muted,
                modifier = Modifier.padding(vertical = 16.dp)
            )
            return@OverlayShell
        }

        val activeTab = tabs.getOrElse(selectedTab) { tabs.first() }
        val filteredRecipes = remember(sb) { SurvivalCraftingEngine.recipesFor(sb) }

        Column(modifier = Modifier.fillMaxWidth()) {
            TabRow(
                selectedTabIndex = selectedTab.coerceIn(0, tabs.lastIndex),
                containerColor = tc.surface,
                contentColor = tc.primary
            ) {
                tabs.forEachIndexed { idx, tab ->
                    Tab(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        text = { Text(tab.label) },
                        modifier = Modifier.testTag(tab.tag)
                    )
                }
            }
            Spacer(Modifier.height(10.dp))

            when (activeTab) {
                WorkbenchTab.FORGE -> RecipeListTab(
                    state = state,
                    recipes = filteredRecipes.filter { it.category == "Smelt" || it.category == "Forge" },
                    onCraftRecipe = onCraftRecipe
                )
                WorkbenchTab.CAMP -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val standingOnFire = state.currentLevel.tileAt(state.player.posX, state.player.posY) == TileType.CAMPFIRE
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = onPitchCampfire,
                            shape = RoundedCornerShape(0.dp),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("workbench_pitch_camp")
                        ) {
                            Text("[PITCH FIRE]")
                        }
                        Button(
                            onClick = onRestCampfire,
                            enabled = standingOnFire,
                            shape = RoundedCornerShape(0.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = tc.tertiary, contentColor = tc.bg),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("workbench_rest_camp")
                        ) {
                            Text("[WARM & REST]")
                        }
                    }
                    RecipeListTab(
                        state = state,
                        recipes = filteredRecipes.filter { it.category == "Campfire" || it.category == "Alchemy" },
                        onCraftRecipe = onCraftRecipe
                    )
                }
                WorkbenchTab.SOUL -> MorrowindEnchanterTab(
                    state = state,
                    craftLoreUiState = craftLoreUiState,
                    onEnchantItem = onEnchantItem,
                    onGenerateSageLore = onGenerateSageLore
                )
            }
        }
    }
}

@Composable
private fun RecipeListTab(
    state: GameState,
    recipes: List<CraftRecipe>,
    onCraftRecipe: (String) -> Unit
) {
    val tc = LocalTerminalColors.current
    LazyColumn(
        modifier = Modifier.fillMaxWidth().heightIn(max = 390.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(recipes, key = { it.id }) { r ->
            val haveSkill = state.player.skillLevel(r.requiredSkill) >= r.minSkillLevel
            val haveMats = r.costItems.all { (key, req) ->
                state.player.inventory.filter { it.templateKey == key }.sumOf { it.quantity } >= req
            }
            val canCraft = haveSkill && haveMats
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(tc.surfaceVariant)
                    .border(1.dp, if (canCraft) tc.primary else tc.borderDim)
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(r.title, style = MaterialTheme.typography.titleSmall, color = if (canCraft) tc.primary else tc.text)
                    Text(
                        text = "${r.requirementsText} | ${r.requiredSkill.displayName} Lv ${r.minSkillLevel}+",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (haveSkill) tc.secondary else tc.danger
                    )
                    Text(r.outputNote, style = MaterialTheme.typography.bodySmall, color = tc.muted)
                }
                Button(
                    onClick = { onCraftRecipe(r.id) },
                    enabled = canCraft,
                    shape = RoundedCornerShape(0.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = tc.primary, contentColor = tc.bg),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    modifier = Modifier.heightIn(min = 48.dp).testTag("craft_btn_${r.id}")
                ) {
                    Text("[CRAFT]", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
private fun MorrowindEnchanterTab(
    state: GameState,
    craftLoreUiState: CraftLoreUiState,
    onEnchantItem: (
        targetItemId: String,
        soulGemId: String,
        trigger: EnchantTrigger,
        effects: List<EnchantEffectType>,
        customName: String
    ) -> Item?,
    onGenerateSageLore: (Item) -> Unit
) {
    val tc = LocalTerminalColors.current

    val enchantableGear = remember(state.player.inventory) {
        state.player.inventory.filter { it.equipSlot != null && it.enchantTrigger == EnchantTrigger.NONE }
    }
    val filledGems = remember(state.player.inventory) {
        state.player.inventory.filter { it.category == ItemCategory.SOUL_GEM && it.trappedSoulPower > 0 }
    }
    val customGearInPackOrEquipped = remember(state.player.inventory, state.player.equipment) {
        (state.player.inventory + state.player.equipment.values).filter { it.isCustomCrafted }
    }

    var selectedItemId by remember(enchantableGear) { mutableStateOf(enchantableGear.firstOrNull()?.id) }
    var selectedGemId by remember(filledGems) { mutableStateOf(filledGems.firstOrNull()?.id) }
    var trigger by remember { mutableStateOf(EnchantTrigger.ON_STRIKE) }
    val pickedEffects = remember { mutableStateListOf(EnchantEffectType.FIRE_BRAND) }
    var customName by remember { mutableStateOf("") }
    var lastEnchantedItem by remember { mutableStateOf<Item?>(null) }

    val selectedItem = enchantableGear.find { it.id == selectedItemId }
    val selectedGem = filledGems.find { it.id == selectedGemId }

    LazyColumn(
        modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text(
                text = "1. Select Unenchanted Equipment (${enchantableGear.size})",
                style = MaterialTheme.typography.titleSmall,
                color = tc.primary
            )
            if (enchantableGear.isEmpty()) {
                Text("Forge or carry unenchanted gear in your pack.", style = MaterialTheme.typography.bodySmall, color = tc.muted)
            } else {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(enchantableGear, key = { it.id }) { item ->
                        FilterChip(
                            selected = selectedItemId == item.id,
                            onClick = { selectedItemId = item.id },
                            label = { Text("${item.name} (${item.material.enchantCapacity}c)") },
                            shape = RoundedCornerShape(0.dp)
                        )
                    }
                }
            }
        }

        item {
            Text(
                text = "2. Select Filled Soul Gem (${filledGems.size})",
                style = MaterialTheme.typography.titleSmall,
                color = tc.secondary
            )
            if (filledGems.isEmpty()) {
                Text(
                    "No filled Soul Gems! Cast Soul Trap on monsters before slaying them.",
                    style = MaterialTheme.typography.bodySmall,
                    color = tc.danger
                )
            } else {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(filledGems, key = { it.id }) { gem ->
                        FilterChip(
                            selected = selectedGemId == gem.id,
                            onClick = { selectedGemId = gem.id },
                            label = { Text("${gem.trappedSoulName} (${gem.trappedSoulPower}p)") },
                            shape = RoundedCornerShape(0.dp)
                        )
                    }
                }
            }
        }

        item {
            Text("3. Casting Trigger", style = MaterialTheme.typography.titleSmall, color = tc.tertiary)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(EnchantTrigger.ON_STRIKE, EnchantTrigger.ON_USE, EnchantTrigger.CONSTANT).forEach { trig ->
                    val enabled = trig != EnchantTrigger.CONSTANT ||
                        (selectedGem?.soulGemTier?.ordinal ?: 0) >= SoulGemTier.GREATER.ordinal
                    FilterChip(
                        selected = trigger == trig,
                        enabled = enabled,
                        onClick = {
                            trigger = trig
                            if (trig == EnchantTrigger.CONSTANT) {
                                val valid = pickedEffects.filter { it.allowConstant }
                                pickedEffects.clear()
                                if (valid.isNotEmpty()) pickedEffects.addAll(valid) else pickedEffects.add(EnchantEffectType.FORTIFY_STR)
                            }
                        },
                        label = {
                            Text(
                                when (trig) {
                                    EnchantTrigger.ON_STRIKE -> "On Strike"
                                    EnchantTrigger.ON_USE -> "On Use"
                                    EnchantTrigger.CONSTANT -> "Constant*"
                                    EnchantTrigger.NONE -> "None"
                                }
                            )
                        },
                        shape = RoundedCornerShape(0.dp),
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = tc.mythic.copy(alpha = 0.25f))
                    )
                }
            }
            Text(
                text = "*Constant Effect requires Greater or Grand Soul Gem.",
                style = MaterialTheme.typography.labelSmall,
                color = tc.muted
            )
        }

        item {
            Text("4. Enchant Effects (Max 2)", style = MaterialTheme.typography.titleSmall, color = tc.gold)
            val availableEffects = EnchantEffectType.entries.filter {
                trigger != EnchantTrigger.CONSTANT || it.allowConstant
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(availableEffects) { eff ->
                    val active = eff in pickedEffects
                    FilterChip(
                        selected = active,
                        onClick = {
                            if (active && pickedEffects.size > 1) pickedEffects.remove(eff)
                            else if (!active && pickedEffects.size < 2) pickedEffects.add(eff)
                        },
                        label = { Text("${eff.displayName} (${eff.baseCost}c)") },
                        shape = RoundedCornerShape(0.dp)
                    )
                }
            }
        }

        item {
            OutlinedTextField(
                value = customName,
                onValueChange = { customName = it.take(40) },
                label = { Text("Custom Relic Name (optional)") },
                singleLine = true,
                shape = RoundedCornerShape(0.dp),
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (selectedItem != null && selectedGem != null) {
            val (cost, chance) = SurvivalCraftingEngine.enchantPreviewChance(
                state = state,
                targetItem = selectedItem,
                soulGem = selectedGem,
                trigger = trigger,
                effects = pickedEffects.toList()
            )
            val cap = SurvivalCraftingEngine.enchantCapacityFor(selectedItem, selectedGem)
            val fits = cost <= cap

            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(tc.surfaceVariant)
                        .border(1.dp, if (fits) tc.secondary else tc.danger)
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(
                            text = "Capacity: $cost / $cap",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (fits) tc.secondary else tc.danger
                        )
                        Text(
                            text = "Success Odds: $chance%",
                            style = MaterialTheme.typography.labelMedium,
                            color = tc.gold
                        )
                    }
                    Button(
                        onClick = {
                            val result = onEnchantItem(
                                selectedItem.id,
                                selectedGem.id,
                                trigger,
                                pickedEffects.toList(),
                                customName
                            )
                            if (result != null) {
                                lastEnchantedItem = result
                                customName = ""
                            }
                        },
                        enabled = fits && pickedEffects.isNotEmpty(),
                        shape = RoundedCornerShape(0.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = tc.mythic, contentColor = tc.bg),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("bind_soul_enchant_button")
                    ) {
                        Text("[BIND SOUL & ENCHANT]", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        val loreCandidates = (listOfNotNull(lastEnchantedItem) + customGearInPackOrEquipped).distinctBy { it.id }
        if (loreCandidates.isNotEmpty()) {
            item {
                Text("Custom Gear Lore (Town Sage)", style = MaterialTheme.typography.titleSmall, color = tc.mythic)
            }
            items(loreCandidates.take(4), key = { it.id }) { customItem ->
                val justInscribed = craftLoreUiState is CraftLoreUiState.Success && craftLoreUiState.itemId == customItem.id
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(tc.surfaceVariant)
                        .border(1.dp, tc.mythic.copy(alpha = 0.55f))
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(customItem.name, style = MaterialTheme.typography.titleSmall, color = rarityColor(customItem.rarity))
                        Text(customItem.lore, style = MaterialTheme.typography.bodySmall, color = tc.muted)
                    }
                    OutlinedButton(
                        onClick = { onGenerateSageLore(customItem) },
                        shape = RoundedCornerShape(0.dp),
                        modifier = Modifier.heightIn(min = 48.dp).testTag("inscribe_sage_lore_${customItem.id}")
                    ) {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (justInscribed) "[RE-ROLL]" else "[INSCRIBE]")
                    }
                }
            }
        }
    }
}
