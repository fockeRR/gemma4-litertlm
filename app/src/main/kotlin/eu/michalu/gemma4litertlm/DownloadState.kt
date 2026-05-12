package eu.michalu.gemma4litertlm

import java.io.File

sealed interface DownloadState {
    data class InProgress(val fraction: Float) : DownloadState
    data class Completed(val file: File) : DownloadState
    data class Error(val cause: Exception) : DownloadState
}
