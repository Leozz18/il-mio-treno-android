package it.ilmiotreno.app.ui.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import it.ilmiotreno.app.domain.model.HabitualStation
import it.ilmiotreno.app.domain.model.HabitualTrain
import it.ilmiotreno.app.ui.theme.LocalSemanticColors

@Immutable
data class HabitualTrainChipsParams(
    val trains: List<HabitualTrain>,
)

@Immutable
data class HabitualStationChipsParams(
    val stations: List<HabitualStation>,
)

@Composable
fun HabitualTrainChips(
    params: HabitualTrainChipsParams,
    onSelect: (HabitualTrain) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (params.trains.isEmpty()) return
    val semantic = LocalSemanticColors.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        params.trains.forEach { train ->
            AssistChip(
                onClick = { onSelect(train) },
                label = {
                    Text(
                        text = "★ ${train.numero}",
                        style = MaterialTheme.typography.labelLarge,
                    )
                },
                shape = RoundedCornerShape(12.dp),
                colors = AssistChipDefaults.assistChipColors(
                    containerColor = semantic.accent.copy(alpha = 0.12f),
                    labelColor = semantic.accent,
                ),
                border = AssistChipDefaults.assistChipBorder(
                    enabled = true,
                    borderColor = semantic.accent.copy(alpha = 0.45f),
                ),
                modifier = Modifier.padding(vertical = 2.dp),
            )
        }
    }
}

@Composable
fun HabitualStationChips(
    params: HabitualStationChipsParams,
    onSelect: (HabitualStation) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (params.stations.isEmpty()) return
    val semantic = LocalSemanticColors.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        params.stations.forEach { station ->
            AssistChip(
                onClick = { onSelect(station) },
                label = {
                    Text(
                        text = "★ ${station.nome}",
                        style = MaterialTheme.typography.labelLarge,
                    )
                },
                shape = RoundedCornerShape(12.dp),
                colors = AssistChipDefaults.assistChipColors(
                    containerColor = semantic.accent.copy(alpha = 0.12f),
                    labelColor = semantic.accent,
                ),
                border = AssistChipDefaults.assistChipBorder(
                    enabled = true,
                    borderColor = semantic.accent.copy(alpha = 0.45f),
                ),
            )
        }
    }
}
