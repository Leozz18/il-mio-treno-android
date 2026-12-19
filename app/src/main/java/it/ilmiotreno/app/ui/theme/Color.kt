package it.ilmiotreno.app.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/** Identità visiva PWA: monocromatica + accenti solo semantici. */
object LightColors {
    val Bg = Color(0xFFF4F4F5)
    val Card = Color(0xFFFFFFFF)
    val Text = Color(0xFF111111)
    val Muted = Color(0xFF6B7280)
    val Line = Color(0xFFE5E7EB)
    val Ok = Color(0xFF15803D)
    val Warn = Color(0xFFB45309)
    val Bad = Color(0xFFB91C1C)
}

object DarkColors {
    val Bg = Color(0xFF0A0A0A)
    val Card = Color(0xFF171717)
    val Text = Color(0xFFF5F5F5)
    val Muted = Color(0xFFA3A3A3)
    val Line = Color(0xFF262626)
    val Ok = Color(0xFF4ADE80)
    val Warn = Color(0xFFFBBF24)
    val Bad = Color(0xFFF87171)
}

@Immutable
data class SemanticColors(
    val ok: Color,
    val warn: Color,
    val bad: Color,
    val muted: Color,
    val line: Color,
    val card: Color,
    val accent: Color,
    val onAccent: Color,
)

val LocalSemanticColors = staticCompositionLocalOf {
    SemanticColors(
        ok = LightColors.Ok,
        warn = LightColors.Warn,
        bad = LightColors.Bad,
        muted = LightColors.Muted,
        line = LightColors.Line,
        card = LightColors.Card,
        accent = LightColors.Text,
        onAccent = LightColors.Card,
    )
}

val LocalEffectsEnabled = staticCompositionLocalOf { false }
