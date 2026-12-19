package it.ilmiotreno.app.ui.screens

import android.Manifest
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import it.ilmiotreno.app.domain.logic.TrainLogic
import it.ilmiotreno.app.domain.model.HabitualStation
import it.ilmiotreno.app.domain.model.PartenzaBoard
import it.ilmiotreno.app.domain.model.StazioneAutocomplete
import it.ilmiotreno.app.ui.components.DelayBadge
import it.ilmiotreno.app.ui.components.DelayBadgeParams
import it.ilmiotreno.app.ui.components.ErrorRetryCard
import it.ilmiotreno.app.ui.components.HabitualStationChips
import it.ilmiotreno.app.ui.components.HabitualStationChipsParams
import it.ilmiotreno.app.ui.components.NearestStationButton
import it.ilmiotreno.app.ui.components.StationPicker
import it.ilmiotreno.app.ui.components.StationPickerParams
import it.ilmiotreno.app.ui.components.ThinLoadingBar
import it.ilmiotreno.app.ui.theme.IlMioTrenoTheme
import it.ilmiotreno.app.ui.theme.IlMioTrenoThemeTokens
import it.ilmiotreno.app.ui.theme.LocalSemanticColors
import it.ilmiotreno.app.ui.theme.TabularTimeStyle
import it.ilmiotreno.app.ui.viewmodel.DeparturesUiState
import it.ilmiotreno.app.ui.viewmodel.DeparturesViewModel
import org.koin.androidx.compose.koinViewModel

@Composable
fun DeparturesScreen(
    onOpenTrain: (numero: String) -> Unit,
    viewModel: DeparturesViewModel = koinViewModel(),
    modifier: Modifier = Modifier,
    contentPadding: androidx.compose.foundation.layout.PaddingValues = androidx.compose.foundation.layout.PaddingValues(0.dp),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        if (grants.values.any { it }) {
            viewModel.findNearestStation()
        }
    }

    DeparturesScreenContent(
        state = state,
        onQueryChange = viewModel::onQueryChange,
        onSelectSuggestion = viewModel::selectSuggestion,
        onClearQuery = {
            viewModel.onQueryChange("")
            viewModel.dismissSuggestions()
        },
        onSelectHabitual = viewModel::selectHabitual,
        onToggleHabitual = viewModel::toggleHabitual,
        onNearest = {
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                ),
            )
        },
        onOpenTrain = onOpenTrain,
        onRetry = viewModel::refresh,
        modifier = modifier,
        contentPadding = contentPadding,
    )
}

@Composable
fun DeparturesScreenContent(
    state: DeparturesUiState,
    onQueryChange: (String) -> Unit,
    onSelectSuggestion: (StazioneAutocomplete) -> Unit,
    onClearQuery: () -> Unit,
    onSelectHabitual: (HabitualStation) -> Unit,
    onToggleHabitual: () -> Unit,
    onNearest: () -> Unit,
    onOpenTrain: (numero: String) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: androidx.compose.foundation.layout.PaddingValues = androidx.compose.foundation.layout.PaddingValues(0.dp),
) {
    val semantic = LocalSemanticColors.current
    val radius = IlMioTrenoThemeTokens.CardCornerDp.dp

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            contentPadding = contentPadding,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "top-pad") { Spacer(Modifier.height(12.dp)) }

            item(key = "habitual") {
                HabitualStationChips(
                    params = HabitualStationChipsParams(state.habitualStations),
                    onSelect = onSelectHabitual,
                )
            }

            item(key = "search") {
                StationPicker(
                    params = StationPickerParams(
                        query = state.query,
                        suggestions = state.suggestions,
                        showSuggestions = state.showSuggestions,
                        placeholder = "Cerca stazione",
                    ),
                    onQueryChange = onQueryChange,
                    onSelect = onSelectSuggestion,
                    onClear = onClearQuery,
                )
            }

            item(key = "gps") {
                NearestStationButton(
                    locating = state.isLocating,
                    onClick = onNearest,
                )
            }

            state.nearestHint?.let { hint ->
                item(key = "nearest-hint") {
                    Text(
                        text = hint,
                        style = MaterialTheme.typography.bodySmall,
                        color = semantic.muted,
                    )
                }
            }

            state.selectedStation?.let { station ->
                item(key = "station-header") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = TrainLogic.titolo(station.nome),
                                style = MaterialTheme.typography.titleLarge,
                            )
                            Text(
                                text = station.codice,
                                style = MaterialTheme.typography.bodySmall,
                                color = semantic.muted,
                            )
                        }
                        IconButton(onClick = onToggleHabitual) {
                            Icon(
                                imageVector = if (state.isHabitual) {
                                    Icons.Filled.Star
                                } else {
                                    Icons.Outlined.StarBorder
                                },
                                contentDescription = if (state.isHabitual) {
                                    "Rimuovi abituale"
                                } else {
                                    "Salva stazione abituale"
                                },
                            )
                        }
                    }
                }
            }

            state.error?.let { err ->
                item(key = "error") {
                    ErrorRetryCard(message = err, onRetry = onRetry)
                }
            }

            if (state.departures.isNotEmpty()) {
                itemsIndexed(
                    items = state.departures,
                    key = { index, p ->
                        "${p.compNumeroTreno ?: p.numeroTreno}-$index-${p.compOrarioPartenza}"
                    },
                ) { index, partenza ->
                    DepartureRow(
                        partenza = partenza,
                        shape = when {
                            index == 0 && state.departures.size == 1 -> RoundedCornerShape(radius)
                            index == 0 -> RoundedCornerShape(topStart = radius, topEnd = radius)
                            index == state.departures.lastIndex ->
                                RoundedCornerShape(bottomStart = radius, bottomEnd = radius)
                            else -> RoundedCornerShape(0.dp)
                        },
                        showDivider = index < state.departures.lastIndex,
                        onClick = {
                            val numero = partenza.numeroTreno?.toString()
                                ?: partenza.compNumeroTreno?.filter { it.isDigit() }
                            if (!numero.isNullOrBlank()) onOpenTrain(numero)
                        },
                    )
                }
            }

            item(key = "bottom") { Spacer(Modifier.height(24.dp)) }
        }

        ThinLoadingBar(
            visible = state.isLoading,
            modifier = Modifier.align(Alignment.TopCenter),
        )
    }
}

@Composable
internal fun DepartureRow(
    partenza: PartenzaBoard,
    shape: RoundedCornerShape,
    showDivider: Boolean,
    onClick: () -> Unit,
) {
    val semantic = LocalSemanticColors.current
    val binario = partenza.binarioEffettivoPartenzaDescrizione
        ?: partenza.binarioProgrammatoPartenzaDescrizione
        ?: "–"
    val numero = partenza.compNumeroTreno
        ?: partenza.numeroTreno?.toString()
        ?: "—"
    val orario = partenza.compOrarioPartenza ?: "--:--"
    val destinazione = TrainLogic.titolo(partenza.destinazione)
    Surface(
        shape = shape,
        color = semantic.card,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .semantics {
                contentDescription = "$orario, $destinazione, treno $numero, binario $binario"
            },
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = orario,
                    style = MaterialTheme.typography.headlineMedium.merge(TabularTimeStyle),
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(end = 12.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = destinazione,
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = numero,
                        style = MaterialTheme.typography.bodySmall,
                        color = semantic.muted,
                    )
                    Spacer(Modifier.height(4.dp))
                    DelayBadge(
                        params = DelayBadgeParams(ritardoMinuti = partenza.ritardo),
                    )
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = semantic.line.copy(alpha = 0.7f),
                ) {
                    Text(
                        text = binario,
                        style = MaterialTheme.typography.titleMedium.merge(TabularTimeStyle),
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }
            }
            if (showDivider) {
                HorizontalDivider(color = semantic.line, modifier = Modifier.padding(horizontal = 16.dp))
            }
        }
    }
}

@Preview(name = "Partenze light 1.3", fontScale = 1.3f, showBackground = true, heightDp = 800)
@Composable
private fun DeparturesPreviewLight() {
    IlMioTrenoTheme(darkTheme = false) {
        DeparturesScreenContent(
            state = previewDepartures(),
            onQueryChange = {},
            onSelectSuggestion = {},
            onClearQuery = {},
            onSelectHabitual = {},
            onToggleHabitual = {},
            onNearest = {},
            onOpenTrain = {},
            onRetry = {},
        )
    }
}

@Preview(
    name = "Partenze dark 1.3",
    fontScale = 1.3f,
    uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES,
    heightDp = 800,
)
@Composable
private fun DeparturesPreviewDark() {
    IlMioTrenoTheme(darkTheme = true) {
        DeparturesScreenContent(
            state = previewDepartures(error = "Rete assente.", loading = true),
            onQueryChange = {},
            onSelectSuggestion = {},
            onClearQuery = {},
            onSelectHabitual = {},
            onToggleHabitual = {},
            onNearest = {},
            onOpenTrain = {},
            onRetry = {},
        )
    }
}

private fun previewDepartures(
    error: String? = null,
    loading: Boolean = false,
) = DeparturesUiState(
    query = "Treviso",
    selectedStation = StazioneAutocomplete(nome = "TREVISO CENTRALE", codice = "S02700"),
    habitualStations = listOf(HabitualStation(codice = "S02700", nome = "Treviso Centrale")),
    departures = listOf(
        PartenzaBoard(
            numeroTreno = 2264,
            destinazione = "UDINE",
            ritardo = 3,
            compOrarioPartenza = "17:49",
            compNumeroTreno = "RV 2264",
            binarioEffettivoPartenzaDescrizione = "2",
        ),
        PartenzaBoard(
            numeroTreno = 175,
            destinazione = "VENEZIA SANTA LUCIA",
            ritardo = 0,
            compOrarioPartenza = "18:05",
            compNumeroTreno = "R 175",
            binarioProgrammatoPartenzaDescrizione = "1",
        ),
    ),
    isLoading = loading,
    error = error,
)
