package it.ilmiotreno.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import it.ilmiotreno.app.ui.theme.LocalSemanticColors
import it.ilmiotreno.app.ui.theme.TabularTimeStyle

@Immutable
data class DelayBadgeParams(
    val ritardoMinuti: Int,
    val nonPartito: Boolean = false,
    val arrivato: Boolean = false,
)

@Composable
fun DelayBadge(
    params: DelayBadgeParams,
    modifier: Modifier = Modifier,
) {
    val semantic = LocalSemanticColors.current
    val (label, fg, bg) = when {
        params.arrivato -> Triple("Arrivato", semantic.ok, semantic.ok.copy(alpha = 0.12f))
        params.nonPartito -> Triple("Non partito", semantic.muted, semantic.line.copy(alpha = 0.5f))
        params.ritardoMinuti <= 0 -> Triple("In orario", semantic.ok, semantic.ok.copy(alpha = 0.12f))
        params.ritardoMinuti in 1..5 ->
            Triple("+${params.ritardoMinuti} min", semantic.warn, semantic.warn.copy(alpha = 0.14f))
        else ->
            Triple("+${params.ritardoMinuti} min", semantic.bad, semantic.bad.copy(alpha = 0.14f))
    }

    Text(
        text = label,
        style = MaterialTheme.typography.labelLarge.merge(TabularTimeStyle),
        fontWeight = FontWeight.SemiBold,
        color = fg,
        modifier = modifier
            .background(bg, RoundedCornerShape(8.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp),
    )
}

@Composable
fun delayColor(ritardoMinuti: Int): Color {
    val semantic = LocalSemanticColors.current
    return when {
        ritardoMinuti <= 0 -> semantic.ok
        ritardoMinuti <= 5 -> semantic.warn
        else -> semantic.bad
    }
}
