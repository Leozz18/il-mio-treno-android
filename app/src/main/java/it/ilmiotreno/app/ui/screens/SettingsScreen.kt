package it.ilmiotreno.app.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import it.ilmiotreno.app.ui.theme.IlMioTrenoThemeTokens
import it.ilmiotreno.app.ui.theme.LocalSemanticColors
import it.ilmiotreno.app.ui.viewmodel.SettingsUiState
import it.ilmiotreno.app.ui.viewmodel.SettingsViewModel
import org.koin.androidx.compose.koinViewModel

@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel = koinViewModel(),
    modifier: Modifier = Modifier,
    scrollState: ScrollState = rememberScrollState(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) viewModel.refresh()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) {
        viewModel.refresh()
    }

    SettingsScreenContent(
        state = state,
        onRequestNotifications = {
            if (Build.VERSION.SDK_INT >= 33) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                context.startActivity(viewModel.openAppNotificationSettings())
            }
        },
        onOpenNotificationSettings = {
            context.startActivity(viewModel.openAppNotificationSettings())
        },
        onOpenFullScreenIntent = {
            context.startActivity(viewModel.openFullScreenIntentSettings())
        },
        onOpenBattery = {
            runCatching { context.startActivity(viewModel.openBatteryOptimizationSettings()) }
                .onFailure { context.startActivity(viewModel.openBatterySettingsFallback()) }
        },
        modifier = modifier,
        scrollState = scrollState,
    )
}

@Composable
fun SettingsScreenContent(
    state: SettingsUiState,
    onRequestNotifications: () -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onOpenFullScreenIntent: () -> Unit,
    onOpenBattery: () -> Unit,
    modifier: Modifier = Modifier,
    scrollState: ScrollState = rememberScrollState(),
) {
    val semantic = LocalSemanticColors.current
    val radius = IlMioTrenoThemeTokens.CardCornerDp.dp

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = "Impostazioni",
            style = MaterialTheme.typography.headlineMedium,
        )

        SettingsCard(title = "Notifiche") {
            StatusRow(
                label = "POST_NOTIFICATIONS",
                ok = state.notificationsGranted,
                okText = "Consentite",
                badText = "Non consentite",
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Le notifiche vengono richieste al primo avvio della modalità viaggio " +
                    "oppure da questa schermata — non all’apertura dell’app.",
                style = MaterialTheme.typography.bodySmall,
                color = semantic.muted,
            )
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onRequestNotifications,
                    shape = RoundedCornerShape(radius),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.onBackground,
                        contentColor = MaterialTheme.colorScheme.background,
                    ),
                ) {
                    Text(if (state.notificationsGranted) "Rivedi permesso" else "Consenti notifiche")
                }
                OutlinedButton(
                    onClick = onOpenNotificationSettings,
                    shape = RoundedCornerShape(radius),
                ) {
                    Text("Impostazioni sistema")
                }
            }
        }

        SettingsCard(title = "Avviso a tutto schermo") {
            StatusRow(
                label = "USE_FULL_SCREEN_INTENT",
                ok = state.fullScreenIntentAllowed,
                okText = "Consentito",
                badText = "Bloccato",
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Serve per mostrare l’avviso di arrivo anche a schermo bloccato " +
                    "(ArrivalAlertActivity). Su Android 14+ può richiedere un’autorizzazione dedicata.",
                style = MaterialTheme.typography.bodySmall,
                color = semantic.muted,
            )
            Spacer(Modifier.height(12.dp))
            OutlinedButton(
                onClick = onOpenFullScreenIntent,
                shape = RoundedCornerShape(radius),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Apri impostazioni full-screen intent")
            }
        }

        SettingsCard(title = "Batteria · Nothing OS / CMF Phone 2 Pro") {
            StatusRow(
                label = "Ottimizzazione batteria",
                ok = state.batteryOptimizationExempt,
                okText = "Esente",
                badText = "Attiva (rischio kill)",
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Per tenere attivo il monitoraggio viaggio in background:",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(8.dp))
            BatteryGuideSteps()
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = onOpenBattery,
                shape = RoundedCornerShape(radius),
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.onBackground,
                    contentColor = MaterialTheme.colorScheme.background,
                ),
            ) {
                Text("Richiedi esenzione batteria")
            }
        }

        SettingsCard(title = "Privacy") {
            Text(
                text = "Il mio treno interroga i server pubblici di Viaggiatreno (e un proxy di " +
                    "fallback) solo per orari e andamento. La posizione GPS resta sul dispositivo " +
                    "e viene usata in primo piano, se concessa, per stimare la stazione vicina e " +
                    "raffinare l’avanzamento. Non viene creato un account e non vengono inviati " +
                    "dati di profilo a servizi terzi oltre alle richieste di orario.",
                style = MaterialTheme.typography.bodyMedium,
                color = semantic.muted,
            )
        }

        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun SettingsCard(
    title: String,
    content: @Composable () -> Unit,
) {
    val semantic = LocalSemanticColors.current
    val radius = IlMioTrenoThemeTokens.CardCornerDp.dp
    Surface(
        shape = RoundedCornerShape(radius),
        color = semantic.card,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(bottom = 12.dp),
            )
            content()
        }
    }
}

@Composable
private fun StatusRow(
    label: String,
    ok: Boolean,
    okText: String,
    badText: String,
) {
    val semantic = LocalSemanticColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Text(
            text = if (ok) okText else badText,
            style = MaterialTheme.typography.labelLarge,
            color = if (ok) semantic.ok else semantic.bad,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun BatteryGuideSteps() {
    val steps = listOf(
        "Apri Impostazioni → Batteria (o Impostazioni app → Il mio treno).",
        "Disattiva “Ottimizzazione batteria” / metti l’app su Non ottimizzata.",
        "Su Nothing OS: Impostazioni → Batteria → Uso batteria app → Il mio treno → " +
            "Accesso illimitato (o “Non ottimizzare”).",
        "CMF Phone 2 Pro: stesso percorso Nothing OS; verifica anche “Sospensione app” " +
            "e disattivala per Il mio treno.",
        "Opzionale: consenti avvio in background / autocall se presente nel launcher Nothing.",
        "Torna qui e controlla che lo stato risulti “Esente”.",
    )
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        steps.forEachIndexed { index, step ->
            Text(
                text = "${index + 1}. $step",
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}
