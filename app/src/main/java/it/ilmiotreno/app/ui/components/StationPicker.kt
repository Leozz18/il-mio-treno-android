package it.ilmiotreno.app.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import it.ilmiotreno.app.domain.model.StazioneAutocomplete
import it.ilmiotreno.app.domain.logic.TrainLogic
import it.ilmiotreno.app.ui.theme.IlMioTrenoThemeTokens
import it.ilmiotreno.app.ui.theme.LocalSemanticColors

@Immutable
data class StationPickerParams(
    val query: String,
    val suggestions: List<StazioneAutocomplete>,
    val showSuggestions: Boolean,
    val placeholder: String = "Cerca stazione",
)

@Composable
fun StationPicker(
    params: StationPickerParams,
    onQueryChange: (String) -> Unit,
    onSelect: (StazioneAutocomplete) -> Unit,
    onClear: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val semantic = LocalSemanticColors.current
    val radius = IlMioTrenoThemeTokens.CardCornerDp.dp

    Column(modifier = modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = params.query,
            onValueChange = onQueryChange,
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            placeholder = { Text(params.placeholder) },
            leadingIcon = {
                Icon(Icons.Default.Search, contentDescription = null)
            },
            trailingIcon = {
                if (params.query.isNotEmpty()) {
                    IconButton(onClick = onClear) {
                        Icon(Icons.Default.Clear, contentDescription = "Cancella")
                    }
                }
            },
            shape = RoundedCornerShape(radius),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = MaterialTheme.colorScheme.onBackground,
                unfocusedBorderColor = semantic.line,
                focusedContainerColor = semantic.card,
                unfocusedContainerColor = semantic.card,
            ),
        )

        if (params.showSuggestions && params.suggestions.isNotEmpty()) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                shape = RoundedCornerShape(radius),
                color = semantic.card,
                tonalElevation = 0.dp,
                shadowElevation = 2.dp,
            ) {
                Column {
                    params.suggestions.take(8).forEachIndexed { index, station ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelect(station) }
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                        ) {
                            Text(
                                text = TrainLogic.titolo(station.nome),
                                style = MaterialTheme.typography.bodyLarge,
                            )
                            Text(
                                text = station.codice,
                                style = MaterialTheme.typography.bodySmall,
                                color = semantic.muted,
                            )
                        }
                        if (index < params.suggestions.take(8).lastIndex) {
                            HorizontalDivider(color = semantic.line)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun StationDropdownField(
    label: String,
    value: String?,
    options: List<String>,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    val semantic = LocalSemanticColors.current
    val radius = IlMioTrenoThemeTokens.CardCornerDp.dp

    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = semantic.muted,
            modifier = Modifier.padding(bottom = 4.dp),
        )
        Surface(
            onClick = { if (options.isNotEmpty()) expanded = !expanded },
            shape = RoundedCornerShape(radius),
            color = semantic.card,
            border = androidx.compose.foundation.BorderStroke(1.dp, semantic.line),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = value ?: "Seleziona",
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            )
        }
        if (expanded) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                shape = RoundedCornerShape(radius),
                color = semantic.card,
                shadowElevation = 2.dp,
            ) {
                Column {
                    options.forEachIndexed { index, option ->
                        Text(
                            text = option,
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onSelect(option)
                                    expanded = false
                                }
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                        )
                        if (index < options.lastIndex) {
                            HorizontalDivider(color = semantic.line)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun NearestStationButton(
    locating: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    androidx.compose.material3.OutlinedButton(
        onClick = onClick,
        enabled = !locating,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(IlMioTrenoThemeTokens.CardCornerDp.dp),
    ) {
        Icon(
            Icons.Default.Place,
            contentDescription = null,
            modifier = Modifier.padding(end = 8.dp),
        )
        Text(if (locating) "Cerco stazione…" else "Stazione più vicina (GPS)")
    }
}
