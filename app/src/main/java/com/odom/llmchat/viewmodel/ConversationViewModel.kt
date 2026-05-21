package com.odom.llmchat.viewmodel

import android.app.Application
import android.speech.SpeechRecognizer
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.odom.llmchat.manager.ModelDownloadManager
import com.odom.llmchat.manager.SpeechRecognizerManager
import com.odom.llmchat.manager.TtsManager
import com.odom.llmchat.model.AvatarState
import com.odom.llmchat.repository.SmolLMRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.sin

sealed class ModelState {
    object Checking : ModelState()
    data class Downloading(val progress: Float) : ModelState()
    object Initializing : ModelState()
    object Ready : ModelState()
    data class Error(val message: String) : ModelState()
}

data class ConversationUiState(
    val avatarState: AvatarState = AvatarState.Idle,
    val statusText: String = "Tap mic to speak",
    val lastUserText: String = "",
    val lastAssistantText: String = "",
    val isError: Boolean = false,
    val errorMessage: String = "",
    val modelState: ModelState = ModelState.Checking
)

private const val SYSTEM_PROMPT =
    "You are a friendly conversational AI assistant. " +
    "Keep your answers concise and natural for spoken conversation ??" +
    "aim for 1 to 3 sentences. Avoid bullet points, markdown, or headers."

class ConversationViewModel(application: Application) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(ConversationUiState())
    val uiState: StateFlow<ConversationUiState> = _uiState.asStateFlow()

    private var repository: SmolLMRepository? = null
    private val downloadManager = ModelDownloadManager(application)
    private val ttsManager = TtsManager(application)
    private var sttManager: SpeechRecognizerManager? = null
    private var mouthAnimationJob: Job? = null

    init {
        ttsManager.onSpeakingFinished = {
            viewModelScope.launch {
                stopMouthAnimation()
                _uiState.update { it.copy(avatarState = AvatarState.Idle, statusText = "Tap mic to speak") }
            }
        }
        viewModelScope.launch { initModel() }
    }

    private suspend fun initModel() {
        if (!downloadManager.isDownloaded) {
            _uiState.update { it.copy(modelState = ModelState.Downloading(0f)) }
            val result = downloadManager.download { progress ->
                _uiState.update { it.copy(modelState = ModelState.Downloading(progress)) }
            }
            if (result.isFailure) {
                _uiState.update {
                    it.copy(modelState = ModelState.Error("Download failed: ${result.exceptionOrNull()?.message}"))
                }
                return
            }
        }
        _uiState.update { it.copy(modelState = ModelState.Initializing) }
        try {
            val repo = SmolLMRepository()
            repo.load(downloadManager.modelFile.absolutePath, SYSTEM_PROMPT)
            repository = repo
            _uiState.update { it.copy(modelState = ModelState.Ready) }
        } catch (e: Exception) {
            _uiState.update { it.copy(modelState = ModelState.Error("Model init failed: ${e.message}")) }
        }
    }

    fun retryModelInit() {
        viewModelScope.launch { initModel() }
    }

    fun onMicButtonTapped() {
        if (_uiState.value.modelState !is ModelState.Ready) return
        when (_uiState.value.avatarState) {
            is AvatarState.Idle -> startListening()
            is AvatarState.Listening -> stopListeningEarly()
            else -> {}
        }
    }

    private fun startListening() {
        _uiState.update {
            it.copy(
                avatarState = AvatarState.Listening,
                statusText = "Listening...",
                isError = false,
                lastUserText = ""
            )
        }
        sttManager = SpeechRecognizerManager(
            context = getApplication(),
            onResult = { text -> handleSpeechResult(text) },
            onError = { code -> handleSpeechError(code) },
            onPartialResult = { partial -> _uiState.update { it.copy(lastUserText = partial) } }
        )
        sttManager?.start()
    }

    private fun handleSpeechResult(text: String) {
        sttManager?.stop()
        sttManager = null
        _uiState.update {
            it.copy(
                avatarState = AvatarState.Thinking,
                statusText = "Thinking...",
                lastUserText = text
            )
        }
        viewModelScope.launch {
            val result = repository!!.sendMessage(text)
            result.fold(
                onSuccess = { reply ->
                    startSpeaking(cleanForSpeech(reply))
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            avatarState = AvatarState.Idle,
                            statusText = "Tap mic to speak",
                            isError = true,
                            errorMessage = "Error: ${error.message}"
                        )
                    }
                }
            )
        }
    }

    private fun startSpeaking(text: String) {
        _uiState.update {
            it.copy(
                avatarState = AvatarState.Speaking(0f),
                statusText = "Speaking...",
                lastAssistantText = text
            )
        }
        startMouthAnimation()
        ttsManager.speak(text)
    }

    private fun startMouthAnimation() {
        mouthAnimationJob = viewModelScope.launch {
            var phase = 0.0
            while (isActive) {
                phase += 0.3
                val open = ((sin(phase) + 1.0) / 2.0).toFloat().coerceIn(0f, 1f)
                _uiState.update { state ->
                    if (state.avatarState is AvatarState.Speaking)
                        state.copy(avatarState = AvatarState.Speaking(open))
                    else state
                }
                delay(50L)
            }
        }
    }

    private fun stopMouthAnimation() {
        mouthAnimationJob?.cancel()
        mouthAnimationJob = null
    }

    private fun stopListeningEarly() {
        sttManager?.stop()
        sttManager = null
        _uiState.update { it.copy(avatarState = AvatarState.Idle, statusText = "Tap mic to speak") }
    }

    private fun handleSpeechError(errorCode: Int) {
        sttManager = null
        val message = when (errorCode) {
            SpeechRecognizer.ERROR_NO_MATCH -> "Didn't catch that ??try again."
            SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech detected."
            SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Network error ??check your connection."
            SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Microphone busy ??try again."
            else -> "Could not understand ??try again."
        }
        _uiState.update {
            it.copy(
                avatarState = AvatarState.Idle,
                statusText = "Tap mic to speak",
                isError = true,
                errorMessage = message
            )
        }
    }

    private fun cleanForSpeech(text: String): String =
        text
            .replace(Regex("\\*+"), "")
            .replace(Regex("#+\\s*"), "")
            .replace(Regex("^-\\s+", RegexOption.MULTILINE), "")
            .replace(Regex("\\[([^]]+)]\\([^)]+\\)"), "$1")
            .replace(Regex("\\n{2,}"), ". ")
            .replace("\n", " ")
            .trim()

    override fun onCleared() {
        super.onCleared()
        stopMouthAnimation()
        sttManager?.stop()
        ttsManager.shutdown()
        repository?.close()
    }
}

