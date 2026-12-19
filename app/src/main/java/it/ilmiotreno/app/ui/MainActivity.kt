package it.ilmiotreno.app.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import it.ilmiotreno.app.ui.theme.AppearanceSettings
import it.ilmiotreno.app.ui.theme.AppearanceStore
import it.ilmiotreno.app.ui.theme.IlMioTrenoTheme
import it.ilmiotreno.app.ui.theme.ThemeMode
import it.ilmiotreno.app.ui.util.rememberPowerSaveMode
import it.ilmiotreno.app.ui.util.rememberReduceMotion
import org.koin.android.ext.android.inject

/**
 * Entry point UI.
 *
 * POST_NOTIFICATIONS: non richiesto al launch. Viene chiesto al primo momento utile —
 * avvio “Modalità viaggio” in [it.ilmiotreno.app.ui.screens.TrainScreen] oppure
 * dalla schermata Impostazioni — per evitare il prompt immediato all’apertura.
 */
class MainActivity : ComponentActivity() {
    private val appearanceStore: AppearanceStore by inject()

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        setContent {
            val appearance by appearanceStore.settings.collectAsStateWithLifecycle(
                initialValue = AppearanceSettings(),
            )
            val systemDark = isSystemInDarkTheme()
            val darkTheme = when (appearance.mode) {
                ThemeMode.Light -> false
                ThemeMode.Dark -> true
                ThemeMode.Auto -> systemDark
            }
            val reduceMotion = rememberReduceMotion()
            val powerSave = rememberPowerSaveMode()
            val effects = appearanceStore.effectsActive(appearance, reduceMotion, powerSave)
            val barScrim = android.graphics.Color.TRANSPARENT

            SideEffect {
                val status = if (darkTheme) {
                    SystemBarStyle.dark(barScrim)
                } else {
                    SystemBarStyle.light(barScrim, barScrim)
                }
                val navigation = if (darkTheme) {
                    SystemBarStyle.dark(barScrim)
                } else {
                    SystemBarStyle.light(barScrim, barScrim)
                }
                enableEdgeToEdge(statusBarStyle = status, navigationBarStyle = navigation)
            }

            IlMioTrenoTheme(
                darkTheme = systemDark,
                appearance = appearance,
                effectsEnabled = effects,
            ) {
                AppRoot()
            }
        }
    }
}
