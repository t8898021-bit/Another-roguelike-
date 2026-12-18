package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

enum class AsciiPalette(
    val displayName: String,
    val shortTag: String,
    val description: String
) {
    VIVID("Vivid ANSI", "ANSI", "Full-spectrum roguelike ANSI color glyphs"),
    AMBER("Amber CRT", "AMBER", "Warm vintage amber phosphor monitor"),
    GREEN("Phosphor Green", "GREEN", "Classic mainframe emerald phosphor")
}

private val Context.glyphWildsDataStore by preferencesDataStore(name = "glyphwilds_prefs")

class ThemePreferences(private val context: Context) {

    private val paletteKey = stringPreferencesKey("ascii_palette")

    val asciiPaletteFlow: Flow<AsciiPalette> = context.glyphWildsDataStore.data.map { prefs ->
        val raw = prefs[paletteKey]
        AsciiPalette.entries.firstOrNull { it.name == raw } ?: AsciiPalette.VIVID
    }

    suspend fun setAsciiPalette(palette: AsciiPalette) {
        context.glyphWildsDataStore.edit { prefs ->
            prefs[paletteKey] = palette.name
        }
    }
}
