package it.ilmiotreno.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import it.ilmiotreno.app.ui.theme.IlMioTrenoTheme
import it.ilmiotreno.app.ui.theme.IlMioTrenoThemeTokens
import it.ilmiotreno.app.ui.theme.LocalSemanticColors
import it.ilmiotreno.app.ui.theme.TabularTimeStyle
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
            .padding(vertical = 6.dp),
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
                trainMarkerFraction = trainMarkerFraction(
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

/** Frazione 0..1 del marcatore sul segmento uscente, oppure null se il treno non è su questa riga. */
fun trainMarkerFraction(index: Int, position: Double, count: Int): Float? {
    if (count <= 0) return null
    val p = position.coerceIn(0.0, (count - 1).toDouble())
    val onStop = kotlin.math.abs(p - index) < 0.02
    if (onStop) return 0f
    if (index >= count - 1) return null
    return if (p > index && p < index + 1) (p - index).toFloat() else null
}

@Composable
fun PastStopsToggle(
    count: Int,
    expanded: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val semantic = LocalSemanticColors.current
    val label = if (count == 1) "1 fermata passata" else "$count fermate passate"
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(onClick = onToggle)
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .semantics {
                contentDescription = if (expanded) {
                    "$label, tocca per nascondere"
                } else {
                    "$label, tocca per mostrare"
                }
            },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = semantic.muted,
        )
        Text(
            text = if (expanded) "Nascondi" else "Mostra",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onBackground,
        )
    }
}

@Composable
fun TimelineStopRow(
    stop: TimelineStopUi,
    isFirst: Boolean,
    isLast: Boolean,
    lineProgress: Float,
    modifier: Modifier = Modifier,
    dimmed: Boolean = false,
    trainMarkerFraction: Float? = null,
) {
    val semantic = LocalSemanticColors.current
    val onBg = MaterialTheme.colorScheme.onBackground
    val nameColor = when {
        stop.isSuppressed -> semantic.muted.copy(alpha = 0.7f)
        stop.isPassed -> semantic.muted
        else -> onBg
    }
    val nameWeight = when {
        stop.isSalita || stop.isDiscesa || stop.isCurrent -> FontWeight.Bold
        else -> FontWeight.Normal
    }
    val talkback = buildString {
        append(stop.name)
        if (stop.isSalita) append(", salita")
        if (stop.isDiscesa) append(", discesa")
        if (stop.isCurrent) append(", fermata corrente")
        if (stop.isPassed) append(", già passata")
        if (stop.isSuppressed) append(", soppressa")
        if (dimmed) append(", fuori dal tratto di viaggio")
        stop.timeActual?.let { append(", effettivo $it") }
            ?: stop.timeExpected?.let { append(", previsto $it") }
            ?: stop.timeProgrammed?.let { append(", programmato $it") }
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .height(IntrinsicSize.Min)
            .alpha(if (dimmed) 0.45f else 1f)
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .clearAndSetSemantics { contentDescription = talkback },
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
                val midY = 12.dp.toPx()
                if (!isFirst) {
                    drawLine(
                        color = if (stop.isPassed || stop.isCurrent) semantic.ok else semantic.muted,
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
                            color = semantic.muted.copy(alpha = 0.45f),
                            start = Offset(x, filled),
                            end = Offset(x, bottom),
                            strokeWidth = size.width,
                            cap = StrokeCap.Round,
                        )
                    }
                }
                trainMarkerFraction?.let { fraction ->
                    val bottom = size.height
                    val y = if (isLast || fraction <= 0f) {
                        midY
                    } else {
                        midY + (bottom - midY) * fraction.coerceIn(0f, 1f)
                    }
                    drawCircle(
                        color = onBg,
                        radius = 5.dp.toPx(),
                        center = Offset(x, y),
                    )
                    drawCircle(
                        color = semantic.card,
                        radius = 2.4.dp.toPx(),
                        center = Offset(x, y),
                    )
                }
            }
            StopDot(stop = stop)
        }

        Spacer(Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f).padding(top = 1.dp, bottom = 2.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = stop.name,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = nameWeight,
                    color = nameColor,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (stop.isSalita) TagChip("Salita")
                if (stop.isDiscesa) TagChip("Discesa")
                if (stop.isSuppressed) TagChip("Soppressa")
            }
            Spacer(Modifier.height(2.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                stop.timeProgrammed?.let { TimeLabel("Prog.", it, semantic.muted) }
                stop.timeExpected?.let { TimeLabel("Prev.", it, semantic.warn) }
                stop.timeActual?.let { TimeLabel("Eff.", it, semantic.ok) }
            }
        }
    }
}

@Composable
private fun StopDot(stop: TimelineStopUi) {
    val semantic = LocalSemanticColors.current
    val onBg = MaterialTheme.colorScheme.onBackground
    val future = !stop.isPassed && !stop.isCurrent && !stop.isSuppressed
    val fill = when {
        stop.isSuppressed -> Color.Transparent
        stop.isCurrent -> onBg
        stop.isPassed -> semantic.ok
        else -> Color.Transparent
    }
    val stroke = when {
        stop.isSuppressed -> semantic.muted.copy(alpha = 0.55f)
        future -> semantic.muted
        stop.isCurrent -> onBg
        else -> semantic.ok
    }
    Box(
        modifier = Modifier
            .padding(top = 4.dp)
            .size(12.dp)
            .background(fill, CircleShape)
            .border(width = if (future || stop.isSuppressed) 1.5.dp else 0.dp, color = stroke, shape = CircleShape),
    )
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
        style = MaterialTheme.typography.bodySmall.merge(TabularTimeStyle),
        color = color,
    )
}

@Preview(name = "Timeline light 1.3", fontScale = 1.3f, showBackground = true)
@Composable
private fun TimelinePreviewLight() {
    IlMioTrenoTheme(darkTheme = false) {
        Column {
            PastStopsToggle(count = 5, expanded = false, onToggle = {})
            TimelineStopRow(
                stop = previewStop(passed = false, current = true),
                isFirst = false,
                isLast = false,
                lineProgress = 0.4f,
                trainMarkerFraction = 0.4f,
            )
        }
    }
}

@Preview(name = "Timeline dark 1.3", fontScale = 1.3f, uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun TimelinePreviewDark() {
    IlMioTrenoTheme(darkTheme = true) {
        TimelineStopRow(
            stop = previewStop(passed = false, current = false),
            isFirst = false,
            isLast = true,
            lineProgress = 0f,
            dimmed = true,
        )
    }
}

private fun previewStop(passed: Boolean, current: Boolean) = TimelineStopUi(
    key = "s1",
    name = "Treviso Centrale",
    timeProgrammed = "17:49",
    timeExpected = "17:54",
    timeActual = if (passed) "17:52" else null,
    isPassed = passed,
    isCurrent = current,
    isSalita = false,
    isDiscesa = true,
    isSuppressed = false,
)
