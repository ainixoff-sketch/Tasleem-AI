package com.example.core.state

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.ai.AiChatClient
import com.example.core.data.ChatRepository
import com.example.core.data.local.ChatMessageEntity
import com.example.core.data.local.ConversationEntity
import com.example.core.data.local.MessageFeedback
import com.example.core.data.local.MessageRole
import com.example.core.data.local.MessageStatus
import com.example.core.data.remote.CloudSyncRepository
import com.example.core.i18n.AppLanguage
import com.example.core.memory.MemoryCandidate
import com.example.core.memory.MemoryCandidateDetector
import com.example.core.memory.ResponseTone
import com.example.core.model.SpecializedModes
import com.example.core.network.NetworkMonitor
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "ChatViewModel"

sealed interface StreamUiState {
  data object Idle : StreamUiState
  data class Loading(val modeId: String) : StreamUiState
  data class Streaming(val text: String, val modelUsed: String) : StreamUiState
  data class Error(val message: String, val isOffline: Boolean = false) : StreamUiState
}

data class ChatScreenUiState(
  val conversationId: String? = null,
  val conversationTitle: String = "",
  val modeId: String = "general",
  val messages: List<ChatMessageEntity> = emptyList(),
  val streamState: StreamUiState = StreamUiState.Idle,
  val isOnline: Boolean = true,
  val editingMessageId: String? = null,
  val pendingMemoryCandidate: MemoryCandidate? = null,
  val activeMemoryCount: Int = 0,
  val hasCustomModeInstruction: Boolean = false,
)

@OptIn(ExperimentalCoroutinesApi::class)
class ChatViewModel(
  private val chatRepository: ChatRepository,
  private val aiChatClient: AiChatClient,
  private val networkMonitor: NetworkMonitor,
  initialConversationId: String?,
  initialModeId: String,
  private val cloudSync: CloudSyncRepository? = null,
  private val currentUserId: String = "",
) : ViewModel() {

  private val activeConversationId = MutableStateFlow(initialConversationId?.takeIf { it.isNotBlank() })
  private val selectedModeId = MutableStateFlow(initialModeId.ifBlank { "general" })
  private val streamState = MutableStateFlow<StreamUiState>(StreamUiState.Idle)
  private val editingMessageId = MutableStateFlow<String?>(null)
  private val pendingMemoryCandidate = MutableStateFlow<MemoryCandidate?>(null)
  private val memoryContextCount = MutableStateFlow(0)
  private val customInstructionActive = MutableStateFlow(false)

  private var activeGenerationJob: Job? = null
  private var latestPartialText: String = ""
  private var latestModelUsed: String = ""

  private var memoryConsentEnabled: Boolean = true
  private var memoryContextProvider: (prompt: String, modeId: String) -> List<String> = { _, _ -> emptyList() }
  private var modeInstructionProvider: (modeId: String) -> Pair<String, ResponseTone> = { _ -> "" to ResponseTone.BALANCED }

  private val conversationFlow = activeConversationId.flatMapLatest { id ->
    if (id == null) flowOf(null) else chatRepository.observeConversation(id)
  }

  private val messagesFlow = activeConversationId.flatMapLatest { id ->
    if (id == null) flowOf(emptyList()) else chatRepository.observeMessages(id)
  }

  val uiState: StateFlow<ChatScreenUiState> =
    combine(
      activeConversationId,
      conversationFlow,
      selectedModeId,
      messagesFlow,
      streamState,
      networkMonitor.isOnline,
      editingMessageId,
      pendingMemoryCandidate,
      memoryContextCount,
      customInstructionActive,
    ) { values ->
      val convId = values[0] as String?
      val conv = values[1] as ConversationEntity?
      val mode = values[2] as String
      @Suppress("UNCHECKED_CAST")
      val msgs = values[3] as List<ChatMessageEntity>
      val stream = values[4] as StreamUiState
      val online = values[5] as Boolean
      val editingId = values[6] as String?
      val candidate = values[7] as MemoryCandidate?
      val memCount = values[8] as Int
      val hasCustomInstr = values[9] as Boolean

      ChatScreenUiState(
        conversationId = convId,
        conversationTitle = conv?.title ?: "",
        modeId = conv?.modeId ?: mode,
        messages = msgs,
        streamState = stream,
        isOnline = online,
        editingMessageId = editingId,
        pendingMemoryCandidate = candidate,
        activeMemoryCount = memCount,
        hasCustomModeInstruction = hasCustomInstr,
      )
    }.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5_000),
      initialValue = ChatScreenUiState(
        conversationId = initialConversationId?.takeIf { it.isNotBlank() },
        modeId = initialModeId.ifBlank { "general" },
        isOnline = networkMonitor.isOnline.value,
      ),
    )

  init {
    // Auto-flush queued offline messages when connectivity returns while viewing this chat.
    viewModelScope.launch {
      var wasOffline = !networkMonitor.isOnline.value
      networkMonitor.isOnline.collect { online ->
        if (online && wasOffline) {
          flushQueuedOfflineMessagesIfAny()
        }
        wasOffline = !online
      }
    }

    // Mirror remote Firestore messages for the active conversation into Room.
    if (cloudSync != null && currentUserId.isNotBlank()) {
      viewModelScope.launch {
        activeConversationId
          .flatMapLatest { convId ->
            if (convId == null) flowOf(null)
            else cloudSync.observeMessages(currentUserId, convId)
              .catch { error ->
                val fsErr = generateSequence(error) { it.cause }
                  .filterIsInstance<FirebaseFirestoreException>()
                  .firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                Log.w(TAG, "Cloud message sync warning for $convId", fsErr ?: error)
              }
          }
          .collect { remoteMessages ->
            val convId = activeConversationId.value
            if (convId != null && remoteMessages != null) {
              chatRepository.mergeRemoteMessages(convId, remoteMessages)
            }
          }
      }
    }
  }

  private var currentLanguage: AppLanguage = com.example.core.i18n.SupportedLanguages.findByCode("en")
  private var currentAutoDetect: Boolean = true

  fun syncLocalization(language: AppLanguage, autoDetect: Boolean) {
    currentLanguage = language
    currentAutoDetect = autoDetect
  }

  fun syncMemoryAndModeContext(
    consentEnabled: Boolean,
    approvedCount: Int,
    hasCustomModeInstruction: Boolean,
    memoryProvider: (prompt: String, modeId: String) -> List<String>,
    modeProvider: (modeId: String) -> Pair<String, ResponseTone>,
  ) {
    memoryConsentEnabled = consentEnabled
    memoryContextCount.value = if (consentEnabled) approvedCount else 0
    customInstructionActive.value = hasCustomModeInstruction
    memoryContextProvider = memoryProvider
    modeInstructionProvider = modeProvider
  }

  fun dismissMemoryCandidate() {
    pendingMemoryCandidate.value = null
  }

  fun selectMode(modeId: String) {
    selectedModeId.value = modeId
    customInstructionActive.value = modeInstructionProvider(modeId).first.isNotBlank()
    val convId = activeConversationId.value ?: return
    viewModelScope.launch {
      chatRepository.updateConversationMode(convId, modeId)
    }
  }

  fun startNewConversation(modeId: String = selectedModeId.value) {
    stopGeneration(savePartial = false)
    activeConversationId.value = null
    selectedModeId.value = modeId
    streamState.value = StreamUiState.Idle
    editingMessageId.value = null
  }

  fun openConversation(conversationId: String) {
    stopGeneration(savePartial = false)
    activeConversationId.value = conversationId
    streamState.value = StreamUiState.Idle
    editingMessageId.value = null
  }

  fun beginEditingPrompt(messageId: String) {
    editingMessageId.value = messageId
    streamState.value = StreamUiState.Idle
  }

  fun cancelEditingPrompt() {
    editingMessageId.value = null
  }

  fun sendOrEditPrompt(rawPrompt: String) {
    val prompt = rawPrompt.trim()
    if (prompt.isEmpty()) return

    if (activeGenerationJob?.isActive == true) return

    val editId = editingMessageId.value
    if (editId != null) {
      submitEditedPrompt(editId, prompt)
      return
    }

    viewModelScope.launch {
      val modeId = uiState.value.modeId
      val convId = ensureConversation(titleHint = prompt, modeId = modeId)
      val online = networkMonitor.isOnline.value

      if (memoryConsentEnabled) {
        MemoryCandidateDetector.detectCandidate(prompt, modeId)?.let { candidate ->
          pendingMemoryCandidate.value = candidate
        }
      }

      if (!online) {
        chatRepository.addMessage(
          conversationId = convId,
          role = MessageRole.USER,
          text = prompt,
          status = MessageStatus.QUEUED_OFFLINE,
        )
        streamState.value = StreamUiState.Idle
        return@launch
      }

      val historyBeforePrompt = chatRepository.getMessagesOnce(convId)
      val userMsg = chatRepository.addMessage(
        conversationId = convId,
        role = MessageRole.USER,
        text = prompt,
        status = MessageStatus.SENT,
      )
      streamReplyForPrompt(
        conversationId = convId,
        userMessage = userMsg,
        historyBeforePrompt = historyBeforePrompt,
        modeId = modeId,
      )
    }
  }

  private fun submitEditedPrompt(messageId: String, newPrompt: String) {
    editingMessageId.value = null
    viewModelScope.launch {
      val convId = activeConversationId.value ?: return@launch
      val allMessages = chatRepository.getMessagesOnce(convId)
      val targetIndex = allMessages.indexOfFirst { it.id == messageId }
      if (targetIndex == -1) return@launch

      val targetMsg = allMessages[targetIndex]
      val historyBefore = allMessages.take(targetIndex)
      // Remove all messages from target onwards, then re-insert edited user prompt cleanly
      chatRepository.deleteMessagesFrom(convId, targetMsg.createdAt)

      val online = networkMonitor.isOnline.value
      val status = if (online) MessageStatus.SENT else MessageStatus.QUEUED_OFFLINE
      val inserted = chatRepository.addMessage(
        conversationId = convId,
        role = MessageRole.USER,
        text = newPrompt,
        status = status,
      )

      if (online) {
        streamReplyForPrompt(
          conversationId = convId,
          userMessage = inserted,
          historyBeforePrompt = historyBefore,
          modeId = uiState.value.modeId,
        )
      }
    }
  }

  fun regenerateLastResponse() {
    if (activeGenerationJob?.isActive == true) return
    viewModelScope.launch {
      val convId = activeConversationId.value ?: return@launch
      val allMessages = chatRepository.getMessagesOnce(convId)
      val lastUserIndex = allMessages.indexOfLast { it.roleEnum == MessageRole.USER }
      if (lastUserIndex == -1) return@launch

      val lastUserMsg = allMessages[lastUserIndex]
      val historyBefore = allMessages.take(lastUserIndex)

      // Delete everything after the last user message so we regenerate cleanly
      val afterMessages = allMessages.drop(lastUserIndex + 1)
      afterMessages.forEach { chatRepository.deleteMessage(it.id) }

      if (!networkMonitor.isOnline.value) {
        chatRepository.updateMessageStatus(lastUserMsg.id, MessageStatus.QUEUED_OFFLINE, null)
        streamState.value = StreamUiState.Error(
          message = "You are offline. Reconnect to regenerate with Gemini.",
          isOffline = true,
        )
        return@launch
      }

      chatRepository.updateMessageStatus(lastUserMsg.id, MessageStatus.SENT, null)
      streamReplyForPrompt(
        conversationId = convId,
        userMessage = lastUserMsg,
        historyBeforePrompt = historyBefore,
        modeId = uiState.value.modeId,
      )
    }
  }

  fun retryQueuedOrFailedMessage(messageId: String) {
    if (activeGenerationJob?.isActive == true) return
    viewModelScope.launch {
      val convId = activeConversationId.value ?: return@launch
      if (!networkMonitor.isOnline.value) {
        streamState.value = StreamUiState.Error(
          message = "Still offline. Your message stays safely queued until internet returns.",
          isOffline = true,
        )
        return@launch
      }
      val allMessages = chatRepository.getMessagesOnce(convId)
      val idx = allMessages.indexOfFirst { it.id == messageId }
      if (idx == -1) return@launch
      val userMsg = allMessages[idx]
      val historyBefore = allMessages.take(idx)
      chatRepository.updateMessageStatus(userMsg.id, MessageStatus.SENT, null)
      streamReplyForPrompt(
        conversationId = convId,
        userMessage = userMsg,
        historyBeforePrompt = historyBefore,
        modeId = uiState.value.modeId,
      )
    }
  }

  fun flushQueuedOfflineMessagesIfAny() {
    if (activeGenerationJob?.isActive == true) return
    val convId = activeConversationId.value ?: return
    if (!networkMonitor.isOnline.value) return

    viewModelScope.launch {
      val queued = chatRepository.getQueuedMessages(convId)
      if (queued.isEmpty()) return@launch
      for (msg in queued) {
        if (!networkMonitor.isOnline.value) break
        val allMessages = chatRepository.getMessagesOnce(convId)
        val idx = allMessages.indexOfFirst { it.id == msg.id }
        if (idx == -1) continue
        val historyBefore = allMessages.take(idx)
        chatRepository.updateMessageStatus(msg.id, MessageStatus.SENT, null)
        val job = launchStreamJob(
          conversationId = convId,
          userMessage = msg,
          historyBeforePrompt = historyBefore,
          modeId = uiState.value.modeId,
        )
        job.join()
      }
    }
  }

  fun stopGeneration(savePartial: Boolean = true) {
    val job = activeGenerationJob ?: return
    if (!job.isActive) return
    val convId = activeConversationId.value
    val partial = latestPartialText.trim()
    val model = latestModelUsed
    job.cancel()
    activeGenerationJob = null
    streamState.value = StreamUiState.Idle

    if (savePartial && convId != null && partial.isNotEmpty()) {
      viewModelScope.launch {
        chatRepository.addMessage(
          conversationId = convId,
          role = MessageRole.MODEL,
          text = partial,
          status = MessageStatus.STOPPED_PARTIAL,
          modelUsed = model,
        )
      }
    }
    latestPartialText = ""
  }

  fun setFeedback(messageId: String, feedback: MessageFeedback) {
    viewModelScope.launch {
      chatRepository.updateMessageFeedback(messageId, feedback)
    }
  }

  fun renameActiveConversation(newTitle: String) {
    val convId = activeConversationId.value ?: return
    viewModelScope.launch {
      chatRepository.renameConversation(convId, newTitle)
    }
  }

  fun clearError() {
    if (streamState.value is StreamUiState.Error) {
      streamState.value = StreamUiState.Idle
    }
  }

  private suspend fun ensureConversation(titleHint: String, modeId: String): String {
    activeConversationId.value?.let { return it }
    val title = titleHint.replace("\n", " ").trim().take(48).ifBlank { "New Conversation" }
    val created = chatRepository.createConversation(title = title, modeId = modeId)
    activeConversationId.value = created.id
    return created.id
  }

  private fun streamReplyForPrompt(
    conversationId: String,
    userMessage: ChatMessageEntity,
    historyBeforePrompt: List<ChatMessageEntity>,
    modeId: String,
  ) {
    launchStreamJob(conversationId, userMessage, historyBeforePrompt, modeId)
  }

  private fun launchStreamJob(
    conversationId: String,
    userMessage: ChatMessageEntity,
    historyBeforePrompt: List<ChatMessageEntity>,
    modeId: String,
  ): Job {
    latestPartialText = ""
    latestModelUsed = ""
    val job = viewModelScope.launch {
      streamState.value = StreamUiState.Loading(modeId)
      val mode = SpecializedModes.findById(modeId)
      val (customInstruction, responseTone) = modeInstructionProvider(modeId)
      val memoryContext = if (memoryConsentEnabled) {
        memoryContextProvider(userMessage.text, modeId)
      } else {
        emptyList()
      }
      try {
        val result = aiChatClient.streamChatReply(
          mode = mode,
          language = currentLanguage,
          autoDetectLanguage = currentAutoDetect,
          history = historyBeforePrompt,
          prompt = userMessage.text,
          customModeInstruction = customInstruction,
          responseTone = responseTone,
          memoryContext = memoryContext,
          onFirstToken = { modelName ->
            latestModelUsed = modelName
          },
          onChunk = { accumulated, modelName ->
            latestPartialText = accumulated
            latestModelUsed = modelName
            streamState.value = StreamUiState.Streaming(accumulated, modelName)
          },
        )
        chatRepository.addMessage(
          conversationId = conversationId,
          role = MessageRole.MODEL,
          text = result.text,
          status = MessageStatus.SENT,
          modelUsed = result.modelUsed,
        )
        chatRepository.recordAiUsage(
          modeId = modeId,
          modelUsed = result.modelUsed,
          promptChars = userMessage.text.length,
          responseChars = result.text.length,
        )
        latestPartialText = ""
        streamState.value = StreamUiState.Idle
      } catch (e: TimeoutCancellationException) {
        Log.e(TAG, "Gemini streaming timed out", e)
        chatRepository.updateMessageStatus(
          userMessage.id,
          MessageStatus.FAILED,
          "Request timed out. Tap retry to resend.",
        )
        streamState.value = StreamUiState.Error(
          message = "Response timed out after primary and fallback attempts. Please try again.",
          isOffline = false,
        )
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.e(TAG, "Gemini streaming failed", e)
        val offline = !networkMonitor.isOnline.value
        val friendlyMessage = e.localizedMessage?.takeIf { it.isNotBlank() }
          ?: if (offline) "Internet connection lost. Message queued for retry." else "Gemini request failed."
        chatRepository.updateMessageStatus(
          userMessage.id,
          if (offline) MessageStatus.QUEUED_OFFLINE else MessageStatus.FAILED,
          friendlyMessage,
        )
        streamState.value = StreamUiState.Error(
          message = friendlyMessage,
          isOffline = offline,
        )
      }
    }
    activeGenerationJob = job
    return job
  }

  class Factory(
    private val chatRepository: ChatRepository,
    private val aiChatClient: AiChatClient,
    private val networkMonitor: NetworkMonitor,
    private val initialConversationId: String?,
    private val initialModeId: String,
    private val cloudSync: CloudSyncRepository? = null,
    private val currentUserId: String = "",
  ) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
      if (modelClass.isAssignableFrom(ChatViewModel::class.java)) {
        return ChatViewModel(
          chatRepository = chatRepository,
          aiChatClient = aiChatClient,
          networkMonitor = networkMonitor,
          initialConversationId = initialConversationId,
          initialModeId = initialModeId,
          cloudSync = cloudSync,
          currentUserId = currentUserId,
        ) as T
      }
      throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
  }
}

class ChatHistoryViewModel(
  private val chatRepository: ChatRepository,
  networkMonitor: NetworkMonitor,
) : ViewModel() {

  private val searchQuery = MutableStateFlow("")
  private val selectedFilter = MutableStateFlow("All")

  val isOnline: StateFlow<Boolean> = networkMonitor.isOnline

  val conversations: StateFlow<List<ConversationEntity>> =
    combine(
      chatRepository.observeConversations(),
      searchQuery,
      selectedFilter,
    ) { all, query, filter ->
      all.filter { conv ->
        val matchesFilter = when (filter) {
          "All" -> true
          "Pinned" -> conv.isPinned
          else -> conv.modeId.equals(filter, ignoreCase = true)
        }
        val matchesQuery = query.isBlank() ||
          conv.title.contains(query, ignoreCase = true) ||
          conv.lastMessagePreview.contains(query, ignoreCase = true)
        matchesFilter && matchesQuery
      }
    }.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5_000),
      initialValue = emptyList(),
    )

  fun setSearchQuery(query: String) {
    searchQuery.value = query
  }

  fun setFilter(filter: String) {
    selectedFilter.value = filter
  }

  fun renameConversation(conversationId: String, newTitle: String) {
    viewModelScope.launch {
      chatRepository.renameConversation(conversationId, newTitle)
    }
  }

  fun togglePin(conversation: ConversationEntity) {
    viewModelScope.launch {
      chatRepository.setPinned(conversation.id, !conversation.isPinned)
    }
  }

  fun deleteConversation(conversationId: String) {
    viewModelScope.launch {
      chatRepository.deleteConversation(conversationId)
    }
  }

  class Factory(
    private val chatRepository: ChatRepository,
    private val networkMonitor: NetworkMonitor,
  ) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
      if (modelClass.isAssignableFrom(ChatHistoryViewModel::class.java)) {
        return ChatHistoryViewModel(chatRepository, networkMonitor) as T
      }
      throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
  }
}
