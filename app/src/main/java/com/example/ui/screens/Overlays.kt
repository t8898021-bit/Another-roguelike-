package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.data.AsciiPalette
import com.example.game.engine.CombatResolver
import com.example.game.engine.TownAndSkillsEngine
import com.example.game.model.EnchantTrigger
import com.example.game.model.EquipSlot
import com.example.game.model.GameState
import com.example.game.model.Item
import com.example.game.model.ItemCategory
import com.example.game.model.ItemRarity
import com.example.game.model.LogCategory
import com.example.game.model.SurvivalSkill
import com.example.game.model.TileType
import com.example.ui.theme.LocalAsciiPalette
import com.example.ui.theme.LocalTerminalColors
import com.example.ui.theme.MythicViolet
import com.example.ui.theme.RareAzure
import com.example.ui.theme.UncommonJade

@Composable
fun rarityColor(rarity: ItemRarity): Color {
    val palette = LocalAsciiPalette.current
    val tc = LocalTerminalColors.current
    return when (palette) {
        AsciiPalette.VIVID -> when (rarity) {
            ItemRarity.COMMON -> tc.text
            ItemRarity.UNCOMMON -> UncommonJade
            ItemRarity.RARE -> RareAzure
            ItemRarity.EPIC -> Color(0xFFFF8C42)
            ItemRarity.MYTHIC -> MythicViolet
        }
        AsciiPalette.AMBER, AsciiPalette.GREEN -> when (rarity) {
            ItemRarity.COMMON -> tc.text
            ItemRarity.UNCOMMON -> tc.tertiary
            ItemRarity.RARE -> tc.secondary
            ItemRarity.EPIC -> tc.primary
            ItemRarity.MYTHIC -> tc.gold
        }
    }
}

@Composable
fun OverlayShell(
    title: String,
    subtitle: String? = null,
    onDismiss: () -> Unit,
    content: @Composable () -> Unit
) {
    val tc = LocalTerminalColors.current
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            color = tc.bg,
            shape = RoundedCornerShape(0.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 620.dp)
                .border(1.dp, tc.border)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "+-- ${title.uppercase()} --+",
                            style = MaterialTheme.typography.headlineSmall,
                            color = tc.primary
                        )
                        if (subtitle != null) {
                            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = tc.muted)
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(48.dp).testTag("close_overlay_button")
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = "Close", tint = tc.text)
                    }
                }
                HorizontalDivider(color = tc.border, modifier = Modifier.padding(vertical = 8.dp))
                content()
            }
        }
    }
}

@Composable
fun InventoryDialog(
    state: GameState,
    onUseOrEquip: (String) -> Unit,
    onDrop: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val tc = LocalTerminalColors.current
    OverlayShell(
        title = "Pack & Equipment",
        subtitle = "${state.player.gold} gp | ${state.player.inventory.size} items",
        onDismiss = onDismiss
    ) {
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(bottom = 8.dp)
        ) {
            item { Text("[EQUIPPED GEAR]", style = MaterialTheme.typography.titleSmall, color = tc.secondary) }
            items(EquipSlot.entries) { slot ->
                val eq = state.player.equipment[slot.name]
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(tc.surfaceVariant)
                        .border(1.dp, tc.borderDim)
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(slot.name, style = MaterialTheme.typography.labelMedium, color = tc.muted, modifier = Modifier.width(68.dp))
                    if (eq != null) {
                        Text(eq.name, style = MaterialTheme.typography.bodyMedium, color = rarityColor(eq.rarity), modifier = Modifier.weight(1f))
                        Text(itemStatBadge(eq), style = MaterialTheme.typography.labelSmall, color = tc.primary)
                    } else {
                        Text("<empty>", style = MaterialTheme.typography.bodyMedium, color = tc.muted.copy(alpha = 0.55f), modifier = Modifier.weight(1f))
                    }
                }
            }

            item {
                Spacer(Modifier.height(6.dp))
                Text("[BACKPACK]", style = MaterialTheme.typography.titleSmall, color = tc.primary)
            }

            if (state.player.inventory.isEmpty()) {
                item { Text("Your pack is empty.", style = MaterialTheme.typography.bodyMedium, color = tc.muted) }
            } else {
                items(state.player.inventory, key = { it.id }) { item ->
                    val known = item.identified || item.templateKey in state.identifiedKeys
                    val displayName = if (known) item.name else item.flavorName
                    val actionLabel = when {
                        item.equipSlot != null -> "EQUIP"
                        item.category == ItemCategory.POTION -> "QUAFF"
                        item.category == ItemCategory.SCROLL -> "READ"
                        item.category == ItemCategory.WAND -> "ZAP"
                        item.category == ItemCategory.FOOD -> "EAT"
                        item.category == ItemCategory.SOUL_GEM -> if (item.trappedSoulPower > 0) "CHARGE" else "GEM"
                        item.category == ItemCategory.ORE || item.category == ItemCategory.INGOT ||
                            item.category == ItemCategory.HERB || item.category == ItemCategory.TIMBER -> "MAT"
                        else -> "USE"
                    }
                    val usable = item.category !in setOf(
                        ItemCategory.ORE,
                        ItemCategory.INGOT,
                        ItemCategory.HERB,
                        ItemCategory.TIMBER,
                        ItemCategory.PICKAXE
                    ) && !(item.category == ItemCategory.SOUL_GEM && item.trappedSoulPower <= 0)

                    Card(
                        colors = CardDefaults.cardColors(containerColor = tc.surfaceVariant),
                        shape = RoundedCornerShape(0.dp),
                        border = BorderStroke(1.dp, rarityColor(item.rarity).copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (item.quantity > 1) "$displayName (x${item.quantity})" else displayName,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (known) rarityColor(item.rarity) else tc.secondary
                                )
                                val sub = if (known) {
                                    listOfNotNull(
                                        itemStatBadge(item).takeIf { it.isNotEmpty() },
                                        item.lore.takeIf { it.isNotEmpty() }
                                    ).joinToString(" | ")
                                } else {
                                    "Unidentified ${item.category.name.lowercase()} -- use or visit Town Sage"
                                }
                                if (sub.isNotEmpty()) {
                                    Text(sub, style = MaterialTheme.typography.labelSmall, color = tc.muted)
                                }
                            }
                            if (usable) {
                                Button(
                                    onClick = { onUseOrEquip(item.id) },
                                    shape = RoundedCornerShape(0.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = tc.primary, contentColor = tc.bg),
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text("[$actionLabel]", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                            IconButton(onClick = { onDrop(item.id) }, modifier = Modifier.size(48.dp)) {
                                Icon(Icons.Filled.DeleteOutline, contentDescription = "Drop", tint = tc.muted, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun itemStatBadge(item: Item): String {
    val parts = mutableListOf<String>()
    if (item.maxDmg > 0) parts += "${item.minDmg}-${item.maxDmg} dmg"
    if (item.acBonus > 0) parts += "+${item.acBonus} AC"
    if (item.lightRadius > 0) parts += "Light ${item.lightRadius}"
    if (item.speedBonus != 0) parts += "Spd +${item.speedBonus}"
    if (item.maxCharges > 0) parts += "${item.charges}/${item.maxCharges} chg"
    if (item.enchantTrigger != EnchantTrigger.NONE) {
        parts += if (item.enchantMaxCharge > 0) "${item.enchantCharge}/${item.enchantMaxCharge} soul" else "Constant"
    }
    if (item.trappedSoulPower > 0) parts += "Soul: ${item.trappedSoulName} (${item.trappedSoulPower}p)"
    if (item.slayTag.isNotEmpty()) parts += "Slay ${item.slayTag}"
    return parts.joinToString(", ")
}

@Composable
fun CharacterSheetDialog(state: GameState, onDismiss: () -> Unit) {
    val p = state.player
    val d = CombatResolver.computeDerived(p, state.currentLevel.isWilderness)
    val tc = LocalTerminalColors.current
    OverlayShell(
        title = p.name,
        subtitle = "Lv ${p.level} ${p.race.displayName} ${p.heroClass.displayName} | ${p.trait.name} [${state.sandbox.modeLabel()}]",
        onDismiss = onDismiss
    ) {
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                Text("XP: ${p.xp}/${p.nextLevelXp}  |  Score: ${state.score}  |  Kills: ${p.kills}", style = MaterialTheme.typography.bodyMedium, color = tc.gold)
                Text("Seed: ${state.seedLabel}  |  Max Depth: ${state.maxDepthReached}", style = MaterialTheme.typography.labelSmall, color = tc.muted)
            }
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MiniStat("STR", p.stats.str, Modifier.weight(1f))
                    MiniStat("INT", p.stats.intel, Modifier.weight(1f))
                    MiniStat("WIS", p.stats.wis, Modifier.weight(1f))
                    MiniStat("DEX", p.stats.dex, Modifier.weight(1f))
                    MiniStat("CON", p.stats.con, Modifier.weight(1f))
                    MiniStat("CHR", p.stats.chr, Modifier.weight(1f))
                }
            }
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(tc.surfaceVariant)
                        .border(1.dp, tc.border)
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text("[COMBAT READINESS]", style = MaterialTheme.typography.titleSmall, color = tc.primary)
                    Text("Melee Damage: ${d.meleeMin}-${d.meleeMax} (+${d.meleeHit} Hit)", style = MaterialTheme.typography.bodyMedium, color = tc.text)
                    Text(
                        if (d.bowMax > 0) "Ranged Bow: ${d.bowMin}-${d.bowMax} (+${d.bowHit} Hit)" else "Ranged Bow: None equipped",
                        style = MaterialTheme.typography.bodyMedium,
                        color = tc.text
                    )
                    Text("AC: ${d.ac}  |  Speed: ${d.speed}  |  Light: ${d.lightRadius}", style = MaterialTheme.typography.bodyMedium, color = tc.secondary)
                }
            }
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(tc.surfaceVariant)
                        .border(1.dp, tc.border)
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text("[PROFICIENCY SKILLS]", style = MaterialTheme.typography.titleSmall, color = tc.tertiary)
                    SurvivalSkill.entries.forEach { sk ->
                        val prog = p.skills[sk.name]
                        val lv = prog?.level ?: 1
                        val xp = prog?.xp ?: 0
                        Text("${sk.displayName}: Lv $lv ($xp/${lv * 30} XP)", style = MaterialTheme.typography.labelMedium, color = tc.text)
                    }
                }
            }
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(tc.surfaceVariant)
                        .border(1.dp, tc.border)
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text("[CHAOS MUTATIONS & RESISTANCES]", style = MaterialTheme.typography.titleSmall, color = tc.mythic)
                    val resList = listOfNotNull(
                        "Fire".takeIf { d.resistFire },
                        "Frost".takeIf { d.resistFrost },
                        "Poison".takeIf { d.resistPoison },
                        "Shadow".takeIf { d.resistShadow }
                    )
                    Text(
                        text = "Resists: " + if (resList.isEmpty()) "None active" else resList.joinToString(", "),
                        style = MaterialTheme.typography.bodyMedium,
                        color = tc.text
                    )
                    if (!state.sandbox.chaosMutationsEnabled) {
                        Text("Chaos Mutations are toggled OFF for this run.", style = MaterialTheme.typography.bodySmall, color = tc.muted)
                    } else if (p.mutations.isEmpty()) {
                        Text("Mutations: None yet (seek Chaos Altars & Abyssal Horrors).", style = MaterialTheme.typography.bodySmall, color = tc.muted)
                    } else {
                        p.mutations.forEach { m ->
                            Text("* ${m.title}: ${m.summary}", style = MaterialTheme.typography.labelSmall, color = tc.mythic)
                        }
                    }
                }
            }
            item {
                Text("Birth Trait: ${p.trait.description}", style = MaterialTheme.typography.bodyMedium, color = tc.muted)
            }
        }
    }
}

@Composable
private fun MiniStat(label: String, value: Int, modifier: Modifier = Modifier) {
    val tc = LocalTerminalColors.current
    Column(
        modifier = modifier
            .background(tc.surfaceVariant)
            .border(1.dp, tc.borderDim)
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = tc.muted)
        Text("$value", style = MaterialTheme.typography.titleSmall, color = tc.text)
    }
}

@Composable
fun SkillsDialog(
    state: GameState,
    onSelectSkill: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val skills = TownAndSkillsEngine.skillsFor(state.player.heroClass, state.sandbox)
    val tc = LocalTerminalColors.current
    OverlayShell(
        title = state.player.heroClass.skillTitle,
        subtitle = "MP: ${state.player.mp}/${state.player.maxMp} | Food: ${state.player.food / 10}%",
        onDismiss = onDismiss
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            skills.forEach { spec ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(tc.surfaceVariant)
                        .border(1.dp, tc.border)
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(spec.name, style = MaterialTheme.typography.titleSmall, color = tc.secondary)
                        Text(
                            if (spec.mpCost > 0) "${spec.mpCost} MP" else "25 Food",
                            style = MaterialTheme.typography.labelMedium,
                            color = tc.primary
                        )
                    }
                    Text(spec.description, style = MaterialTheme.typography.bodyMedium, color = tc.muted)
                    Button(
                        onClick = { onSelectSkill(spec.index) },
                        shape = RoundedCornerShape(0.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = tc.secondary, contentColor = tc.bg),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) {
                        Text(if (spec.needsTarget) "[AIM & CAST]" else "[ACTIVATE]")
                    }
                }
            }
        }
    }
}

@Composable
fun ChronicleDialog(state: GameState, onDismiss: () -> Unit) {
    val tc = LocalTerminalColors.current
    OverlayShell(title = "Expedition Chronicle", subtitle = "Turn ${state.turnCount}", onDismiss = onDismiss) {
        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(state.logs) { entry ->
                val col = when (entry.category) {
                    LogCategory.COMBAT -> tc.primary
                    LogCategory.DANGER -> tc.danger
                    LogCategory.LOOT -> tc.tertiary
                    LogCategory.LORE -> tc.secondary
                    LogCategory.LEVEL_UP -> tc.gold
                    LogCategory.SYSTEM -> tc.muted
                }
                Text("[T${entry.turn}] ${entry.text}", style = MaterialTheme.typography.bodySmall, color = col)
            }
        }
    }
}

@Composable
fun InspectDialog(state: GameState, x: Int, y: Int, onDismiss: () -> Unit) {
    val level = state.currentLevel
    val monster = if (level.isVisible(x, y)) level.monsters.find { it.posX == x && it.posY == y } else null
    val items = level.groundItems.filter { it.posX == x && it.posY == y }
    val tile = level.tileAt(x, y)
    val biome = level.biomeAt(x, y)
    val tc = LocalTerminalColors.current

    OverlayShell(title = "Tactical Inspection", subtitle = "Coords ($x, $y)", onDismiss = onDismiss) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (monster != null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(tc.surfaceVariant)
                        .border(1.dp, tc.border)
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text("${monster.name} [${monster.glyph}]", style = MaterialTheme.typography.titleMedium, color = tc.primary)
                    Text("HP: ${monster.hp}/${monster.maxHp} | AC: ${monster.ac} | Soul Power: ${monster.soulPower}", style = MaterialTheme.typography.bodyMedium, color = tc.text)
                    Text("Attack: ${monster.minDmg}-${monster.maxDmg} dmg | Ability: ${monster.ability.name}", style = MaterialTheme.typography.bodyMedium, color = tc.secondary)
                    if (monster.tags.isNotEmpty()) {
                        Text("Traits: ${monster.tags.joinToString(", ")}", style = MaterialTheme.typography.labelSmall, color = tc.muted)
                    }
                }
            }
            if (items.isNotEmpty()) {
                items.forEach { item ->
                    val known = item.identified || item.templateKey in state.identifiedKeys
                    Text(
                        text = "Item: ${if (known) item.name else item.flavorName}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = rarityColor(item.rarity)
                    )
                }
            }
            val dungeonHere = if (tile == TileType.DUNGEON_ENTRANCE) {
                val id = level.entranceMapping["$x,$y"]
                state.dungeons.find { it.id == id }
            } else null

            if (dungeonHere != null) {
                Text(
                    text = "${dungeonHere.name} (Tier ${dungeonHere.dangerTier}, Boss: ${dungeonHere.bossName})",
                    style = MaterialTheme.typography.titleSmall,
                    color = tc.mythic
                )
            } else {
                Text("Terrain: ${tile.label} | ${if (level.isWilderness) biome.displayName else level.title}", style = MaterialTheme.typography.bodyMedium, color = tc.muted)
            }
        }
    }
}

@Composable
fun GuideDialog(state: GameState, onDismiss: () -> Unit) {
    val tc = LocalTerminalColors.current
    val sb = state.sandbox
    OverlayShell(title = "ASCII Field Guide", subtitle = "Glyphs, Tactics & Active Modules", onDismiss = onDismiss) {
        LazyColumn(verticalArrangement = Arrangement.spacedBy(7.dp)) {
            item { Text("@  Hero   #  Wall/Secret   +  Door   >  Down/Gate   <  Up", style = MaterialTheme.typography.bodySmall, color = tc.text) }
            item { Text("*  Ore Vein   \"  Herbs   t  Timber   ,  Fungi/Grass", style = MaterialTheme.typography.bodySmall, color = tc.tertiary) }
            item { Text("^  Campfire/Peaks/Traps   &  Anvil/Shrine/Altar   S  Sage", style = MaterialTheme.typography.bodySmall, color = tc.primary) }
            item { Text("=  Enchanter/Ring   $  Cache/Soul Gem   (  Pickaxe", style = MaterialTheme.typography.bodySmall, color = tc.secondary) }
            item { Text("!  Potion   ?  Scroll   /  Weapon   [  Armor   -  Wand", style = MaterialTheme.typography.bodySmall, color = tc.gold) }
            item {
                HorizontalDivider(color = tc.border, modifier = Modifier.padding(vertical = 4.dp))
                val activeList = buildList {
                    if (sb.miningSmithingEnabled) add("Mining & Smithing")
                    if (sb.foragingCampcraftEnabled) add("Foraging & Campcraft")
                    if (sb.soulEnchantingEnabled) add("Soul-Trapping & Enchanting")
                    if (sb.chaosMutationsEnabled) add("Chaos Mutations")
                    if (sb.specialVaultsEnabled) add("Special Angband Vaults")
                    if (sb.survivalNeedsEnabled) add("Survival Meters")
                    if (sb.infiniteScalingEnabled) add("Endless World & Depths")
                    if (sb.permadeathEnabled) add("Permadeath")
                }.joinToString(", ")
                Text(
                    text = "Active Modules (${sb.modeLabel()}): ${activeList.ifEmpty { "Core Roguelike Only" }}\n\n" +
                        "Walk past chunk edges to stream terrain, search suspicious '#' walls for secrets, and visit Town Sage ('S') anytime offline.",
                    style = MaterialTheme.typography.bodySmall,
                    color = tc.text
                )
            }
        }
    }
}

@Composable
fun RunEndDialog(
    state: GameState,
    onReturnToTitle: () -> Unit,
    onPlayAgain: () -> Unit,
    onReviveAdventure: () -> Unit = {}
) {
    val tc = LocalTerminalColors.current
    val accent = if (state.victory) tc.gold else tc.danger
    Dialog(onDismissRequest = {}) {
        Surface(
            color = tc.bg,
            shape = RoundedCornerShape(0.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, accent)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = if (state.victory) "+== LORD OF ANGBAND SLAIN! ==+" else "+== TOMBSTONE: ${state.player.name.uppercase()} ==+",
                    style = MaterialTheme.typography.titleMedium,
                    color = accent
                )
                Text(
                    text = if (state.victory) "You conquered the Pit of Angband and brought dawn back to the Wilds!" else state.deathCause,
                    style = MaterialTheme.typography.bodyLarge,
                    color = tc.text
                )
                Text(
                    text = "Lv ${state.player.level} ${state.player.race.displayName} ${state.player.heroClass.displayName} [${state.sandbox.modeLabel()}]",
                    style = MaterialTheme.typography.bodyMedium,
                    color = tc.muted
                )
                Text(
                    text = "Score: ${state.score}  |  Max Depth: ${state.maxDepthReached}  |  Kills: ${state.player.kills}",
                    style = MaterialTheme.typography.titleSmall,
                    color = tc.primary
                )
                Text("Seed: ${state.seedLabel}", style = MaterialTheme.typography.labelSmall, color = tc.muted)
                Spacer(Modifier.height(6.dp))
                if (!state.sandbox.permadeathEnabled && !state.victory) {
                    Button(
                        onClick = onReviveAdventure,
                        shape = RoundedCornerShape(0.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = tc.tertiary, contentColor = tc.bg),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("adventure_revive_button")
                    ) {
                        Text("[RESPAWN IN ${state.townName.uppercase()}]", fontWeight = FontWeight.Bold)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = onReturnToTitle,
                        shape = RoundedCornerShape(0.dp),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Text("[TITLE]")
                    }
                    Button(
                        onClick = onPlayAgain,
                        shape = RoundedCornerShape(0.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = tc.primary, contentColor = tc.bg),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Text("[NEW RUN]", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
