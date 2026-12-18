package it.ilmiotreno.app.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import it.ilmiotreno.app.domain.model.BinarioStato
import it.ilmiotreno.app.domain.model.TipoBinario
import it.ilmiotreno.app.ui.theme.BinarioHeroTextStyle
import it.ilmiotreno.app.ui.theme.LocalSemanticColors

@Immutable
data class BinarioHeroParams(
    val binario: BinarioStato?,
)

@Composable
fun BinarioHero(
    params: BinarioHeroParams,
    modifier: Modifier = Modifier,
) {
    val semantic = LocalSemanticColors.current
    val binario = params.binario
    val numero = binario?.numero ?: "–"
    val caption = when (binario?.tipo) {
        TipoBinario.Effettivo -> "Binario effettivo"
        TipoBinario.Programmato -> "Binario programmato · da confermare"
        TipoBinario.Assente, null -> "Binario non disponibile"
    }
    val color = when (binario?.tipo) {
        TipoBinario.Effettivo -> MaterialTheme.colorScheme.onBackground
        TipoBinario.Programmato -> semantic.warn
        TipoBinario.Assente, null -> semantic.muted
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = "BINARIO",
            style = MaterialTheme.typography.labelMedium,
            color = semantic.muted,
        )
        Text(
            text = numero,
            style = BinarioHeroTextStyle,
            color = color,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
        Text(
            text = caption,
            style = MaterialTheme.typography.bodyMedium,
            color = semantic.muted,
            textAlign = TextAlign.Center,
        )
        val programmato = binario?.programmato
        if (binario?.tipo == TipoBinario.Effettivo &&
            !programmato.isNullOrBlank() &&
            programmato != binario.numero
        ) {
            Text(
                text = "Programmato: $programmato",
                style = MaterialTheme.typography.bodySmall,
                color = semantic.muted,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}
