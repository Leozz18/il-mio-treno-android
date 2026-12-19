package it.ilmiotreno.app.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import it.ilmiotreno.app.domain.model.BinarioStato
import it.ilmiotreno.app.domain.model.TipoBinario
import it.ilmiotreno.app.ui.theme.BinarioHeroTextStyle
import it.ilmiotreno.app.ui.theme.IlMioTrenoTheme
import it.ilmiotreno.app.ui.theme.LocalSemanticColors
import it.ilmiotreno.app.ui.util.motionSpec
import it.ilmiotreno.app.ui.util.rememberReduceMotion
import kotlinx.coroutines.delay

@Immutable
data class BinarioHeroParams(
    val binario: BinarioStato?,
    val trainId: String? = null,
)

@Composable
fun BinarioHero(
    params: BinarioHeroParams,
    modifier: Modifier = Modifier,
) {
    key(params.trainId) {
        BinarioHeroContent(params = params, modifier = modifier)
    }
}

@Composable
private fun BinarioHeroContent(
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
    val baseColor = when (binario?.tipo) {
        TipoBinario.Effettivo -> MaterialTheme.colorScheme.onBackground
        TipoBinario.Programmato -> semantic.warn
        TipoBinario.Assente, null -> semantic.muted
    }
    val reduceMotion = rememberReduceMotion()
    val haptic = LocalHapticFeedback.current
    var previousNumero by remember { mutableStateOf(numero) }
    var flashing by remember { mutableStateOf(false) }

    LaunchedEffect(numero) {
        val changed = previousNumero != numero &&
            previousNumero != "–" &&
            numero != "–"
        previousNumero = numero
        if (!changed) return@LaunchedEffect
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        flashing = true
        delay(if (reduceMotion) 0 else 700)
        flashing = false
    }

    val numberColor by animateColorAsState(
        targetValue = if (flashing) semantic.warn else baseColor,
        animationSpec = motionSpec(reduceMotion, 180),
        label = "binario-flash",
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
            .semantics { contentDescription = "Binario $numero. $caption" },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = "BINARIO",
            style = MaterialTheme.typography.labelMedium,
            color = semantic.muted,
        )
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = semantic.card,
            modifier = Modifier
                .padding(top = 6.dp)
                .border(
                    width = 1.5.dp,
                    color = if (flashing) semantic.warn else semantic.line,
                    shape = RoundedCornerShape(16.dp),
                ),
        ) {
            AnimatedContent(
                targetState = numero,
                transitionSpec = {
                    fadeIn(motionSpec(reduceMotion, 180)) togetherWith
                        fadeOut(motionSpec(reduceMotion, 140))
                },
                label = "binario-numero",
            ) { value ->
                Text(
                    text = value,
                    style = BinarioHeroTextStyle,
                    color = numberColor,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 28.dp, vertical = 4.dp),
                )
            }
        }
        Text(
            text = caption,
            style = MaterialTheme.typography.bodyMedium,
            color = semantic.muted,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 8.dp),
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

@Preview(name = "Binario light 1.3", fontScale = 1.3f, showBackground = true)
@Composable
private fun BinarioPreviewLight() {
    IlMioTrenoTheme(darkTheme = false) {
        BinarioHero(
            params = BinarioHeroParams(
                BinarioStato(numero = "3", tipo = TipoBinario.Effettivo, programmato = "2"),
            ),
        )
    }
}

@Preview(
    name = "Binario dark 1.3",
    fontScale = 1.3f,
    uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES,
)
@Composable
private fun BinarioPreviewDark() {
    IlMioTrenoTheme(darkTheme = true) {
        BinarioHero(
            params = BinarioHeroParams(
                BinarioStato(numero = "12", tipo = TipoBinario.Programmato),
            ),
        )
    }
}
