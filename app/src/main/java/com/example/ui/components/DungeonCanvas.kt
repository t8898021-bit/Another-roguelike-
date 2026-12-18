package com.example.ui.components

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.data.AsciiPalette
import com.example.game.model.BiomeType
import com.example.game.model.GameState
import com.example.game.model.ItemCategory
import com.example.game.model.ItemRarity
import com.example.game.model.TileType
import com.example.ui.TargetingMode
import com.example.ui.theme.AsciiAmber
import com.example.ui.theme.AsciiBg
import com.example.ui.theme.AsciiCrimson
import com.example.ui.theme.AsciiCyan
import com.example.ui.theme.AsciiGold
import com.example.ui.theme.AsciiPhosphorDim
import com.example.ui.theme.AsciiPhosphorGreen
import com.example.ui.theme.AsciiTerminalColors
import com.example.ui.theme.LocalAsciiPalette
import com.example.ui.theme.LocalTerminalColors
import com.example.ui.theme.MythicViolet
import com.example.ui.theme.RareAzure
import com.example.ui.theme.UncommonJade
import kotlin.math.floor

@Composable
fun DungeonCanvas(
    state: GameState,
    zoom: Float,
    targetingMode: TargetingMode?,
    inspectMode: Boolean,
    onTileTapped: (Int, Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val palette = LocalAsciiPalette.current
    val tc = LocalTerminalColors.current
    val monoTypeface = remember {
        ResourcesCompat.getFont(context, R.font.jetbrains_mono) ?: Typeface.MONOSPACE
    }
    val glyphPaint = remember(monoTypeface) {
        Paint().apply {
            isAntiAlias = true
            textAlign = Paint.Align.CENTER
            typeface = monoTypeface
        }
    }

    val level = state.currentLevel
    val px = state.player.posX
    val py = state.player.posY

    val monsterByPos = remember(level.monsters) {
        level.monsters.associateBy { it.posX to it.posY }
    }
    val itemByPos = remember(level.groundItems) {
        level.groundItems.groupBy { it.posX to it.posY }
    }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .background(AsciiBg)
            .pointerInput(level.levelId, px, py, zoom, targetingMode, inspectMode) {
                detectTapGestures { offset ->
                    val cellPx = 42f * zoom
                    val cols = (size.width / cellPx).toInt().coerceAtLeast(1)
                    val rows = (size.height / cellPx).toInt().coerceAtLeast(1)
                    val startX = px - cols / 2
                    val startY = py - rows / 2
                    val gridOffsetX = (size.width - cols * cellPx) / 2f
                    val gridOffsetY = (size.height - rows * cellPx) / 2f

                    val tx = startX + floor((offset.x - gridOffsetX) / cellPx).toInt()
                    val ty = startY + floor((offset.y - gridOffsetY) / cellPx).toInt()
                    if (level.inBounds(tx, ty)) {
                        onTileTapped(tx, ty)
                    }
                }
            }
    ) {
        val cellPx = 42f * zoom
        val cols = (size.width / cellPx).toInt().coerceAtLeast(1)
        val rows = (size.height / cellPx).toInt().coerceAtLeast(1)
        val startX = px - cols / 2
        val startY = py - rows / 2
        val offsetX = (size.width - cols * cellPx) / 2f
        val offsetY = (size.height - rows * cellPx) / 2f

        glyphPaint.textSize = cellPx * 0.80f
        val baselineOffset = (glyphPaint.descent() + glyphPaint.ascent()) / 2f

        for (r in 0 until rows) {
            val wy = startY + r
            for (c in 0 until cols) {
                val wx = startX + c
                val screenX = offsetX + c * cellPx
                val screenY = offsetY + r * cellPx

                if (!level.inBounds(wx, wy)) continue
                val explored = level.isExplored(wx, wy)
                if (!explored) continue
                val visible = level.isVisible(wx, wy)

                val tile = level.tileAt(wx, wy)
                val biome = level.biomeAt(wx, wy)
                val key = "$wx,$wy"
                val isTrap = tile == TileType.TRAP_DART || tile == TileType.TRAP_PIT || tile == TileType.TRAP_TELEPORT
                val hiddenTrap = isTrap && key !in level.revealedTraps

                if (tile == TileType.VAULT_FLOOR && visible) {
                    drawRect(
                        color = tc.surfaceVariant,
                        topLeft = Offset(screenX, screenY),
                        size = Size(cellPx + 0.5f, cellPx + 0.5f)
                    )
                }

                val centerX = screenX + cellPx / 2f
                val centerY = screenY + cellPx / 2f - baselineOffset

                // 1. Player @
                if (wx == px && wy == py) {
                    glyphPaint.color = tc.gold.toArgb()
                    glyphPaint.isFakeBoldText = true
                    drawContext.canvas.nativeCanvas.drawText("@", centerX, centerY, glyphPaint)
                    glyphPaint.isFakeBoldText = false
                    continue
                }

                // 2. Monster
                val monster = if (visible) monsterByPos[wx to wy] else null
                if (monster != null) {
                    val mColor = when (palette) {
                        AsciiPalette.VIVID -> Color(monster.colorHex)
                        AsciiPalette.AMBER -> when {
                            monster.isBoss -> tc.danger
                            monster.isUnique -> tc.gold
                            else -> tc.primary
                        }
                        AsciiPalette.GREEN -> when {
                            monster.isBoss -> tc.danger
                            monster.isUnique -> tc.gold
                            else -> tc.secondary
                        }
                    }
                    glyphPaint.color = mColor.toArgb()
                    glyphPaint.isFakeBoldText = monster.isUnique || monster.isBoss
                    drawContext.canvas.nativeCanvas.drawText(monster.glyph, centerX, centerY, glyphPaint)
                    glyphPaint.isFakeBoldText = false

                    if (monster.hp < monster.maxHp) {
                        val ratio = (monster.hp.toFloat() / monster.maxHp.toFloat()).coerceIn(0f, 1f)
                        val barW = cellPx * 0.78f
                        val barX = screenX + (cellPx - barW) / 2f
                        val barY = screenY + cellPx - 4.5f
                        drawRect(Color(0xCC000000), Offset(barX, barY), Size(barW, 3.5f))
                        drawRect(tc.danger, Offset(barX, barY), Size(barW * ratio, 3.5f))
                    }

                    if (targetingMode != null) {
                        drawRect(
                            color = tc.secondary,
                            topLeft = Offset(screenX + 2f, screenY + 2f),
                            size = Size(cellPx - 4f, cellPx - 4f),
                            style = Stroke(width = 2.5f)
                        )
                    }
                    continue
                }

                // 3. Ground items
                val items = itemByPos[wx to wy]
                if (!items.isNullOrEmpty()) {
                    val topItem = items.maxByOrNull { it.rarity.ordinal } ?: items.first()
                    val glyph = itemGlyph(topItem.category)
                    val baseColor = itemColor(topItem.rarity, palette, tc)
                    glyphPaint.color = (if (visible) baseColor else baseColor.copy(alpha = 0.38f)).toArgb()
                    drawContext.canvas.nativeCanvas.drawText(glyph, centerX, centerY, glyphPaint)
                    continue
                }

                // 4. Terrain Glyph
                val displayTile = if (hiddenTrap) TileType.FLOOR else tile
                val (glyph, tColor) = terrainGlyphAndColor(
                    tile = displayTile,
                    biome = biome,
                    visible = visible,
                    used = key in level.usedFeatures,
                    palette = palette,
                    tc = tc
                )
                if (glyph != ' ') {
                    glyphPaint.color = tColor.toArgb()
                    drawContext.canvas.nativeCanvas.drawText(glyph.toString(), centerX, centerY, glyphPaint)
                }
            }
        }

        if (targetingMode != null || inspectMode) {
            val borderCol = if (inspectMode) tc.gold else tc.secondary
            drawRect(
                color = borderCol.copy(alpha = 0.85f),
                topLeft = Offset(2f, 2f),
                size = Size(size.width - 4f, size.height - 4f),
                style = Stroke(width = 4f)
            )
        }
    }
}

private fun itemGlyph(cat: ItemCategory): String = when (cat) {
    ItemCategory.WEAPON -> "/"
    ItemCategory.BOW -> "}"
    ItemCategory.ARMOR, ItemCategory.SHIELD, ItemCategory.HELM, ItemCategory.BOOTS -> "["
    ItemCategory.RING -> "="
    ItemCategory.AMULET -> "\""
    ItemCategory.LIGHT -> "~"
    ItemCategory.POTION -> "!"
    ItemCategory.SCROLL -> "?"
    ItemCategory.WAND -> "-"
    ItemCategory.FOOD -> ","
    ItemCategory.PICKAXE -> "("
    ItemCategory.ORE, ItemCategory.INGOT -> "*"
    ItemCategory.HERB -> "%"
    ItemCategory.TIMBER -> "/"
    ItemCategory.SOUL_GEM -> "$"
}

private fun itemColor(rarity: ItemRarity, palette: AsciiPalette, tc: AsciiTerminalColors): Color = when (palette) {
    AsciiPalette.VIVID -> when (rarity) {
        ItemRarity.COMMON -> AsciiPhosphorGreen
        ItemRarity.UNCOMMON -> UncommonJade
        ItemRarity.RARE -> RareAzure
        ItemRarity.EPIC -> Color(0xFFFF8C42)
        ItemRarity.MYTHIC -> MythicViolet
    }
    AsciiPalette.AMBER, AsciiPalette.GREEN -> when (rarity) {
        ItemRarity.COMMON -> tc.muted
        ItemRarity.UNCOMMON -> tc.tertiary
        ItemRarity.RARE -> tc.primary
        ItemRarity.EPIC -> tc.secondary
        ItemRarity.MYTHIC -> tc.gold
    }
}

private fun terrainGlyphAndColor(
    tile: TileType,
    biome: BiomeType,
    visible: Boolean,
    used: Boolean,
    palette: AsciiPalette,
    tc: AsciiTerminalColors
): Pair<Char, Color> {
    val alpha = if (visible) 1f else 0.34f
    val glyph = when (tile) {
        TileType.WALL, TileType.SECRET_DOOR -> '#'
        TileType.CLOSED_DOOR -> '+'
        TileType.OPEN_DOOR -> '\''
        TileType.STAIRS_DOWN, TileType.DUNGEON_ENTRANCE -> '>'
        TileType.STAIRS_UP -> '<'
        TileType.TREE -> 'T'
        TileType.GRASS, TileType.MUSHROOM_PATCH -> ','
        TileType.SHALLOW_WATER, TileType.WATER -> '~'
        TileType.LAVA, TileType.MOUNTAIN, TileType.TRAP_DART, TileType.TRAP_PIT,
        TileType.TRAP_TELEPORT, TileType.CAMPFIRE -> '^'
        TileType.ROAD -> ':'
        TileType.TOWN_INN -> 'I'
        TileType.TOWN_SHOP -> 'M'
        TileType.TOWN_HEALER -> 'H'
        TileType.TOWN_SAGE -> 'S'
        TileType.SHRINE, TileType.ANVIL_FORGE, TileType.CHAOS_ALTAR -> '&'
        TileType.CACHE -> '$'
        TileType.RUBBLE -> '%'
        TileType.FOUNTAIN -> '_'
        TileType.FLOOR, TileType.VAULT_FLOOR -> '.'
        TileType.ORE_COPPER, TileType.ORE_IRON, TileType.ORE_MITHRIL,
        TileType.ORE_EBONY, TileType.ORE_ADAMANTITE, TileType.ORE_SOUL_SHARD -> '*'
        TileType.HERB_BUSH -> '"'
        TileType.TIMBER_GROVE -> 't'
        TileType.ENCHANT_ALTAR -> '='
    }

    val baseColor = if (palette == AsciiPalette.VIVID) {
        when (tile) {
            TileType.WALL, TileType.SECRET_DOOR -> Color(0xFF9EB3A5)
            TileType.CLOSED_DOOR -> AsciiAmber
            TileType.OPEN_DOOR -> Color(0xFFB38B59)
            TileType.STAIRS_DOWN -> AsciiGold
            TileType.STAIRS_UP -> AsciiCyan
            TileType.DUNGEON_ENTRANCE -> MythicViolet
            TileType.TREE -> AsciiPhosphorGreen
            TileType.GRASS -> when (biome) {
                BiomeType.SWAMP -> Color(0xFF3E784E)
                BiomeType.WASTELAND -> Color(0xFF8C695B)
                else -> AsciiPhosphorDim
            }
            TileType.SHALLOW_WATER -> Color(0xFF5FA8D3)
            TileType.WATER -> Color(0xFF3E82B5)
            TileType.LAVA -> Color(0xFFFF6B35)
            TileType.MOUNTAIN -> Color(0xFF9AA4B8)
            TileType.ROAD -> Color(0xFFA89878)
            TileType.TOWN_INN -> AsciiGold
            TileType.TOWN_SHOP -> UncommonJade
            TileType.TOWN_HEALER -> AsciiCrimson
            TileType.TOWN_SAGE -> AsciiCyan
            TileType.SHRINE -> if (used) Color(0xFF6E7685) else AsciiCyan
            TileType.CACHE -> AsciiGold
            TileType.RUBBLE -> Color(0xFF7D7872)
            TileType.TRAP_DART, TileType.TRAP_PIT, TileType.TRAP_TELEPORT -> AsciiCrimson
            TileType.FOUNTAIN -> if (used) Color(0xFF68707D) else Color(0xFF6CE5E8)
            TileType.FLOOR -> AsciiPhosphorDim
            TileType.VAULT_FLOOR -> MythicViolet.copy(alpha = 0.72f)
            TileType.ORE_COPPER -> Color(0xFFD9844E)
            TileType.ORE_IRON -> Color(0xFFA9B7C6)
            TileType.ORE_MITHRIL -> Color(0xFF7CE8FF)
            TileType.ORE_EBONY -> Color(0xFFB57BFF)
            TileType.ORE_ADAMANTITE -> Color(0xFF52F7A4)
            TileType.ORE_SOUL_SHARD -> Color(0xFFE996FF)
            TileType.HERB_BUSH -> Color(0xFF6BE896)
            TileType.TIMBER_GROVE -> Color(0xFFC2905B)
            TileType.MUSHROOM_PATCH -> Color(0xFF83D9E8)
            TileType.CAMPFIRE -> Color(0xFFFF9636)
            TileType.ANVIL_FORGE -> Color(0xFFE0B45A)
            TileType.ENCHANT_ALTAR -> Color(0xFF6AE4FF)
            TileType.CHAOS_ALTAR -> if (used) Color(0xFF6E7685) else MythicViolet
        }
    } else {
        when (tile) {
            TileType.WALL, TileType.SECRET_DOOR, TileType.MOUNTAIN -> tc.text.copy(alpha = 0.65f)
            TileType.FLOOR, TileType.GRASS, TileType.ROAD, TileType.RUBBLE, TileType.OPEN_DOOR -> tc.borderDim
            TileType.STAIRS_DOWN, TileType.STAIRS_UP, TileType.DUNGEON_ENTRANCE, TileType.CACHE -> tc.gold
            TileType.LAVA, TileType.TRAP_DART, TileType.TRAP_PIT, TileType.TRAP_TELEPORT -> tc.danger
            TileType.TOWN_INN, TileType.TOWN_SHOP, TileType.TOWN_HEALER, TileType.TOWN_SAGE,
            TileType.ANVIL_FORGE, TileType.ENCHANT_ALTAR, TileType.CAMPFIRE -> tc.secondary
            TileType.SHRINE, TileType.CHAOS_ALTAR -> if (used) tc.muted else tc.gold
            TileType.ORE_COPPER, TileType.ORE_IRON, TileType.ORE_MITHRIL,
            TileType.ORE_EBONY, TileType.ORE_ADAMANTITE, TileType.ORE_SOUL_SHARD -> tc.primary
            else -> tc.tertiary
        }
    }
    return glyph to baseColor.copy(alpha = alpha)
}
