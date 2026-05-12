package eu.michalu.gemma4litertlm

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModelProvider

class MainActivity : ComponentActivity() {

    private val sampleEntries = listOf(
        "Spent the morning integrating the new LiteRT-LM API. " +
            "The Engine + Conversation pattern is much cleaner than MediaPipe's callback-based approach.",
        "Ran first inference on Pixel 9 Pro: ~50 tokens/s on GPU. " +
            "First token latency around 300ms — very snappy compared to the old 1B model.",
        "The 2.6 GB download took about 4 minutes on Wi-Fi. " +
            "Need to add a proper progress dialog so users aren't left staring at a blank screen.",
        "No more PromptBuilder — the system instruction goes into ConversationConfig. " +
            "Deleted 60 lines of chat-template boilerplate.",
        "Planning to test speculative decoding (MTP flag) tomorrow. " +
            "Benchmarks claim ~2x throughput on GPU — would push us to ~100 tokens/s.",
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val modelRepository = ModelRepository(applicationContext)
        val gemmaEngine = GemmaEngine(applicationContext)
        val vmFactory = JournalAssistantViewModel.Factory(modelRepository, gemmaEngine)
        val viewModel = ViewModelProvider(this, vmFactory)[JournalAssistantViewModel::class.java]

        setContent {
            MaterialTheme {
                Surface(
                    modifier = Modifier
                        .fillMaxSize()
                        .systemBarsPadding(),
                ) {
                    JournalAssistantScreen(
                        entries = sampleEntries,
                        viewModel = viewModel,
                    )
                }
            }
        }
    }
}
