package it.ilmiotreno.app.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import it.ilmiotreno.app.domain.logic.TrainLogic
import it.ilmiotreno.app.domain.model.PartenzaBoard
import it.ilmiotreno.app.ui.components.DelayBadge
import it.ilmiotreno.app.ui.components.DelayBadgeParams
import it.ilmiotreno.app.ui.components.HabitualStationChips
import it.ilmiotreno.app.ui.components.HabitualStationChipsParams
import it.ilmiotreno.app.ui.components.NearestStationButton
import it.ilmiotreno.app.ui.components.StationPicker
import it.ilmiotreno.app.ui.components.StationPickerParams
import it.ilmiotreno.app.ui.theme.IlMioTrenoThemeTokens
import it.ilmiotreno.app.ui.theme.LocalSemanticColors
import it.ilmiotreno.app.ui.viewmodel.DeparturesUiState
import it.ilmiotreno.app.ui.viewmodel.DeparturesViewModel
import org.koin.androidx.compose.koinViewModel

@Composable
fun DeparturesScreen(
    onOpenTrain: (numero: String) -> Unit,
    viewModel: DeparturesViewModel = koinViewModel(),
    modifier: Modifier = Modifier,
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
        modifier = modifier,
    )
}

@Composable
fun DeparturesScreenContent(
    state: DeparturesUiState,
    onQueryChange: (String) -> Unit,
    onSelectSuggestion: (it.ilmiotreno.app.domain.model.StazioneAutocomplete) -> Unit,
    onClearQuery: () -> Unit,
    onSelectHabitual: (it.ilmiotreno.app.domain.model.HabitualStation) -> Unit,
    onToggleHabitual: () -> Unit,
    onNearest: () -> Unit,
    onOpenTrain: (numero: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val semantic = LocalSemanticColors.current
    val radius = IlMioTrenoThemeTokens.CardCornerDp.dp

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "title") {
            Text(
                text = "Partenze",
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.padding(top = 16.dp),
            )
        }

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

        if (state.isLoading) {
            item(key = "loading") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                ) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.onBackground)
                }
            }
        }

        state.error?.let { err ->
            item(key = "error") {
                Text(text = err, color = semantic.bad, style = MaterialTheme.typography.bodyMedium)
            }
        }

        if (state.departures.isNotEmpty()) {
            item(key = "list-header") {
                Text(
                    text = "Partenze",
                    style = MaterialTheme.typography.titleMedium,
                )
            }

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
}

@Composable
private fun DepartureRow(
    partenza: PartenzaBoard,
    shape: RoundedCornerShape,
    showDivider: Boolean,
    onClick: () -> Unit,
) {
    val semantic = LocalSemanticColors.current
    val binario = partenza.binarioEffettivoPartenzaDescrizione
        ?: partenza.binarioProgrammatoPartenzaDescrizione
        ?: "–"
    Surface(
        shape = shape,
        color = semantic.card,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = partenza.compNumeroTreno
                            ?: partenza.numeroTreno?.toString()
                            ?: "—",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = TrainLogic.titolo(partenza.destinazione),
                        style = MaterialTheme.typography.bodyMedium,
                        color = semantic.muted,
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = partenza.compOrarioPartenza ?: "--:--",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = "Bin. $binario",
                        style = MaterialTheme.typography.bodySmall,
                        color = semantic.muted,
                    )
                    Spacer(Modifier.height(4.dp))
                    DelayBadge(
                        params = DelayBadgeParams(ritardoMinuti = partenza.ritardo),
                    )
                }
            }
            if (showDivider) {
                HorizontalDivider(color = semantic.line, modifier = Modifier.padding(horizontal = 16.dp))
            }
        }
    }
}
