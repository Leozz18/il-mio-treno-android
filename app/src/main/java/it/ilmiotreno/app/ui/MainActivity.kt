package it.ilmiotreno.app.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.getValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import it.ilmiotreno.app.ui.theme.AppearanceSettings
import it.ilmiotreno.app.ui.theme.AppearanceStore
import it.ilmiotreno.app.ui.theme.IlMioTrenoTheme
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
        enableEdgeToEdge()
        setContent {
            val appearance by appearanceStore.settings.collectAsStateWithLifecycle(
                initialValue = AppearanceSettings(),
            )
            val reduceMotion = rememberReduceMotion()
            val effects = appearanceStore.effectsActive(appearance, reduceMotion)
            IlMioTrenoTheme(
                darkTheme = isSystemInDarkTheme(),
                appearance = appearance,
                effectsEnabled = effects,
            ) {
                AppRoot()
            }
        }
    }
}
