package com.openfactcheck.app.ui

import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.openfactcheck.app.Confidence
import com.openfactcheck.app.FactCheckResult
import com.openfactcheck.app.R
import com.openfactcheck.app.Verdict

@Composable
fun ResultCard(result: FactCheckResult, modifier: Modifier = Modifier) {
    val uriHandler = LocalUriHandler.current
    Card(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = verdictLabel(result.verdict),
                style = MaterialTheme.typography.headlineSmall,
            )
            Text(
                text = stringResource(R.string.confidence_label, confidenceLabel(result.confidence)),
                style = MaterialTheme.typography.labelLarge,
            )
            Text(result.summary, style = MaterialTheme.typography.bodyLarge)

            if (result.caveats.isNotBlank()) {
                Text(
                    text = stringResource(R.string.caveats_label, result.caveats),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }

            if (result.sources.isNotEmpty()) {
                Text(
                    text = stringResource(R.string.sources_title),
                    style = MaterialTheme.typography.titleMedium,
                )
                result.sources.forEach { source ->
                    val uri = Uri.parse(source.url)
                    val isWebLink = uri.host != null && uri.scheme in setOf("http", "https")
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = isWebLink) {
                                uriHandler.openUri(source.url)
                            }
                            .padding(vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = source.title,
                            color = if (isWebLink) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            textDecoration = if (isWebLink) TextDecoration.Underline else null,
                            style = MaterialTheme.typography.bodyLarge,
                        )
                        val details = listOf(source.publisher, source.date)
                            .filter(String::isNotBlank)
                            .joinToString(", ")
                        if (details.isNotEmpty()) {
                            Text(details, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun verdictLabel(verdict: Verdict): String = when (verdict) {
    Verdict.SUPPORTED -> stringResource(R.string.verdict_supported)
    Verdict.CONTRADICTED -> stringResource(R.string.verdict_contradicted)
    Verdict.PARTIALLY_TRUE -> stringResource(R.string.verdict_partially_true)
    Verdict.UNVERIFIABLE -> stringResource(R.string.verdict_unverifiable)
    Verdict.MISLEADING -> stringResource(R.string.verdict_misleading)
}

@Composable
private fun confidenceLabel(confidence: Confidence): String = when (confidence) {
    Confidence.HIGH -> stringResource(R.string.confidence_high)
    Confidence.MEDIUM -> stringResource(R.string.confidence_medium)
    Confidence.LOW -> stringResource(R.string.confidence_low)
}
