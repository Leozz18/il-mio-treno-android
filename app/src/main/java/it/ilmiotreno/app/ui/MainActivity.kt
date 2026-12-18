package it.ilmiotreno.app.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import it.ilmiotreno.app.ui.theme.IlMioTrenoTheme

/**
 * Entry point UI.
 *
 * POST_NOTIFICATIONS: non richiesto al launch. Viene chiesto al primo momento utile —
 * avvio “Modalità viaggio” in [it.ilmiotreno.app.ui.screens.TrainScreen] oppure
 * dalla schermata Impostazioni — per evitare il prompt immediato all’apertura.
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            IlMioTrenoTheme {
                AppRoot()
            }
        }
    }
}
