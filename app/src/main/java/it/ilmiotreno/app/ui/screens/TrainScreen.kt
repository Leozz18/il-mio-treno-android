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
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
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
import it.ilmiotreno.app.ui.components.PastStopsToggle
import it.ilmiotreno.app.ui.components.StationDropdownField
import it.ilmiotreno.app.ui.components.ThinLoadingBar
import it.ilmiotreno.app.ui.components.TimelineStopRow
import it.ilmiotreno.app.ui.components.TripInProgressCard
import it.ilmiotreno.app.ui.components.TripInProgressParams
import it.ilmiotreno.app.ui.components.timelineSegmentProgress
import it.ilmiotreno.app.ui.components.trainMarkerFraction
import it.ilmiotreno.app.ui.util.motionSpec
import it.ilmiotreno.app.ui.util.rememberReduceMotion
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
    contentPadding: androidx.compose.foundation.layout.PaddingValues = androidx.compose.foundation.layout.PaddingValues(0.dp),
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
        contentPadding = contentPadding,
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
    contentPadding: androidx.compose.foundation.layout.PaddingValues = androidx.compose.foundation.layout.PaddingValues(0.dp),
) {
    val semantic = LocalSemanticColors.current
    val radius = IlMioTrenoThemeTokens.CardCornerDp.dp
    val treno = state.treno
    val position = state.avanzamento?.posizione ?: 0.0
    val loading = state.isSearching || state.isLoading
    val reduceMotion = rememberReduceMotion()
    val listState = rememberLazyListState()
    var pastExpanded by rememberSaveable { mutableStateOf(false) }
    val currentStopIndex = state.stops.indexOfFirst { it.isCurrent }.takeIf { it >= 0 }
        ?: state.stops.indexOfFirst { !it.isPassed }.takeIf { it >= 0 }
        ?: 0
    val pastCount = currentStopIndex.coerceAtMost(state.stops.size)
    val salitaIndex = state.stops.indexOfFirst { it.isSalita }
    val discesaIndex = state.stops.indexOfFirst { it.isDiscesa }
    val segmentLo = if (salitaIndex >= 0 && discesaIndex >= 0) minOf(salitaIndex, discesaIndex) else -1
    val segmentHi = if (salitaIndex >= 0 && discesaIndex >= 0) maxOf(salitaIndex, discesaIndex) else -1

    LaunchedEffect(state.stops.getOrNull(currentStopIndex)?.key, pastExpanded, state.isTripActive, treno != null) {
        if (treno == null || state.stops.isEmpty()) return@LaunchedEffect
        var prefix = 1
        prefix += if (state.isTripActive) 2 else 2
        if (state.error != null) prefix += 1
        prefix += 1
        prefix += 3
        if (pastCount > 0) prefix += 1
        val visibleOffset = if (!pastExpanded && pastCount > 0) 0 else currentStopIndex
        val target = prefix + visibleOffset
        if (reduceMotion) {
            listState.scrollToItem(target)
        } else {
            listState.animateScrollToItem(target)
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            contentPadding = contentPadding,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "top-pad") { Spacer(Modifier.height(12.dp)) }

            if (state.isTripActive) {
                item(key = "trip-card") {
                    TripInProgressCard(
                        params = TripInProgressParams(
                            progress = state.tripProgress,
                            nextStop = state.nextStopName,
                            delayMinutes = treno?.ritardo ?: 0,
                            expectedArrival = state.expectedArrival,
                            nonPartito = treno?.nonPartito == true,
                            arrivato = treno?.arrivato == true,
                        ),
                    )
                }
                item(key = "compact-search") {
                    CompactSearchRow(
                        query = state.query,
                        searching = state.isSearching,
                        habitual = state.habitualTrains,
                        onQueryChange = onQueryChange,
                        onSearch = onSearch,
                        onSelectHabitual = onSelectHabitual,
                    )
                }
            } else {
                item(key = "habitual") {
                    HabitualTrainChips(
                        params = HabitualTrainChipsParams(state.habitualTrains),
                        onSelect = onSelectHabitual,
                    )
                }
                item(key = "search") {
                    SearchRow(
                        query = state.query,
                        searching = state.isSearching,
                        onQueryChange = onQueryChange,
                        onSearch = onSearch,
                    )
                }
            }

            state.error?.let { err ->
                item(key = "error") {
                    ErrorRetryCard(message = err, onRetry = onRetry)
                }
            }

            if (treno != null) {
                item(key = "platform-banner") {
                    AnimatedVisibility(
                        visible = state.platformChangedBanner != null,
                        enter = fadeIn(motionSpec(reduceMotion, 180)),
                        exit = fadeOut(motionSpec(reduceMotion, 140)),
                    ) {
                        val banner = state.platformChangedBanner.orEmpty()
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
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateContentSize(animationSpec = motionSpec(reduceMotion, 220)),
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
                            BinarioHero(
                                params = BinarioHeroParams(
                                    binario = state.binario,
                                    trainId = state.selectedCorsa?.let {
                                        "${it.numero}-${it.codOrigine}-${it.timestamp}"
                                    } ?: state.treno?.numeroTreno?.toString(),
                                ),
                            )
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
                                    semantic.accent
                                },
                                contentColor = if (state.isTripActive) {
                                    MaterialTheme.colorScheme.background
                                } else {
                                    semantic.onAccent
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

                if (pastCount > 0) {
                    item(key = "past-toggle") {
                        Surface(
                            color = semantic.card,
                            shape = RoundedCornerShape(topStart = radius, topEnd = radius),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            PastStopsToggle(
                                count = pastCount,
                                expanded = pastExpanded,
                                onToggle = { pastExpanded = !pastExpanded },
                            )
                        }
                    }
                }

                val visibleStops = if (!pastExpanded && pastCount > 0) {
                    state.stops.drop(pastCount)
                } else {
                    state.stops
                }
                val indexOffset = if (!pastExpanded && pastCount > 0) pastCount else 0

                itemsIndexed(
                    items = visibleStops,
                    key = { _, stop -> stop.key },
                ) { visibleIndex, stop ->
                    val index = visibleIndex + indexOffset
                    val isFirstVisible = visibleIndex == 0 && pastCount == 0
                    val isFirstAfterToggle = visibleIndex == 0 && pastCount > 0 && !pastExpanded
                    Surface(
                        color = semantic.card,
                        shape = when {
                            visibleStops.size == 1 && pastCount == 0 -> RoundedCornerShape(radius)
                            isFirstVisible -> RoundedCornerShape(topStart = radius, topEnd = radius)
                            visibleIndex == visibleStops.lastIndex ->
                                RoundedCornerShape(bottomStart = radius, bottomEnd = radius)
                            else -> RoundedCornerShape(0.dp)
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        TimelineStopRow(
                            stop = stop,
                            isFirst = index == 0 || isFirstAfterToggle,
                            isLast = index == state.stops.lastIndex,
                            lineProgress = timelineSegmentProgress(
                                index = index,
                                position = position,
                                count = state.stops.size,
                            ),
                            dimmed = segmentLo >= 0 && (index < segmentLo || index > segmentHi),
                            trainMarkerFraction = trainMarkerFraction(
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
private fun SearchRow(
    query: String,
    searching: Boolean,
    onQueryChange: (String) -> Unit,
    onSearch: () -> Unit,
) {
    val semantic = LocalSemanticColors.current
    val radius = IlMioTrenoThemeTokens.CardCornerDp.dp
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        OutlinedTextField(
            value = query,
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
            enabled = !searching,
            shape = RoundedCornerShape(radius),
            colors = ButtonDefaults.buttonColors(
                containerColor = semantic.accent,
                contentColor = semantic.onAccent,
            ),
        ) {
            Icon(Icons.Default.Search, contentDescription = "Cerca")
        }
    }
}

@Composable
private fun CompactSearchRow(
    query: String,
    searching: Boolean,
    habitual: List<HabitualTrain>,
    onQueryChange: (String) -> Unit,
    onSearch: () -> Unit,
    onSelectHabitual: (HabitualTrain) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SearchRow(
            query = query,
            searching = searching,
            onQueryChange = onQueryChange,
            onSearch = onSearch,
        )
        if (habitual.isNotEmpty()) {
            HabitualTrainChips(
                params = HabitualTrainChipsParams(habitual),
                onSelect = onSelectHabitual,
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
            state = previewTrainState(
                error = "Servizio orari non disponibile.",
                loading = true,
                tripActive = true,
            ),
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
    tripActive: Boolean = false,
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
    isTripActive = tripActive,
    isLoading = loading,
    error = error,
    tripProgress = 0.42f,
    nextStopName = "Treviso Centrale",
    expectedArrival = "18:46",
    avanzamento = it.ilmiotreno.app.domain.model.Avanzamento(
        posizione = 1.4,
        prossima = 1,
        da = 0,
        frazione = 0.4,
        stato = "in-viaggio",
        fonte = "orario",
    ),
)
