package eu.michalu.gemma4litertlm

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

class JournalAssistantViewModel(
    private val modelRepository: ModelRepository,
    private val gemmaEngine: GemmaEngine,
) : ViewModel() {

    sealed interface UiState {
        data object Idle : UiState
        data object CheckingModel : UiState
        data object DownloadingModel : UiState
        data class DownloadProgress(val fraction: Float) : UiState
        data object InitializingEngine : UiState
        data object Thinking : UiState
        data class Streaming(val text: String) : UiState
        data class Done(val text: String) : UiState
        data class Error(val message: String) : UiState
    }

    private val _uiState = MutableStateFlow<UiState>(UiState.Idle)
    val uiState: StateFlow<UiState> = _uiState.asStateFlow()

    fun summarize(entries: List<String>) {
        viewModelScope.launch(Dispatchers.IO) {
            // Step 1: download model if needed
            if (!BuildConfig.USE_MOCK_INFERENCE && !modelRepository.isModelDownloaded) {
                _uiState.value = UiState.DownloadingModel
                var downloadFailed = false

                modelRepository.downloadModel().collect { state ->
                    when (state) {
                        is DownloadState.InProgress ->
                            _uiState.value = UiState.DownloadProgress(state.fraction)
                        is DownloadState.Completed -> Unit
                        is DownloadState.Error -> {
                            _uiState.value = UiState.Error("Download failed: ${state.cause.message}")
                            downloadFailed = true
                        }
                    }
                }

                if (downloadFailed) return@launch
            }

            // Step 2: initialize engine
            if (!gemmaEngine.isInitialized) {
                _uiState.value = UiState.InitializingEngine
                runCatching {
                    gemmaEngine.initialize(modelRepository.modelFile)
                }.onFailure {
                    _uiState.value = UiState.Error("Failed to load model: ${it.message}")
                    return@launch
                }
            }

            // Step 3: stream inference
            // No PromptBuilder needed — system instruction is in ConversationConfig inside GemmaEngine
            _uiState.value = UiState.Thinking
            val message = entries
                .mapIndexed { i, entry -> "Entry ${i + 1}: $entry" }
                .joinToString("\n\n")
            val buffer = StringBuilder()

            gemmaEngine.generateStream(message)
                .catch { e -> _uiState.value = UiState.Error(e.message ?: "Unknown inference error") }
                .collect { token ->
                    buffer.append(token)
                    _uiState.value = UiState.Streaming(buffer.toString())
                }

            if (_uiState.value is UiState.Streaming) {
                _uiState.value = UiState.Done(buffer.toString())
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        gemmaEngine.close()
    }

    class Factory(
        private val modelRepository: ModelRepository,
        private val gemmaEngine: GemmaEngine,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            JournalAssistantViewModel(modelRepository, gemmaEngine) as T
    }
}
