package com.example.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AsciiPalette

@Composable
fun WildsPanel(
    modifier: Modifier = Modifier,
    title: String? = null,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    containerColor: Color = MaterialTheme.colorScheme.background,
    contentPadding: PaddingValues = PaddingValues(12.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier
            .background(containerColor)
            .border(1.dp, accentColor.copy(alpha = 0.72f))
            .padding(contentPadding)
    ) {
        if (title != null) {
            Text(
                text = "+-- ${title.uppercase()} --+",
                style = MaterialTheme.typography.labelMedium,
                color = accentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(bottom = 8.dp)
            )
        }
        content()
    }
}

@Composable
fun WildsButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    primary: Boolean = true,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    tag: String? = null
) {
    val tc = LocalTerminalColors.current
    val taggedModifier = if (tag != null) modifier.testTag(tag) else modifier
    val fg = if (!enabled) tc.muted else if (primary) tc.bg else accentColor
    val bg = if (!enabled) tc.surface else if (primary) accentColor else tc.bg
    Box(
        contentAlignment = Alignment.Center,
        modifier = taggedModifier
            .heightIn(min = 48.dp)
            .background(bg)
            .border(1.dp, if (enabled) accentColor else tc.borderDim)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Text(
            text = "[ $label ]",
            style = MaterialTheme.typography.labelLarge,
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun AsciiPaletteSelectorRow(
    selectedPalette: AsciiPalette,
    onSelectPalette: (AsciiPalette) -> Unit,
    modifier: Modifier = Modifier
) {
    val tc = LocalTerminalColors.current
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AsciiPalette.entries.forEach { palette ->
            val selected = palette == selectedPalette
            val chipTint = when (palette) {
                AsciiPalette.VIVID -> Color(0xFF5CF2FF)
                AsciiPalette.AMBER -> Color(0xFFFFB000)
                AsciiPalette.GREEN -> Color(0xFF42F57E)
            }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .background(if (selected) chipTint.copy(alpha = 0.16f) else tc.bg)
                    .border(1.dp, if (selected) chipTint else tc.borderDim)
                    .clickable { onSelectPalette(palette) }
                    .padding(horizontal = 10.dp, vertical = 6.dp)
                    .testTag("palette_chip_${palette.name.lowercase()}")
            ) {
                Text(
                    text = if (selected) "[${palette.shortTag}]" else palette.shortTag,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (selected) chipTint else tc.muted
                )
            }
        }
    }
}

@Composable
fun WildsBar(
    label: String,
    current: Int,
    max: Int,
    color: Color,
    modifier: Modifier = Modifier
) {
    val ratio = (current.toFloat() / max.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
    val slots = 10
    val filled = (ratio * slots).toInt().coerceIn(0, slots)
    val bar = "#".repeat(filled) + "-".repeat(slots - filled)
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "$label [$bar] $current/$max",
            style = MaterialTheme.typography.labelMedium,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
