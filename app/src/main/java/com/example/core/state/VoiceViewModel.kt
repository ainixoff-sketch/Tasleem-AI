package com.example.core.state

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.ai.AiChatClient
import com.example.core.data.local.ChatMessageEntity
import com.example.core.data.local.MessageRole
import com.example.core.data.local.MessageStatus
import com.example.core.data.remote.CloudSyncRepository
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.SupportedLanguages
import com.example.core.model.SpecializedModes
import com.example.core.network.NetworkMonitor
import com.example.core.voice.VoiceController
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

private const val TAG = "VoiceViewModel"

data class VoiceTurn(
  val id: String = UUID.randomUUID().toString(),
  val role: MessageRole,
  val text: String,
  val modelUsed: String = "",
)

data class VoiceUiState(
  val turns: List<VoiceTurn> = emptyList(),
  val isListening: Boolean = false,
  val isThinking: Boolean = false,
  val isSpeaking: Boolean = false,
  val ttsReady: Boolean = false,
  val speechAvailable: Boolean = true,
  val liveConversationMode: Boolean = false,
  val autoSpeakReplies: Boolean = true,
  val partialTranscript: String = "",
  val rmsLevel: Float = 0f,
  val streamingReply: String = "",
  val streamingModel: String = "",
  val errorMessage: String? = null,
  val isOnline: Boolean = true,
)

class VoiceViewModel(
  private val voiceController: VoiceController,
  private val aiChatClient: AiChatClient,
  private val networkMonitor: NetworkMonitor,
  private val cloudSync: CloudSyncRepository? = null,
  private val currentUserId: String = "",
) : ViewModel() {

  private val turns = MutableStateFlow<List<VoiceTurn>>(emptyList())
  private val isThinking = MutableStateFlow(false)
  private val liveConversationMode = MutableStateFlow(false)
  private val autoSpeakReplies = MutableStateFlow(true)
  private val streamingReply = MutableStateFlow("")
  private val streamingModel = MutableStateFlow("")
  private val errorMessage = MutableStateFlow<String?>(null)

  private var activeLanguage: AppLanguage = SupportedLanguages.findByCode("en")
  private var autoDetectLanguage: Boolean = true
  private var activeJob: Job? = null

  val uiState: StateFlow<VoiceUiState> = combine(
    turns,
    voiceController.isListening,
    isThinking,
    voiceController.isSpeaking,
    voiceController.ttsReady,
    liveConversationMode,
    autoSpeakReplies,
    voiceController.partialTranscript,
    voiceController.rmsLevel,
    streamingReply,
    streamingModel,
    errorMessage,
    networkMonitor.isOnline,
  ) { values ->
    @Suppress("UNCHECKED_CAST")
    VoiceUiState(
      turns = values[0] as List<VoiceTurn>,
      isListening = values[1] as Boolean,
      isThinking = values[2] as Boolean,
      isSpeaking = values[3] as Boolean,
      ttsReady = values[4] as Boolean,
      speechAvailable = voiceController.speechAvailable,
      liveConversationMode = values[5] as Boolean,
      autoSpeakReplies = values[6] as Boolean,
      partialTranscript = values[7] as String,
      rmsLevel = values[8] as Float,
      streamingReply = values[9] as String,
      streamingModel = values[10] as String,
      errorMessage = values[11] as String?,
      isOnline = values[12] as Boolean,
    )
  }.stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(5_000),
    initialValue = VoiceUiState(
      speechAvailable = voiceController.speechAvailable,
      isOnline = networkMonitor.isOnline.value,
    ),
  )

  fun syncVoiceSettings(
    voiceName: String,
    speechRate: Float,
    language: AppLanguage,
    autoDetect: Boolean,
  ) {
    activeLanguage = language
    autoDetectLanguage = autoDetect
    voiceController.configureVoice(voiceName, speechRate, language)
  }

  fun toggleLiveConversationMode(enabled: Boolean) {
    liveConversationMode.value = enabled
    if (enabled) {
      autoSpeakReplies.value = true
    }
  }

  fun toggleAutoSpeak(enabled: Boolean) {
    autoSpeakReplies.value = enabled
    if (!enabled) {
      voiceController.stopSpeaking()
    }
  }

  fun startListening() {
    errorMessage.value = null
    interruptSpeechAndGeneration()
    voiceController.startListening(
      language = activeLanguage,
      onResult = { recognized ->
        submitPrompt(recognized)
      },
      onError = { err ->
        errorMessage.value = err
      },
    )
  }

  fun stopListening() {
    voiceController.stopListening()
  }

  fun interruptSpeechAndGeneration() {
    voiceController.stopSpeaking()
    activeJob?.cancel()
    activeJob = null
    isThinking.value = false
    streamingReply.value = ""
    streamingModel.value = ""
  }

  fun submitPrompt(rawText: String) {
    val prompt = rawText.trim()
    if (prompt.isEmpty()) return
    if (!networkMonitor.isOnline.value) {
      errorMessage.value = "Internet connection required for live Gemini Voice replies."
      return
    }
    interruptSpeechAndGeneration()
    errorMessage.value = null

    val historyBefore = turns.value.mapIndexed { idx, turn ->
      ChatMessageEntity(
        id = turn.id,
        conversationId = "voice_session",
        role = turn.role.name,
        text = turn.text,
        status = MessageStatus.SENT.name,
        modelUsed = turn.modelUsed,
        createdAt = idx.toLong(),
      )
    }

    turns.value = turns.value + VoiceTurn(role = MessageRole.USER, text = prompt)
    isThinking.value = true

    activeJob = viewModelScope.launch {
      try {
        val result = aiChatClient.streamChatReply(
          mode = SpecializedModes.findById("voice"),
          language = activeLanguage,
          autoDetectLanguage = autoDetectLanguage,
          history = historyBefore,
          prompt = prompt,
          onFirstToken = { modelName ->
            streamingModel.value = modelName
          },
          onChunk = { accumulated, modelName ->
            streamingReply.value = accumulated
            streamingModel.value = modelName
          },
        )
        turns.value = turns.value + VoiceTurn(
          role = MessageRole.MODEL,
          text = result.text,
          modelUsed = result.modelUsed,
        )
        isThinking.value = false
        streamingReply.value = ""
        streamingModel.value = ""

        if (cloudSync != null && currentUserId.isNotBlank()) {
          launch {
            cloudSync.logAiUsage(
              userId = currentUserId,
              modeId = "voice",
              modelUsed = result.modelUsed,
              promptChars = prompt.length,
              responseChars = result.text.length,
            )
          }
        }

        if (autoSpeakReplies.value) {
          voiceController.speak(result.text) {
            if (liveConversationMode.value) {
              viewModelScope.launch {
                startListening()
              }
            }
          }
        }
      } catch (e: TimeoutCancellationException) {
        Log.e(TAG, "Voice AI request timed out", e)
        isThinking.value = false
        streamingReply.value = ""
        errorMessage.value = "Voice response timed out. Please try again."
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.e(TAG, "Voice AI request failed", e)
        isThinking.value = false
        streamingReply.value = ""
        errorMessage.value = e.localizedMessage ?: "Voice assistant failed to generate a reply."
      }
    }
  }

  fun speakTurn(text: String) {
    voiceController.speak(text)
  }

  fun clearConversation() {
    interruptSpeechAndGeneration()
    turns.value = emptyList()
    errorMessage.value = null
  }

  fun clearError() {
    errorMessage.value = null
  }

  override fun onCleared() {
    super.onCleared()
    voiceController.release()
  }

  class Factory(
    private val voiceController: VoiceController,
    private val aiChatClient: AiChatClient,
    private val networkMonitor: NetworkMonitor,
    private val cloudSync: CloudSyncRepository? = null,
    private val currentUserId: String = "",
  ) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
      if (modelClass.isAssignableFrom(VoiceViewModel::class.java)) {
        return VoiceViewModel(voiceController, aiChatClient, networkMonitor, cloudSync, currentUserId) as T
      }
      throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
  }
}
