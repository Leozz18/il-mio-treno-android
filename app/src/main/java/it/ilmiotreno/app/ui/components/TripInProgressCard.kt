package it.ilmiotreno.app.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import it.ilmiotreno.app.ui.theme.IlMioTrenoTheme
import it.ilmiotreno.app.ui.theme.IlMioTrenoThemeTokens
import it.ilmiotreno.app.ui.theme.LocalSemanticColors
import it.ilmiotreno.app.ui.theme.TabularTimeStyle
import it.ilmiotreno.app.ui.util.motionSpec
import it.ilmiotreno.app.ui.util.rememberReduceMotion

@Immutable
data class TripInProgressParams(
    val progress: Float,
    val nextStop: String?,
    val delayMinutes: Int,
    val expectedArrival: String?,
    val nonPartito: Boolean = false,
    val arrivato: Boolean = false,
)

@Composable
fun TripInProgressCard(
    params: TripInProgressParams,
    modifier: Modifier = Modifier,
) {
    val semantic = LocalSemanticColors.current
    val radius = IlMioTrenoThemeTokens.CardCornerDp.dp
    val reduceMotion = rememberReduceMotion()
    val animatedProgress by animateFloatAsState(
        targetValue = params.progress.coerceIn(0f, 1f),
        animationSpec = motionSpec(reduceMotion, 400),
        label = "trip-progress",
    )
    val percent = (animatedProgress * 100).toInt()

    Surface(
        shape = RoundedCornerShape(radius),
        color = semantic.card,
        modifier = modifier
            .fillMaxWidth()
            .semantics {
                contentDescription = buildString {
                    append("Viaggio in corso, $percent percento")
                    params.nextStop?.let { append(", prossima fermata $it") }
                    params.expectedArrival?.let { append(", arrivo previsto $it") }
                }
            },
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = "Viaggio in corso",
                style = MaterialTheme.typography.titleMedium,
            )
            LinearProgressIndicator(
                progress = { animatedProgress },
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.onBackground,
                trackColor = semantic.line,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Prossima fermata",
                        style = MaterialTheme.typography.labelMedium,
                        color = semantic.muted,
                    )
                    Text(
                        text = params.nextStop ?: "—",
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
                DelayBadge(
                    params = DelayBadgeParams(
                        ritardoMinuti = params.delayMinutes,
                        nonPartito = params.nonPartito,
                        arrivato = params.arrivato,
                    ),
                )
            }
            Text(
                text = "Arrivo previsto ${params.expectedArrival ?: "—"}",
                style = MaterialTheme.typography.bodyMedium.merge(TabularTimeStyle),
                color = semantic.muted,
            )
        }
    }
}

@Preview(name = "Trip light 1.3", fontScale = 1.3f, showBackground = true)
@Composable
private fun TripPreviewLight() {
    IlMioTrenoTheme(darkTheme = false) {
        TripInProgressCard(
            params = TripInProgressParams(
                progress = 0.42f,
                nextStop = "Treviso Centrale",
                delayMinutes = 4,
                expectedArrival = "18:46",
            ),
        )
    }
}

@Preview(
    name = "Trip dark 1.3",
    fontScale = 1.3f,
    uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES,
)
@Composable
private fun TripPreviewDark() {
    IlMioTrenoTheme(darkTheme = true) {
        TripInProgressCard(
            params = TripInProgressParams(
                progress = 0.8f,
                nextStop = "Udine",
                delayMinutes = 0,
                expectedArrival = "18:41",
            ),
        )
    }
}
