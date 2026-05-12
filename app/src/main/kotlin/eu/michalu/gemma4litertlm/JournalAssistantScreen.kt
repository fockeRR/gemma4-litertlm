package eu.michalu.gemma4litertlm

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import eu.michalu.gemma4litertlm.JournalAssistantViewModel.UiState

@Composable
fun JournalAssistantScreen(
    entries: List<String>,
    viewModel: JournalAssistantViewModel,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val scrollState = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .verticalScroll(scrollState),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = "Journal Assistant",
            style = MaterialTheme.typography.headlineMedium,
        )

        if (BuildConfig.USE_MOCK_INFERENCE) {
            Text(
                text = "Mock mode — no real model loaded",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary,
            )
        }

        Text(
            text = "Today's entries (${entries.size}):",
            style = MaterialTheme.typography.titleSmall,
        )
        entries.forEachIndexed { i, entry ->
            Text(
                text = "${i + 1}. $entry",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Spacer(modifier = Modifier.height(4.dp))

        val isIdle = uiState is UiState.Idle || uiState is UiState.Done || uiState is UiState.Error
        Button(
            onClick = { viewModel.summarize(entries) },
            enabled = isIdle,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Summarise with Gemma 4")
        }

        when (val state = uiState) {
            is UiState.Idle -> Unit

            is UiState.CheckingModel,
            is UiState.InitializingEngine -> {
                val label = if (state is UiState.InitializingEngine) "Loading model…" else "Checking…"
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(label)
                }
            }

            is UiState.DownloadingModel -> {
                Text("Downloading Gemma 4 E2B model for the first time (2.6 GB)…")
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            is UiState.DownloadProgress -> {
                Text("Downloading model: ${(state.fraction * 100).toInt()}%")
                LinearProgressIndicator(
                    progress = { state.fraction },
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            is UiState.Thinking -> {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Thinking…")
                }
            }

            is UiState.Streaming -> {
                AssistantResponseCard(text = state.text, isStreaming = true)
            }

            is UiState.Done -> {
                AssistantResponseCard(text = state.text, isStreaming = false)
            }

            is UiState.Error -> {
                Text(
                    text = "Error: ${state.message}",
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}

@Composable
private fun AssistantResponseCard(text: String, isStreaming: Boolean) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
        ),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            if (isStreaming) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Generating",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    CircularProgressIndicator(modifier = Modifier.size(12.dp), strokeWidth = 1.5.dp)
                }
                Spacer(modifier = Modifier.height(8.dp))
            }
            Text(text = text, style = MaterialTheme.typography.bodyMedium)
        }
    }
}
