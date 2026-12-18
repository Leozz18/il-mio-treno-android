package it.ilmiotreno.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color

private val LightScheme = lightColorScheme(
    primary = LightColors.Text,
    onPrimary = LightColors.Card,
    secondary = LightColors.Muted,
    onSecondary = LightColors.Card,
    tertiary = LightColors.Warn,
    background = LightColors.Bg,
    onBackground = LightColors.Text,
    surface = LightColors.Card,
    onSurface = LightColors.Text,
    surfaceVariant = LightColors.Bg,
    onSurfaceVariant = LightColors.Muted,
    outline = LightColors.Line,
    outlineVariant = LightColors.Line,
    error = LightColors.Bad,
    onError = Color.White,
)

private val DarkScheme = darkColorScheme(
    primary = DarkColors.Text,
    onPrimary = DarkColors.Bg,
    secondary = DarkColors.Muted,
    onSecondary = DarkColors.Bg,
    tertiary = DarkColors.Warn,
    background = DarkColors.Bg,
    onBackground = DarkColors.Text,
    surface = DarkColors.Card,
    onSurface = DarkColors.Text,
    surfaceVariant = DarkColors.Bg,
    onSurfaceVariant = DarkColors.Muted,
    outline = DarkColors.Line,
    outlineVariant = DarkColors.Line,
    error = DarkColors.Bad,
    onError = DarkColors.Bg,
)

private val LightSemantic = SemanticColors(
    ok = LightColors.Ok,
    warn = LightColors.Warn,
    bad = LightColors.Bad,
    muted = LightColors.Muted,
    line = LightColors.Line,
    card = LightColors.Card,
)

private val DarkSemantic = SemanticColors(
    ok = DarkColors.Ok,
    warn = DarkColors.Warn,
    bad = DarkColors.Bad,
    muted = DarkColors.Muted,
    line = DarkColors.Line,
    card = DarkColors.Card,
)

@Composable
fun IlMioTrenoTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val scheme = if (darkTheme) DarkScheme else LightScheme
    val semantic = if (darkTheme) DarkSemantic else LightSemantic
    CompositionLocalProvider(LocalSemanticColors provides semantic) {
        MaterialTheme(
            colorScheme = scheme,
            typography = IlMioTrenoTypography,
            content = content,
        )
    }
}

object IlMioTrenoThemeTokens {
    val CardCornerDp = 18
}
