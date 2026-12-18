package it.ilmiotreno.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import it.ilmiotreno.app.ui.theme.IlMioTrenoThemeTokens
import it.ilmiotreno.app.ui.theme.LocalSemanticColors
import it.ilmiotreno.app.ui.viewmodel.TimelineStopUi

@Immutable
data class FermateTimelineParams(
    val stops: List<TimelineStopUi>,
    /** Posizione continua 0..n-1 da [it.ilmiotreno.app.domain.model.Avanzamento.posizione]. */
    val continuousPosition: Double = 0.0,
)

/**
 * Timeline fermate standalone (LazyColumn + keys).
 * Nella schermata Treno le righe sono inline nel LazyColumn padre via [TimelineStopRow].
 */
@Composable
fun FermateTimeline(
    params: FermateTimelineParams,
    modifier: Modifier = Modifier,
) {
    val semantic = LocalSemanticColors.current
    val radius = IlMioTrenoThemeTokens.CardCornerDp.dp
    val stops = params.stops
    if (stops.isEmpty()) {
        Text(
            text = "Nessuna fermata",
            style = MaterialTheme.typography.bodyMedium,
            color = semantic.muted,
            modifier = modifier.padding(16.dp),
        )
        return
    }

    LazyColumn(
        modifier = modifier
            .fillMaxWidth()
            .background(semantic.card, RoundedCornerShape(radius))
            .padding(vertical = 8.dp),
    ) {
        itemsIndexed(
            items = stops,
            key = { _, stop -> stop.key },
        ) { index, stop ->
            TimelineStopRow(
                stop = stop,
                isFirst = index == 0,
                isLast = index == stops.lastIndex,
                lineProgress = timelineSegmentProgress(
                    index = index,
                    position = params.continuousPosition,
                    count = stops.size,
                ),
            )
        }
    }
}

fun timelineSegmentProgress(index: Int, position: Double, count: Int): Float {
    if (count <= 1) return 1f
    val p = position.coerceIn(0.0, (count - 1).toDouble())
    return when {
        p >= index + 1 -> 1f
        p <= index -> 0f
        else -> (p - index).toFloat()
    }
}

@Composable
fun TimelineStopRow(
    stop: TimelineStopUi,
    isFirst: Boolean,
    isLast: Boolean,
    lineProgress: Float,
    modifier: Modifier = Modifier,
) {
    val semantic = LocalSemanticColors.current
    val onBg = MaterialTheme.colorScheme.onBackground
    val dotColor = when {
        stop.isSuppressed -> semantic.muted.copy(alpha = 0.4f)
        stop.isCurrent -> onBg
        stop.isPassed -> semantic.ok
        else -> semantic.line
    }
    val nameWeight = when {
        stop.isSalita || stop.isDiscesa || stop.isCurrent -> FontWeight.Bold
        else -> FontWeight.Normal
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(72.dp)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier
                .width(24.dp)
                .fillMaxHeight(),
            contentAlignment = Alignment.TopCenter,
        ) {
            Canvas(modifier = Modifier.fillMaxHeight().width(3.dp)) {
                val x = size.width / 2f
                val midY = 14.dp.toPx()
                if (!isFirst) {
                    drawLine(
                        color = semantic.ok,
                        start = Offset(x, 0f),
                        end = Offset(x, midY),
                        strokeWidth = size.width,
                        cap = StrokeCap.Round,
                    )
                }
                if (!isLast) {
                    val bottom = size.height
                    val filled = midY + (bottom - midY) * lineProgress.coerceIn(0f, 1f)
                    if (lineProgress > 0f) {
                        drawLine(
                            color = semantic.ok,
                            start = Offset(x, midY),
                            end = Offset(x, filled),
                            strokeWidth = size.width,
                            cap = StrokeCap.Round,
                        )
                    }
                    if (lineProgress < 1f) {
                        drawLine(
                            color = semantic.line,
                            start = Offset(x, filled),
                            end = Offset(x, bottom),
                            strokeWidth = size.width,
                            cap = StrokeCap.Round,
                        )
                    }
                }
            }
            Box(
                modifier = Modifier
                    .padding(top = 6.dp)
                    .size(12.dp)
                    .background(dotColor, CircleShape),
            )
        }

        Spacer(Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f).padding(top = 2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stop.name,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = nameWeight,
                    color = if (stop.isSuppressed) {
                        semantic.muted.copy(alpha = 0.5f)
                    } else {
                        onBg
                    },
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (stop.isSalita) TagChip("Salita")
                if (stop.isDiscesa) TagChip("Discesa")
                if (stop.isSuppressed) TagChip("Soppressa")
            }
            Spacer(Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                stop.timeProgrammed?.let { TimeLabel("Prog.", it, semantic.muted) }
                stop.timeExpected?.let { TimeLabel("Prev.", it, semantic.warn) }
                stop.timeActual?.let { TimeLabel("Eff.", it, semantic.ok) }
            }
        }
    }
}

@Composable
private fun TagChip(text: String) {
    val semantic = LocalSemanticColors.current
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = semantic.muted,
        modifier = Modifier
            .padding(start = 6.dp)
            .background(semantic.line.copy(alpha = 0.6f), RoundedCornerShape(6.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp),
    )
}

@Composable
private fun TimeLabel(prefix: String, value: String, color: Color) {
    Text(
        text = "$prefix $value",
        style = MaterialTheme.typography.bodySmall,
        color = color,
    )
}
