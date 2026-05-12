package eu.michalu.gemma4litertlm

import android.content.Context
import android.util.Log
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Content
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.SamplerConfig
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import java.io.Closeable
import java.io.File

/**
 * Wraps the LiteRT-LM [Engine] with a coroutine-friendly streaming API.
 *
 * Key differences from the MediaPipe (Gemma 3) version:
 * - No manual chat template — system instruction goes into [ConversationConfig].
 * - Streaming via [Flow]<[String]> backed by [Engine.createConversation].
 * - [Engine] replaces [LlmInference]; [Conversation] is created per request.
 */
class GemmaEngine(private val context: Context) : Closeable {

    private var engine: Engine? = null

    /**
     * Loads the model into memory. MUST be called from a background thread.
     * Loading a 2.59 GB model typically takes 3–8 seconds on flagship hardware.
     */
    fun initialize(modelFile: File) {
        if (BuildConfig.USE_MOCK_INFERENCE) return

        Log.d("GemmaEngine", "Initializing LiteRT-LM Engine from ${modelFile.absolutePath}")
        val config = EngineConfig(
            modelPath = modelFile.absolutePath,
            backend = Backend.GPU(),
            cacheDir = context.cacheDir.path,
        )
        engine = Engine(config).also { it.initialize() }
        Log.d("GemmaEngine", "Engine ready")
    }

    val isInitialized: Boolean
        get() = BuildConfig.USE_MOCK_INFERENCE || engine != null

    /**
     * Streams generated tokens as a [Flow]<[String]>.
     *
     * The system instruction is passed via [ConversationConfig] — no manual
     * prompt template required. Each emission is a partial token string; collect
     * and append to build the full response.
     */
    fun generateStream(userMessage: String): Flow<String> {
        if (BuildConfig.USE_MOCK_INFERENCE) return mockStream(userMessage)

        val eng = checkNotNull(engine) { "Engine not initialized. Call initialize() first." }
        return flow {
            val conversationConfig = ConversationConfig(
                systemInstruction = Contents.of(
                    "You are a personal assistant helping the user review their journal entries. " +
                    "Provide a concise summary (3–5 sentences) of the key themes, " +
                    "then list up to 5 concrete action items. Be direct and practical."
                ),
                samplerConfig = SamplerConfig(topK = 40, topP = 0.95, temperature = 0.8),
            )
            eng.createConversation(conversationConfig).use { conversation ->
                conversation.sendMessageAsync(userMessage)
                    .collect { message ->
                        val text = message.contents.contents
                            .filterIsInstance<Content.Text>()
                            .joinToString("") { it.text }
                        emit(text)
                    }
            }
        }
    }

    override fun close() {
        engine?.close()
        engine = null
        Log.d("GemmaEngine", "Engine closed")
    }

    // -----------------------------------------------------------------------
    // Mock inference — emulator / UI development only
    // -----------------------------------------------------------------------

    private fun mockStream(@Suppress("UNUSED_PARAMETER") prompt: String): Flow<String> = flow {
        val response = """
            **Summary:** The journal entries reflect a productive week focused on the Gemma 4 on-device AI project.
            Key themes include LiteRT-LM API integration, performance testing on flagship hardware, and excitement
            about shipping a privacy-first feature without any cloud dependency. There is also a recurring note
            about improving documentation before the public release.

            **Action items:**
            1. Fix the 401 auth error in the WordPress publish script.
            2. Run benchmarks on Pixel 9 Pro and document GPU vs CPU token/s numbers.
            3. Test speculative decoding (MTP) flag and measure throughput delta.
            4. Add a progress dialog for the 2.6 GB model download flow.
            5. Update README with emulator setup instructions and mock mode explanation.
        """.trimIndent()

        response.split(" ").forEach { word ->
            emit("$word ")
            delay(30)
        }
    }
}
