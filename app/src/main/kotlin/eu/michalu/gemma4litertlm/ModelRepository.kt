package eu.michalu.gemma4litertlm

import android.content.Context
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

/**
 * Manages downloading and caching the Gemma 4 E2B model on disk.
 *
 * Model: litert-community/gemma-4-E2B-it-litert-lm
 * Licence: Apache 2.0 — no HuggingFace gate, no token required.
 * Size: ~2.59 GB, format: .litertlm
 */
class ModelRepository(private val context: Context) {

    companion object {
        private const val MODEL_URL =
            "https://huggingface.co/litert-community/gemma-4-E2B-it-litert-lm/resolve/main/gemma-4-E2B-it.litertlm"
        const val MODEL_FILE_NAME = "gemma4_e2b.litertlm"
    }

    val modelFile: File
        get() = File(context.filesDir, MODEL_FILE_NAME)

    val isModelDownloaded: Boolean
        get() = modelFile.exists() && modelFile.length() > 512 * 1024

    /**
     * Downloads the model with progress reporting.
     *
     * HuggingFace redirects to CDN. HttpURLConnection drops the Authorization header
     * on 3xx responses, so we handle redirects manually to preserve the Bearer token.
     * (Token is optional here since the model is public, but kept for consistency.)
     */
    fun downloadModel(): Flow<DownloadState> = flow {
        emit(DownloadState.InProgress(0f))
        try {
            val hfToken = BuildConfig.HF_TOKEN
            var currentUrl = MODEL_URL
            var connection: HttpURLConnection
            var redirectCount = 0

            while (true) {
                connection = URL(currentUrl).openConnection() as HttpURLConnection
                connection.instanceFollowRedirects = false
                connection.connectTimeout = 30_000
                connection.readTimeout = 30_000
                if (hfToken.isNotBlank()) {
                    connection.setRequestProperty("Authorization", "Bearer $hfToken")
                }
                connection.connect()

                val code = connection.responseCode
                Log.d("ModelRepository", "HTTP $code for $currentUrl")

                if (code in 300..399) {
                    val location = connection.getHeaderField("Location")
                        ?: error("Redirect with no Location header")
                    connection.disconnect()
                    currentUrl = location
                    if (++redirectCount > 10) error("Too many redirects")
                    continue
                }

                if (code != 200) {
                    val body = connection.errorStream?.bufferedReader()?.readText() ?: ""
                    error("HTTP $code — $body")
                }
                break
            }

            val totalBytes = connection.contentLengthLong.takeIf { it > 0 } ?: -1L
            Log.d("ModelRepository", "Downloading ${totalBytes / 1024 / 1024} MB")
            val tempFile = File(context.filesDir, "${MODEL_FILE_NAME}.tmp")

            connection.inputStream.use { input ->
                FileOutputStream(tempFile).use { output ->
                    val buffer = ByteArray(128 * 1024)
                    var downloaded = 0L
                    var bytes: Int
                    while (input.read(buffer).also { bytes = it } != -1) {
                        output.write(buffer, 0, bytes)
                        downloaded += bytes
                        if (totalBytes > 0) {
                            emit(DownloadState.InProgress(downloaded.toFloat() / totalBytes))
                        }
                    }
                }
            }

            tempFile.renameTo(modelFile)
            Log.d("ModelRepository", "Model saved to ${modelFile.absolutePath}")
            emit(DownloadState.Completed(modelFile))
        } catch (e: Exception) {
            Log.e("ModelRepository", "Download failed", e)
            emit(DownloadState.Error(e))
        }
    }.flowOn(Dispatchers.IO)
}
