package it.ilmiotreno.app.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import it.ilmiotreno.app.domain.logic.TrainLogic
import it.ilmiotreno.app.domain.model.AndamentoTreno
import it.ilmiotreno.app.domain.model.BinarioStato
import it.ilmiotreno.app.domain.model.CorsaAutocomplete
import it.ilmiotreno.app.domain.model.HabitualTrain
import it.ilmiotreno.app.domain.model.TipoBinario
import it.ilmiotreno.app.ui.components.BinarioHero
import it.ilmiotreno.app.ui.components.BinarioHeroParams
import it.ilmiotreno.app.ui.components.DelayBadge
import it.ilmiotreno.app.ui.components.DelayBadgeParams
import it.ilmiotreno.app.ui.components.ErrorRetryCard
import it.ilmiotreno.app.ui.components.HabitualTrainChips
import it.ilmiotreno.app.ui.components.HabitualTrainChipsParams
import it.ilmiotreno.app.ui.components.StationDropdownField
import it.ilmiotreno.app.ui.components.ThinLoadingBar
import it.ilmiotreno.app.ui.components.TimelineStopRow
import it.ilmiotreno.app.ui.components.timelineSegmentProgress
import it.ilmiotreno.app.ui.theme.IlMioTrenoTheme
import it.ilmiotreno.app.ui.theme.IlMioTrenoThemeTokens
import it.ilmiotreno.app.ui.theme.LocalSemanticColors
import it.ilmiotreno.app.ui.viewmodel.TimelineStopUi
import it.ilmiotreno.app.ui.viewmodel.TrainUiState
import it.ilmiotreno.app.ui.viewmodel.TrainViewModel
import org.koin.androidx.compose.koinViewModel

@Composable
fun TrainScreen(
    viewModel: TrainViewModel = koinViewModel(),
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) {
        viewModel.consumeNotificationPermissionRequest()
        viewModel.confirmStartTrip()
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        if (grants.values.any { it }) {
            viewModel.refreshGps()
        }
    }

    LaunchedEffect(state.requestNotificationPermission) {
        if (!state.requestNotificationPermission) return@LaunchedEffect
        if (Build.VERSION.SDK_INT >= 33) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            viewModel.consumeNotificationPermissionRequest()
            viewModel.confirmStartTrip()
        }
    }

    TrainScreenContent(
        state = state,
        onQueryChange = viewModel::onQueryChange,
        onSearch = viewModel::search,
        onRetry = viewModel::retry,
        onSelectCorsa = viewModel::selectCorsa,
        onDismissCorse = viewModel::dismissCorsePicker,
        onSelectHabitual = viewModel::selectHabitual,
        onSalita = viewModel::setSalita,
        onDiscesa = viewModel::setDiscesa,
        onGps = {
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                ),
            )
        },
        onToggleTrip = viewModel::toggleTripMode,
        onToggleHabitual = viewModel::toggleHabitual,
        onDismissBanner = viewModel::dismissPlatformBanner,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrainScreenContent(
    state: TrainUiState,
    onQueryChange: (String) -> Unit,
    onSearch: () -> Unit,
    onRetry: () -> Unit,
    onSelectCorsa: (CorsaAutocomplete) -> Unit,
    onDismissCorse: () -> Unit,
    onSelectHabitual: (HabitualTrain) -> Unit,
    onSalita: (String) -> Unit,
    onDiscesa: (String) -> Unit,
    onGps: () -> Unit,
    onToggleTrip: () -> Unit,
    onToggleHabitual: () -> Unit,
    onDismissBanner: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val semantic = LocalSemanticColors.current
    val radius = IlMioTrenoThemeTokens.CardCornerDp.dp
    val treno = state.treno
    val position = state.avanzamento?.posizione ?: 0.0
    val loading = state.isSearching || state.isLoading

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "top-pad") { Spacer(Modifier.height(12.dp)) }

            item(key = "habitual") {
                HabitualTrainChips(
                    params = HabitualTrainChipsParams(state.habitualTrains),
                    onSelect = onSelectHabitual,
                )
            }

            item(key = "search") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = state.query,
                        onValueChange = onQueryChange,
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        placeholder = { Text("Numero treno") },
                        shape = RoundedCornerShape(radius),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.onBackground,
                            unfocusedBorderColor = semantic.line,
                            focusedContainerColor = semantic.card,
                            unfocusedContainerColor = semantic.card,
                        ),
                    )
                    Button(
                        onClick = onSearch,
                        enabled = !state.isSearching,
                        shape = RoundedCornerShape(radius),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.onBackground,
                            contentColor = MaterialTheme.colorScheme.background,
                        ),
                    ) {
                        Icon(Icons.Default.Search, contentDescription = "Cerca")
                    }
                }
            }

            state.error?.let { err ->
                item(key = "error") {
                    ErrorRetryCard(message = err, onRetry = onRetry)
                }
            }

            if (treno != null) {
                state.platformChangedBanner?.let { banner ->
                    item(key = "platform-banner") {
                        Surface(
                            onClick = onDismissBanner,
                            shape = RoundedCornerShape(radius),
                            color = semantic.warn.copy(alpha = 0.16f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = banner,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = semantic.warn,
                                modifier = Modifier.padding(14.dp),
                            )
                        }
                    }
                }

                item(key = "detail-card") {
                    Surface(
                        shape = RoundedCornerShape(radius),
                        color = semantic.card,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = listOfNotNull(
                                    treno.compNumeroTreno ?: treno.numeroTreno?.toString(),
                                    treno.origine?.let { TrainLogic.titolo(it) },
                                    treno.destinazione?.let { "→ ${TrainLogic.titolo(it)}" },
                                ).joinToString(" · "),
                                style = MaterialTheme.typography.titleMedium,
                                textAlign = TextAlign.Center,
                            )
                            Spacer(Modifier.height(8.dp))
                            DelayBadge(
                                params = DelayBadgeParams(
                                    ritardoMinuti = treno.ritardo,
                                    nonPartito = treno.nonPartito,
                                    arrivato = treno.arrivato,
                                ),
                            )
                            BinarioHero(params = BinarioHeroParams(state.binario))
                        }
                    }
                }

                item(key = "salita-discesa") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        StationDropdownField(
                            label = "Salgo a",
                            value = state.salita,
                            options = state.fermateOptions,
                            onSelect = onSalita,
                            modifier = Modifier.weight(1f),
                        )
                        StationDropdownField(
                            label = "Scendo a",
                            value = state.discesa,
                            options = state.fermateOptions,
                            onSelect = onDiscesa,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                item(key = "actions") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedButton(
                                onClick = onGps,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(radius),
                            ) {
                                Icon(Icons.Default.MyLocation, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text(if (state.gpsActive) "GPS on" else "GPS")
                            }
                            OutlinedButton(
                                onClick = onToggleHabitual,
                                enabled = state.salita != null && state.discesa != null,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(radius),
                            ) {
                                Icon(
                                    if (state.isHabitual) Icons.Filled.Star else Icons.Outlined.StarBorder,
                                    contentDescription = null,
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(if (state.isHabitual) "Abituale" else "Salva abituale")
                            }
                        }
                        state.gpsHint?.let {
                            Text(
                                text = it,
                                style = MaterialTheme.typography.bodySmall,
                                color = semantic.muted,
                            )
                        }
                        Button(
                            onClick = onToggleTrip,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(radius),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (state.isTripActive) {
                                    semantic.bad
                                } else {
                                    MaterialTheme.colorScheme.onBackground
                                },
                            ),
                        ) {
                            Text(
                                if (state.isTripActive) {
                                    "Termina modalità viaggio"
                                } else {
                                    "Modalità viaggio"
                                },
                            )
                        }
                        Text(
                            text = "Fermate",
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                }

                itemsIndexed(
                    items = state.stops,
                    key = { _, stop -> stop.key },
                ) { index, stop ->
                    Surface(
                        color = semantic.card,
                        shape = when {
                            index == 0 && state.stops.size == 1 -> RoundedCornerShape(radius)
                            index == 0 -> RoundedCornerShape(topStart = radius, topEnd = radius)
                            index == state.stops.lastIndex ->
                                RoundedCornerShape(bottomStart = radius, bottomEnd = radius)
                            else -> RoundedCornerShape(0.dp)
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        TimelineStopRow(
                            stop = stop,
                            isFirst = index == 0,
                            isLast = index == state.stops.lastIndex,
                            lineProgress = timelineSegmentProgress(
                                index = index,
                                position = position,
                                count = state.stops.size,
                            ),
                        )
                    }
                }
            }

            item(key = "bottom-spacer") {
                Spacer(Modifier.height(24.dp))
            }
        }

        ThinLoadingBar(
            visible = loading,
            modifier = Modifier.align(Alignment.TopCenter),
        )
    }

    if (state.showCorsePicker) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = onDismissCorse,
            sheetState = sheetState,
            containerColor = semantic.card,
            shape = RoundedCornerShape(topStart = radius, topEnd = radius),
        ) {
            CorsePicker(
                corse = state.corse,
                onSelect = onSelectCorsa,
                onDismiss = onDismissCorse,
            )
        }
    }
}

@Composable
fun CorsePicker(
    corse: List<CorsaAutocomplete>,
    onSelect: (CorsaAutocomplete) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val semantic = LocalSemanticColors.current
    Column(modifier = modifier.fillMaxWidth().padding(bottom = 24.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Scegli la corsa", style = MaterialTheme.typography.titleMedium)
            Text(
                text = "Chiudi",
                style = MaterialTheme.typography.labelLarge,
                color = semantic.muted,
                modifier = Modifier
                    .clickable(onClick = onDismiss)
                    .semantics { contentDescription = "Chiudi scelta corsa" }
                    .padding(8.dp),
            )
        }
        HorizontalDivider(color = semantic.line)
        LazyColumn {
            items(
                items = corse,
                key = { corsa -> "${corsa.numero}-${corsa.codOrigine}-${corsa.timestamp}" },
            ) { corsa ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelect(corsa) }
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                        .semantics {
                            contentDescription = corsa.label.ifBlank { "Treno ${corsa.numero}" }
                        },
                ) {
                    Text(
                        text = corsa.label.ifBlank { "Treno ${corsa.numero}" },
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
                HorizontalDivider(color = semantic.line)
            }
        }
    }
}

@Preview(name = "Treno light 1.3", fontScale = 1.3f, showBackground = true, heightDp = 800)
@Composable
private fun TrainPreviewLight() {
    IlMioTrenoTheme(darkTheme = false) {
        TrainScreenContent(
            state = previewTrainState(),
            onQueryChange = {},
            onSearch = {},
            onRetry = {},
            onSelectCorsa = {},
            onDismissCorse = {},
            onSelectHabitual = {},
            onSalita = {},
            onDiscesa = {},
            onGps = {},
            onToggleTrip = {},
            onToggleHabitual = {},
            onDismissBanner = {},
        )
    }
}

@Preview(
    name = "Treno dark 1.3",
    fontScale = 1.3f,
    uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES,
    heightDp = 800,
)
@Composable
private fun TrainPreviewDark() {
    IlMioTrenoTheme(darkTheme = true) {
        TrainScreenContent(
            state = previewTrainState(error = "Servizio orari non disponibile.", loading = true),
            onQueryChange = {},
            onSearch = {},
            onRetry = {},
            onSelectCorsa = {},
            onDismissCorse = {},
            onSelectHabitual = {},
            onSalita = {},
            onDiscesa = {},
            onGps = {},
            onToggleTrip = {},
            onToggleHabitual = {},
            onDismissBanner = {},
        )
    }
}

@Preview(name = "Corse light 1.3", fontScale = 1.3f, showBackground = true)
@Composable
private fun CorsePreviewLight() {
    IlMioTrenoTheme(darkTheme = false) {
        CorsePicker(
            corse = previewCorse(),
            onSelect = {},
            onDismiss = {},
        )
    }
}

@Preview(
    name = "Corse dark 1.3",
    fontScale = 1.3f,
    uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES,
)
@Composable
private fun CorsePreviewDark() {
    IlMioTrenoTheme(darkTheme = true) {
        CorsePicker(
            corse = previewCorse(),
            onSelect = {},
            onDismiss = {},
        )
    }
}

private fun previewCorse() = listOf(
    CorsaAutocomplete(label = "RV 2264 · Venezia → Udine", numero = "2264", codOrigine = "S02593", timestamp = "1"),
    CorsaAutocomplete(label = "RV 2264 · Treviso → Udine", numero = "2264", codOrigine = "S02700", timestamp = "2"),
)

private fun previewTrainState(
    error: String? = null,
    loading: Boolean = false,
) = TrainUiState(
    query = "2264",
    habitualTrains = listOf(HabitualTrain(numero = "2264", salita = "Venezia", discesa = "Udine")),
    selectedCorsa = CorsaAutocomplete(numero = "2264", label = "RV 2264"),
    treno = AndamentoTreno(
        numeroTreno = 2264,
        origine = "VENEZIA S. LUCIA",
        destinazione = "UDINE",
        ritardo = 4,
        compNumeroTreno = "RV 2264",
    ),
    binario = BinarioStato(numero = "3", tipo = TipoBinario.Effettivo, programmato = "2"),
    salita = "Venezia Santa Lucia",
    discesa = "Udine",
    fermateOptions = listOf("Venezia Santa Lucia", "Treviso Centrale", "Udine"),
    stops = listOf(
        TimelineStopUi("s0", "Venezia Santa Lucia", "17:12", null, "17:14", true, false, true, false, false),
        TimelineStopUi("s1", "Treviso Centrale", "17:49", "17:54", null, false, true, false, false, false),
        TimelineStopUi("s2", "Udine", "18:41", "18:46", null, false, false, false, true, false),
    ),
    isHabitual = true,
    isLoading = loading,
    error = error,
)
