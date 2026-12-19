package it.ilmiotreno.app.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

enum class ThemeMode { Light, Dark, Auto }

enum class ThemePreset {
    Classic,
    Dynamic,
    RailwayGreen,
    NightBlue,
    Amber,
    Graphite,
}

@Immutable
data class AppearanceSettings(
    val mode: ThemeMode = ThemeMode.Auto,
    val preset: ThemePreset = ThemePreset.Classic,
    val amoled: Boolean = false,
    /** null = automatico in base al dispositivo. */
    val effectsEnabled: Boolean? = null,
)

@Immutable
data class AccentPalette(
    val lightAccent: Color,
    val lightOnAccent: Color,
    val darkAccent: Color,
    val darkOnAccent: Color,
)

fun ThemePreset.fixedPalette(): AccentPalette? = when (this) {
    ThemePreset.Classic -> AccentPalette(
        lightAccent = LightColors.Text,
        lightOnAccent = LightColors.Card,
        darkAccent = DarkColors.Text,
        darkOnAccent = DarkColors.Bg,
    )
    ThemePreset.RailwayGreen -> AccentPalette(
        lightAccent = Color(0xFF166534),
        lightOnAccent = Color.White,
        darkAccent = Color(0xFF86EFAC),
        darkOnAccent = Color(0xFF052E16),
    )
    ThemePreset.NightBlue -> AccentPalette(
        lightAccent = Color(0xFF1D4ED8),
        lightOnAccent = Color.White,
        darkAccent = Color(0xFF93C5FD),
        darkOnAccent = Color(0xFF0B1F4D),
    )
    ThemePreset.Amber -> AccentPalette(
        lightAccent = Color(0xFF9A3412),
        lightOnAccent = Color.White,
        darkAccent = Color(0xFFFDBA74),
        darkOnAccent = Color(0xFF431407),
    )
    ThemePreset.Graphite -> AccentPalette(
        lightAccent = Color(0xFF334155),
        lightOnAccent = Color.White,
        darkAccent = Color(0xFFCBD5E1),
        darkOnAccent = Color(0xFF0F172A),
    )
    ThemePreset.Dynamic -> null
}

fun ThemePreset.label(): String = when (this) {
    ThemePreset.Classic -> "Classico"
    ThemePreset.Dynamic -> "Colore dinamico"
    ThemePreset.RailwayGreen -> "Verde ferrovia"
    ThemePreset.NightBlue -> "Blu notte"
    ThemePreset.Amber -> "Ambra"
    ThemePreset.Graphite -> "Grafite"
}
