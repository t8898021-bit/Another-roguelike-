package com.example.ui.theme

import androidx.compose.ui.graphics.Color
import com.example.data.AsciiPalette

// Core Pure ASCII Terminal Neutrals
val AsciiBg = Color(0xFF000000)
val AsciiSurface = Color(0xFF060907)
val AsciiElevated = Color(0xFF0C120E)
val AsciiBorder = Color(0xFF2E5C3E)

// Vivid ANSI Semantic Colors
val AsciiPhosphorGreen = Color(0xFF42F57E)
val AsciiPhosphorDim = Color(0xFF1E6E3C)
val AsciiAmber = Color(0xFFFFB000)
val AsciiText = Color(0xFFD9F7E4)
val AsciiMuted = Color(0xFF75A888)
val AsciiCyan = Color(0xFF5CF2FF)
val AsciiCrimson = Color(0xFFFF4D4D)
val AsciiGold = Color(0xFFFFE066)

// Legacy Accent Aliases (Pure ASCII terminal values)
val TorchAmber = AsciiAmber
val ArcaneCyan = AsciiCyan
val ParchmentCream = AsciiText
val AshMuted = AsciiMuted
val CrimsonBlood = AsciiCrimson
val VerdantEmerald = AsciiPhosphorGreen
val AntiqueGold = AsciiGold
val MythicViolet = Color(0xFFC78CFF)
val RareAzure = Color(0xFF5DA9FF)
val UncommonJade = AsciiPhosphorGreen
val EpicOrange = Color(0xFFFF8C42)

data class AsciiTerminalColors(
    val palette: AsciiPalette,
    val bg: Color,
    val surface: Color,
    val surfaceVariant: Color,
    val border: Color,
    val borderDim: Color,
    val primary: Color,
    val secondary: Color,
    val tertiary: Color,
    val text: Color,
    val muted: Color,
    val danger: Color,
    val gold: Color,
    val mythic: Color
)

fun terminalColorsFor(palette: AsciiPalette): AsciiTerminalColors = when (palette) {
    AsciiPalette.VIVID -> AsciiTerminalColors(
        palette = palette,
        bg = AsciiBg,
        surface = AsciiSurface,
        surfaceVariant = AsciiElevated,
        border = AsciiBorder,
        borderDim = AsciiPhosphorDim,
        primary = AsciiAmber,
        secondary = AsciiCyan,
        tertiary = AsciiPhosphorGreen,
        text = AsciiText,
        muted = AsciiMuted,
        danger = AsciiCrimson,
        gold = AsciiGold,
        mythic = MythicViolet
    )
    AsciiPalette.AMBER -> AsciiTerminalColors(
        palette = palette,
        bg = AsciiBg,
        surface = Color(0xFF090600),
        surfaceVariant = Color(0xFF130C02),
        border = Color(0xFF754D00),
        borderDim = Color(0xFF472F00),
        primary = Color(0xFFFFB000),
        secondary = Color(0xFFFFD166),
        tertiary = Color(0xFFE08E00),
        text = Color(0xFFFFD88A),
        muted = Color(0xFF9C691C),
        danger = Color(0xFFFF6B3D),
        gold = Color(0xFFFFEA9F),
        mythic = Color(0xFFFFA24C)
    )
    AsciiPalette.GREEN -> AsciiTerminalColors(
        palette = palette,
        bg = AsciiBg,
        surface = Color(0xFF030A05),
        surfaceVariant = Color(0xFF07140B),
        border = Color(0xFF1E6E3C),
        borderDim = Color(0xFF124223),
        primary = Color(0xFF42F57E),
        secondary = Color(0xFF94FFBA),
        tertiary = Color(0xFF28C75E),
        text = Color(0xFFC8FAD7),
        muted = Color(0xFF4E9465),
        danger = Color(0xFFFF6E6E),
        gold = Color(0xFFBAFF7A),
        mythic = Color(0xFF75F0BE)
    )
}
