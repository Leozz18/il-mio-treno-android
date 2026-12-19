package it.ilmiotreno.app.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

@Composable
fun IlMioTrenoTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    appearance: AppearanceSettings = AppearanceSettings(
        mode = if (darkTheme) ThemeMode.Dark else ThemeMode.Light,
    ),
    effectsEnabled: Boolean = false,
    content: @Composable () -> Unit,
) {
    val resolvedDark = when (appearance.mode) {
        ThemeMode.Light -> false
        ThemeMode.Dark -> true
        ThemeMode.Auto -> darkTheme
    }
    val context = LocalContext.current
    val dynamicAvailable = appearance.preset == ThemePreset.Dynamic &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val dynamicScheme = if (dynamicAvailable) {
        if (resolvedDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else {
        null
    }
    val palette = appearance.preset.fixedPalette() ?: ThemePreset.Classic.fixedPalette()!!
    val accent = dynamicScheme?.primary ?: if (resolvedDark) palette.darkAccent else palette.lightAccent
    val onAccent = dynamicScheme?.onPrimary ?: if (resolvedDark) palette.darkOnAccent else palette.lightOnAccent

    val bg = when {
        resolvedDark && appearance.amoled -> Color.Black
        resolvedDark -> DarkColors.Bg
        else -> LightColors.Bg
    }
    val card = when {
        resolvedDark && appearance.amoled -> Color(0xFF0A0A0A)
        resolvedDark -> DarkColors.Card
        else -> LightColors.Card
    }
    val text = if (resolvedDark) DarkColors.Text else LightColors.Text
    val muted = if (resolvedDark) DarkColors.Muted else LightColors.Muted
    val line = if (resolvedDark) DarkColors.Line else LightColors.Line
    val ok = if (resolvedDark) DarkColors.Ok else LightColors.Ok
    val warn = if (resolvedDark) DarkColors.Warn else LightColors.Warn
    val bad = if (resolvedDark) DarkColors.Bad else LightColors.Bad

    val scheme = if (resolvedDark) {
        darkColorScheme(
            primary = accent,
            onPrimary = onAccent,
            secondary = muted,
            onSecondary = bg,
            tertiary = warn,
            background = bg,
            onBackground = text,
            surface = card,
            onSurface = text,
            surfaceVariant = bg,
            onSurfaceVariant = muted,
            outline = line,
            outlineVariant = line,
            error = bad,
            onError = bg,
        )
    } else {
        lightColorScheme(
            primary = accent,
            onPrimary = onAccent,
            secondary = muted,
            onSecondary = card,
            tertiary = warn,
            background = bg,
            onBackground = text,
            surface = card,
            onSurface = text,
            surfaceVariant = bg,
            onSurfaceVariant = muted,
            outline = line,
            outlineVariant = line,
            error = bad,
            onError = Color.White,
        )
    }
    val semantic = SemanticColors(
        ok = ok,
        warn = warn,
        bad = bad,
        muted = muted,
        line = line,
        card = card,
        accent = accent,
        onAccent = onAccent,
    )
    CompositionLocalProvider(
        LocalSemanticColors provides semantic,
        LocalEffectsEnabled provides effectsEnabled,
    ) {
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
