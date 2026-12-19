package it.ilmiotreno.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import it.ilmiotreno.app.ui.theme.IlMioTrenoTheme
import it.ilmiotreno.app.ui.theme.IlMioTrenoThemeTokens
import it.ilmiotreno.app.ui.theme.LocalSemanticColors

@Composable
fun ThinLoadingBar(
    visible: Boolean,
    modifier: Modifier = Modifier,
) {
    if (!visible) return
    LinearProgressIndicator(
        modifier = modifier
            .fillMaxWidth()
            .semantics { contentDescription = "Caricamento in corso" },
        color = MaterialTheme.colorScheme.onBackground,
        trackColor = LocalSemanticColors.current.line,
    )
}

@Composable
fun ErrorRetryCard(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val semantic = LocalSemanticColors.current
    val radius = IlMioTrenoThemeTokens.CardCornerDp.dp
    Surface(
        shape = RoundedCornerShape(radius),
        color = semantic.bad.copy(alpha = 0.10f),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = message,
                color = semantic.bad,
                style = MaterialTheme.typography.bodyMedium,
            )
            OutlinedButton(
                onClick = onRetry,
                shape = RoundedCornerShape(12.dp),
            ) {
                Text("Riprova")
            }
        }
    }
}

@Preview(name = "Error light 1.3", fontScale = 1.3f, showBackground = true)
@Composable
private fun ErrorPreviewLight() {
    IlMioTrenoTheme(darkTheme = false) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ThinLoadingBar(visible = true)
            ErrorRetryCard(message = "Servizio orari non disponibile.", onRetry = {})
        }
    }
}

@Preview(
    name = "Error dark 1.3",
    fontScale = 1.3f,
    uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES,
)
@Composable
private fun ErrorPreviewDark() {
    IlMioTrenoTheme(darkTheme = true) {
        ErrorRetryCard(message = "Rete assente.", onRetry = {})
    }
}
