package com.openfactcheck.app

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class FactCheckUiState(
    val claim: String = "",
    val isLoading: Boolean = false,
    val result: FactCheckResult? = null,
    val error: FactCheckUiError? = null,
    val shareMessage: String? = null,
)

enum class FactCheckUiError {
    EMPTY_CLAIM,
    PARSE,
    QUOTA,
    INVALID_API_KEY,
    NO_NETWORK,
    API,
}

class FactCheckViewModel(
    private val repository: FactCheckRepository = GeminiRepository(),
) : ViewModel() {
    private val mutableUiState = MutableStateFlow(FactCheckUiState())
    val uiState = mutableUiState.asStateFlow()

    private var initialized = false

    fun initialize(claim: String?, shareMessage: String?) {
        if (initialized) return
        initialized = true
        mutableUiState.update {
            it.copy(claim = claim.orEmpty(), shareMessage = shareMessage)
        }
    }

    fun updateClaim(claim: String) {
        mutableUiState.update { it.copy(claim = claim, error = null) }
    }

    fun checkClaim() {
        val claim = mutableUiState.value.claim.trim()
        if (claim.isEmpty()) {
            mutableUiState.update { it.copy(error = FactCheckUiError.EMPTY_CLAIM) }
            return
        }

        viewModelScope.launch {
            mutableUiState.update {
                it.copy(isLoading = true, result = null, error = null, shareMessage = null)
            }

            try {
                val result = withContext(Dispatchers.IO) {
                    repository.checkClaim(claim)
                }
                mutableUiState.update {
                    it.copy(isLoading = false, result = result, error = null)
                }
            } catch (_: FactCheckParseException) {
                finishWithError(FactCheckUiError.PARSE)
            } catch (_: QuotaExceededException) {
                finishWithError(FactCheckUiError.QUOTA)
            } catch (_: InvalidApiKeyException) {
                finishWithError(FactCheckUiError.INVALID_API_KEY)
            } catch (_: GeminiNetworkException) {
                finishWithError(FactCheckUiError.NO_NETWORK)
            } catch (_: GeminiApiException) {
                finishWithError(FactCheckUiError.API)
            }
        }
    }

    private fun finishWithError(error: FactCheckUiError) {
        mutableUiState.update {
            it.copy(isLoading = false, result = null, error = error)
        }
    }
}
