package com.example.viewmodel

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.model.AiChatMessage
import com.example.model.AiEngineMode
import com.example.model.OnDeviceAiStatus
import com.example.util.loadScaledBitmapFromUri
import com.google.mlkit.genai.common.DownloadStatus
import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.prompt.Generation
import com.google.mlkit.genai.prompt.ImagePart
import com.google.mlkit.genai.prompt.TextPart
import com.google.mlkit.genai.prompt.generateContentRequest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

private const val TAG = "AiChatViewModel"
const val MAX_CLOUD_TEST_PROMPTS = 5
private const val CLOUD_UNCONFIGURED_MESSAGE =
    "Optional Cloud Gemini is unavailable because Firebase is not configured for this app package. " +
        "Use on-device Gemini Nano (when supported) or local Smart Tools instead."

sealed interface AiSendState {
    data object Idle : AiSendState
    data object Loading : AiSendState
    data class Error(val message: String) : AiSendState
}

data class AiChatUiState(
    val messages: List<AiChatMessage> = emptyList(),
    val sendState: AiSendState = AiSendState.Idle,
    val onDeviceStatus: OnDeviceAiStatus = OnDeviceAiStatus.CHECKING,
    val downloadProgressLabel: String? = null,
    val onDeviceStatusDetail: String = "Checking on-device Gemini Nano availability…",
    val activeEngine: AiEngineMode = AiEngineMode.SMART_TOOLS,
    val cloudPromptsUsed: Int = 0,
    val maxCloudPrompts: Int = MAX_CLOUD_TEST_PROMPTS,
    val selectedPhotoUri: Uri? = null,
    val supportsImageInput: Boolean = false,
)

class AiChatViewModel(application: Application) : AndroidViewModel(application) {

    private var cloudGeminiEnabled = false

    private val _uiState = MutableStateFlow(AiChatUiState())
    val uiState: StateFlow<AiChatUiState> = _uiState.asStateFlow()

    init {
        checkOnDeviceAvailability()
    }

    fun syncCloudGeminiEnabled(enabled: Boolean) {
        cloudGeminiEnabled = enabled
        if (!enabled) {
            // Clear any selected photo if switching back to Smart Tools without on-device Nano.
            val nanoAvailable = _uiState.value.onDeviceStatus == OnDeviceAiStatus.AVAILABLE
            if (!nanoAvailable) {
                _uiState.update { it.copy(selectedPhotoUri = null) }
            }
        }
        recomputeActiveEngine()
    }

    /**
     * Step 1: Always check on-device Gemini Nano / ML Kit GenAI first.
     * Never silently falls back to a cloud/paid API when unavailable.
     */
    fun checkOnDeviceAvailability() {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    onDeviceStatus = OnDeviceAiStatus.CHECKING,
                    onDeviceStatusDetail = "Checking on-device Gemini Nano availability…",
                    downloadProgressLabel = null,
                )
            }

            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
                _uiState.update {
                    it.copy(
                        onDeviceStatus = OnDeviceAiStatus.UNAVAILABLE,
                        onDeviceStatusDetail = "On-device Gemini Nano requires Android 8.0 (API 26) or higher. Showing local Smart Tools.",
                    )
                }
                recomputeActiveEngine()
                return@launch
            }

            try {
                val client = Generation.getClient()
                val status = client.checkStatus()
                when (status) {
                    FeatureStatus.AVAILABLE -> {
                        _uiState.update {
                            it.copy(
                                onDeviceStatus = OnDeviceAiStatus.AVAILABLE,
                                onDeviceStatusDetail = "On-device Gemini Nano is ready. Private, free, and supports 1 photo per question.",
                            )
                        }
                    }

                    FeatureStatus.DOWNLOADABLE -> {
                        _uiState.update {
                            it.copy(
                                onDeviceStatus = OnDeviceAiStatus.DOWNLOADABLE,
                                onDeviceStatusDetail = "Gemini Nano is supported on this device and can be downloaded for private on-device AI.",
                            )
                        }
                    }

                    FeatureStatus.DOWNLOADING -> {
                        _uiState.update {
                            it.copy(
                                onDeviceStatus = OnDeviceAiStatus.DOWNLOADING,
                                onDeviceStatusDetail = "Gemini Nano is downloading in the background.",
                            )
                        }
                    }

                    else -> {
                        _uiState.update {
                            it.copy(
                                onDeviceStatus = OnDeviceAiStatus.UNAVAILABLE,
                                onDeviceStatusDetail = "On-device Gemini Nano is not available on this device. Using privacy-friendly local Smart Tools.",
                            )
                        }
                    }
                }
            } catch (t: Throwable) {
                Log.w(TAG, "On-device GenAI check unavailable (${t.javaClass.simpleName})")
                _uiState.update {
                    it.copy(
                        onDeviceStatus = OnDeviceAiStatus.UNAVAILABLE,
                        onDeviceStatusDetail = "On-device Gemini Nano is not supported here. Using privacy-friendly local Smart Tools.",
                    )
                }
            }
            recomputeActiveEngine()
        }
    }

    /**
     * User-initiated download only — never auto-downloads silently.
     */
    fun downloadGeminiNano() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    onDeviceStatus = OnDeviceAiStatus.DOWNLOADING,
                    onDeviceStatusDetail = "Starting Gemini Nano download…",
                    downloadProgressLabel = "Preparing…",
                )
            }
            try {
                val client = Generation.getClient()
                client.download().collect { status ->
                    when (status) {
                        is DownloadStatus.DownloadStarted -> {
                            _uiState.update {
                                it.copy(
                                    onDeviceStatus = OnDeviceAiStatus.DOWNLOADING,
                                    downloadProgressLabel = "Downloading on-device model…",
                                )
                            }
                        }

                        is DownloadStatus.DownloadProgress -> {
                            val mb = status.totalBytesDownloaded / (1024L * 1024L)
                            _uiState.update {
                                it.copy(
                                    onDeviceStatus = OnDeviceAiStatus.DOWNLOADING,
                                    downloadProgressLabel = "Downloaded ${mb} MB",
                                )
                            }
                        }

                        is DownloadStatus.DownloadCompleted -> {
                            _uiState.update {
                                it.copy(
                                    onDeviceStatus = OnDeviceAiStatus.AVAILABLE,
                                    downloadProgressLabel = null,
                                    onDeviceStatusDetail = "On-device Gemini Nano is ready. Private, free, and supports 1 photo per question.",
                                )
                            }
                            recomputeActiveEngine()
                        }

                        is DownloadStatus.DownloadFailed -> {
                            Log.w(TAG, "Gemini Nano download failed (${status.e.javaClass.simpleName})")
                            _uiState.update {
                                it.copy(
                                    onDeviceStatus = OnDeviceAiStatus.UNAVAILABLE,
                                    downloadProgressLabel = null,
                                    onDeviceStatusDetail = "Could not download Gemini Nano right now. Local Smart Tools stay ready.",
                                )
                            }
                            recomputeActiveEngine()
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                Log.w(TAG, "Gemini Nano download error (${t.javaClass.simpleName})")
                _uiState.update {
                    it.copy(
                        onDeviceStatus = OnDeviceAiStatus.UNAVAILABLE,
                        downloadProgressLabel = null,
                        onDeviceStatusDetail = "Gemini Nano download is unavailable on this device. Showing local Smart Tools.",
                    )
                }
                recomputeActiveEngine()
            }
        }
    }

    private fun recomputeActiveEngine() {
        _uiState.update { state ->
            val engine = when {
                cloudGeminiEnabled -> AiEngineMode.OPTIONAL_CLOUD_GEMINI
                state.onDeviceStatus == OnDeviceAiStatus.AVAILABLE -> AiEngineMode.ON_DEVICE_NANO
                else -> AiEngineMode.SMART_TOOLS
            }
            val supportsImages = engine == AiEngineMode.ON_DEVICE_NANO
            state.copy(
                activeEngine = engine,
                supportsImageInput = supportsImages,
                selectedPhotoUri = if (supportsImages) state.selectedPhotoUri else null,
            )
        }
    }

    fun selectSinglePhoto(uri: Uri?) {
        if (!_uiState.value.supportsImageInput && uri != null) return
        _uiState.update { it.copy(selectedPhotoUri = uri) }
    }

    fun clearSelectedPhoto() {
        _uiState.update { it.copy(selectedPhotoUri = null) }
    }

    fun sendPrompt(userText: String) {
        val state = _uiState.value
        val trimmed = userText.trim()
        val photoUri = state.selectedPhotoUri
        if (trimmed.isEmpty() && photoUri == null) return
        if (state.sendState is AiSendState.Loading) return

        // Never silently call a cloud API when Smart Tools mode is active.
        when (state.activeEngine) {
            AiEngineMode.SMART_TOOLS -> {
                _uiState.update {
                    it.copy(
                        sendState = AiSendState.Error(
                            "On-device Gemini Nano is unavailable and optional Gemini API is disabled. Use local Smart Tools below."
                        )
                    )
                }
            }

            AiEngineMode.ON_DEVICE_NANO -> {
                val promptToSend = trimmed.ifEmpty { "Describe this photo concisely." }
                sendOnDeviceNano(promptToSend, photoUri)
            }

            AiEngineMode.OPTIONAL_CLOUD_GEMINI -> {
                if (state.cloudPromptsUsed >= state.maxCloudPrompts) {
                    _uiState.update {
                        it.copy(
                            sendState = AiSendState.Error(
                                "Optional cloud testing limit reached (${state.maxCloudPrompts}/${state.maxCloudPrompts} prompts this session)."
                            )
                        )
                    }
                    return
                }
                val promptToSend = trimmed.ifEmpty { "Describe this photo concisely." }
                sendOptionalCloudGemini(promptToSend, photoUri)
            }
        }
    }

    private fun sendOnDeviceNano(promptText: String, photoUri: Uri?) {
        val userMsg = AiChatMessage(
            id = "ai_u_${UUID.randomUUID()}",
            text = promptText,
            isFromUser = true,
            hasAttachedPhoto = photoUri != null,
        )
        val assistantMsgId = "ai_m_${UUID.randomUUID()}"
        val placeholderMsg = AiChatMessage(
            id = assistantMsgId,
            text = "",
            isFromUser = false,
            isStreaming = true,
            engineLabel = "On-device Gemini Nano",
        )
        _uiState.update {
            it.copy(
                messages = it.messages + userMsg + placeholderMsg,
                sendState = AiSendState.Loading,
                selectedPhotoUri = null,
            )
        }

        viewModelScope.launch {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
                markAssistantError(assistantMsgId, "On-device Gemini Nano requires Android 8.0+.")
                return@launch
            }
            var bitmap: Bitmap? = null
            try {
                if (photoUri != null) {
                    bitmap = loadScaledBitmapFromUri(getApplication(), photoUri, maxDimensionPx = 1024)
                    if (bitmap == null) {
                        markAssistantError(assistantMsgId, "Could not load the selected photo. Please pick another image.")
                        _uiState.update { it.copy(sendState = AiSendState.Error("Photo load failed.")) }
                        return@launch
                    }
                }
                val client = Generation.getClient()
                val request = if (bitmap != null) {
                    generateContentRequest(ImagePart(bitmap), TextPart(promptText)) {}
                } else {
                    generateContentRequest(TextPart(promptText)) {}
                }
                val buffer = StringBuilder()
                client.generateContentStream(request).collect { chunk ->
                    val candidateText = chunk.candidates.firstOrNull()?.text.orEmpty()
                    if (candidateText.isNotEmpty()) {
                        buffer.append(candidateText)
                        updateAssistantMessage(assistantMsgId, buffer.toString(), isStreaming = true)
                    }
                }
                val finalText = buffer.toString()
                if (finalText.isNotBlank()) {
                    updateAssistantMessage(assistantMsgId, finalText, isStreaming = false)
                    _uiState.update { it.copy(sendState = AiSendState.Idle) }
                } else {
                    val emptyMsg = "On-device model returned an empty response."
                    markAssistantError(assistantMsgId, emptyMsg)
                    _uiState.update { it.copy(sendState = AiSendState.Error(emptyMsg)) }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                Log.e(TAG, "On-device Nano inference failed (${t.javaClass.simpleName})")
                val msg = if (photoUri != null) {
                    "This device's Gemini Nano runtime could not process the photo request (${t.localizedMessage ?: "unsupported"})."
                } else {
                    t.localizedMessage ?: "On-device Gemini Nano request failed."
                }
                markAssistantError(assistantMsgId, msg)
                _uiState.update { it.copy(sendState = AiSendState.Error(msg)) }
            } finally {
                bitmap?.recycle()
            }
        }
    }

    private fun sendOptionalCloudGemini(promptText: String, photoUri: Uri?) {
        val userMsg = AiChatMessage(
            id = "ai_u_${UUID.randomUUID()}",
            text = promptText,
            isFromUser = true,
            hasAttachedPhoto = photoUri != null,
        )
        val assistantMsg = AiChatMessage(
            id = "ai_m_${UUID.randomUUID()}",
            text = CLOUD_UNCONFIGURED_MESSAGE,
            isFromUser = false,
            isStreaming = false,
            isError = true,
            engineLabel = "Optional Cloud Gemini (not configured)",
        )
        _uiState.update {
            it.copy(
                messages = it.messages + userMsg + assistantMsg,
                sendState = AiSendState.Error(CLOUD_UNCONFIGURED_MESSAGE),
                selectedPhotoUri = null,
            )
        }
    }

    fun clearChat() {
        _uiState.update {
            it.copy(
                messages = emptyList(),
                sendState = AiSendState.Idle,
                selectedPhotoUri = null,
            )
        }
    }

    private fun updateAssistantMessage(id: String, text: String, isStreaming: Boolean) {
        _uiState.update { state ->
            state.copy(
                messages = state.messages.map { msg ->
                    if (msg.id == id) msg.copy(text = text, isStreaming = isStreaming, isError = false)
                    else msg
                },
            )
        }
    }

    private fun markAssistantError(id: String, errorText: String) {
        _uiState.update { state ->
            state.copy(
                messages = state.messages.map { msg ->
                    if (msg.id == id) msg.copy(text = errorText, isStreaming = false, isError = true)
                    else msg
                },
            )
        }
    }
}
