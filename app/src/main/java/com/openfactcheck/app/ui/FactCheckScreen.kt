package com.openfactcheck.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.openfactcheck.app.FactCheckMethodology
import com.openfactcheck.app.FactCheckUiError
import com.openfactcheck.app.FactCheckViewModel
import com.openfactcheck.app.R

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FactCheckScreen(viewModel: FactCheckViewModel) {
    val state by viewModel.uiState.collectAsState()
    var showMethodology by remember { mutableStateOf(false) }

    Scaffold { contentPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(contentPadding)
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.headlineMedium,
            )

            state.shareMessage?.let {
                Text(it, color = MaterialTheme.colorScheme.secondary)
            }

            OutlinedTextField(
                value = state.claim,
                onValueChange = viewModel::updateClaim,
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.claim_input_label)) },
                placeholder = { Text(stringResource(R.string.claim_input_hint)) },
                minLines = 4,
                maxLines = 8,
                enabled = !state.isLoading,
            )

            Button(
                onClick = viewModel::checkClaim,
                enabled = !state.isLoading && state.claim.isNotBlank(),
                modifier = Modifier.fillMaxWidth(),
            ) {
                if (state.isLoading) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                        )
                        Text(stringResource(R.string.checking_claim))
                    }
                } else {
                    Text(stringResource(R.string.check_this))
                }
            }

            state.error?.let { error ->
                Text(
                    text = errorMessage(error),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }

            state.result?.let { ResultCard(result = it) }

            TextButton(
                onClick = { showMethodology = true },
                modifier = Modifier.align(Alignment.CenterHorizontally),
            ) {
                Text(stringResource(R.string.about_methodology))
            }
        }
    }

    if (showMethodology) {
        ModalBottomSheet(
            onDismissRequest = { showMethodology = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = stringResource(R.string.methodology_title),
                    style = MaterialTheme.typography.titleLarge,
                )
                Text(
                    text = FactCheckMethodology.SYSTEM_PROMPT.trimIndent().trim(),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}

@Composable
private fun errorMessage(error: FactCheckUiError): String = when (error) {
    FactCheckUiError.EMPTY_CLAIM -> stringResource(R.string.error_empty_claim)
    FactCheckUiError.PARSE -> stringResource(R.string.error_parse)
    FactCheckUiError.QUOTA -> stringResource(R.string.error_quota)
    FactCheckUiError.INVALID_API_KEY -> stringResource(R.string.error_invalid_key)
    FactCheckUiError.NO_NETWORK -> stringResource(R.string.error_no_network)
    FactCheckUiError.API -> stringResource(R.string.error_api)
}
