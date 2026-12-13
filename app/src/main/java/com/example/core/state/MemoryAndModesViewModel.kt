package com.example.core.state

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.data.remote.CloudMemory
import com.example.core.data.remote.CloudModeInstruction
import com.example.core.data.remote.CloudSyncRepository
import com.example.core.memory.MemoryCategory
import com.example.core.memory.MemoryContextRetriever
import com.example.core.memory.MemoryGuardrail
import com.example.core.memory.MemoryGuardrailResult
import com.example.core.memory.ResponseTone
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "MemoryModesVM"

data class MemoryAndModesUiState(
  val memories: List<CloudMemory> = emptyList(),
  val modeInstructions: Map<String, CloudModeInstruction> = emptyMap(),
  val searchQuery: String = "",
  val selectedCategory: MemoryCategory? = null,
  val isLoading: Boolean = true,
  val guardrailWarning: String? = null,
  val statusMessage: String? = null,
  val errorMessage: String? = null,
) {
  val pendingMemories: List<CloudMemory>
    get() = memories.filter { !it.approved }

  val approvedMemories: List<CloudMemory>
    get() = memories.filter { it.approved }

  val filteredApprovedMemories: List<CloudMemory>
    get() = approvedMemories
      .filter { item ->
        val matchesCategory = selectedCategory == null || MemoryCategory.fromKey(item.category) == selectedCategory
        val matchesQuery = searchQuery.isBlank() || item.content.contains(searchQuery, ignoreCase = true)
        matchesCategory && matchesQuery
      }
      .sortedWith(
        compareByDescending<CloudMemory> { it.pinned }
          .thenByDescending { it.clientUpdatedAtMs }
      )
}

class MemoryAndModesViewModel(
  private val currentUserId: String,
  private val cloudSync: CloudSyncRepository,
) : ViewModel() {

  private val memoriesFlow = MutableStateFlow<List<CloudMemory>>(emptyList())
  private val modeInstructionsFlow = MutableStateFlow<Map<String, CloudModeInstruction>>(emptyMap())
  private val searchQuery = MutableStateFlow("")
  private val selectedCategory = MutableStateFlow<MemoryCategory?>(null)
  private val isLoading = MutableStateFlow(true)
  private val guardrailWarning = MutableStateFlow<String?>(null)
  private val statusMessage = MutableStateFlow<String?>(null)
  private val errorMessage = MutableStateFlow<String?>(null)

  val uiState: StateFlow<MemoryAndModesUiState> = combine(
    memoriesFlow,
    modeInstructionsFlow,
    searchQuery,
    selectedCategory,
    isLoading,
    guardrailWarning,
    statusMessage,
    errorMessage,
  ) { values ->
    @Suppress("UNCHECKED_CAST")
    MemoryAndModesUiState(
      memories = values[0] as List<CloudMemory>,
      modeInstructions = values[1] as Map<String, CloudModeInstruction>,
      searchQuery = values[2] as String,
      selectedCategory = values[3] as MemoryCategory?,
      isLoading = values[4] as Boolean,
      guardrailWarning = values[5] as String?,
      statusMessage = values[6] as String?,
      errorMessage = values[7] as String?,
    )
  }.stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(5_000),
    initialValue = MemoryAndModesUiState(),
  )

  init {
    if (currentUserId.isNotBlank()) {
      viewModelScope.launch {
        cloudSync.observeMemories(currentUserId)
          .catch { error ->
            val fsErr = generateSequence(error) { it.cause }
              .filterIsInstance<FirebaseFirestoreException>()
              .firstOrNull()
            if (fsErr == null && error is CancellationException) throw error
            val root = fsErr ?: error
            Log.w(TAG, "Failed observing memories", root)
            isLoading.value = false
            errorMessage.value = root.localizedMessage ?: "Failed to load saved memories."
          }
          .collect { list ->
            memoriesFlow.value = list
            isLoading.value = false
          }
      }

      viewModelScope.launch {
        cloudSync.observeModeInstructions(currentUserId)
          .catch { error ->
            val fsErr = generateSequence(error) { it.cause }
              .filterIsInstance<FirebaseFirestoreException>()
              .firstOrNull()
            if (fsErr == null && error is CancellationException) throw error
            val root = fsErr ?: error
            Log.w(TAG, "Failed observing mode instructions", root)
          }
          .collect { list ->
            modeInstructionsFlow.value = list.associateBy { it.modeId }
          }
      }
    } else {
      isLoading.value = false
    }
  }

  fun updateSearchQuery(query: String) {
    searchQuery.value = query
  }

  fun selectCategory(category: MemoryCategory?) {
    selectedCategory.value = category
  }

  fun clearMessages() {
    guardrailWarning.value = null
    statusMessage.value = null
    errorMessage.value = null
  }

  fun validateMemoryContent(content: String): MemoryGuardrailResult {
    val result = MemoryGuardrail.inspect(content)
    guardrailWarning.value = (result as? MemoryGuardrailResult.Blocked)?.reason
    return result
  }

  fun saveMemory(
    rawContent: String,
    category: MemoryCategory,
    sourceModeId: String = "general",
    pinned: Boolean = false,
    approved: Boolean = true,
    editingId: String? = null,
    onSaved: (() -> Unit)? = null,
  ): Boolean {
    val content = rawContent.trim()
    when (val check = MemoryGuardrail.inspect(content)) {
      is MemoryGuardrailResult.Blocked -> {
        guardrailWarning.value = check.reason
        return false
      }
      MemoryGuardrailResult.Allowed -> Unit
    }
    guardrailWarning.value = null
    errorMessage.value = null

    viewModelScope.launch {
      val result = cloudSync.saveMemory(
        userId = currentUserId,
        memoryId = editingId,
        content = content,
        category = category,
        sourceModeId = sourceModeId,
        pinned = pinned,
        approved = approved,
      )
      result.fold(
        onSuccess = {
          statusMessage.value = if (editingId == null) "Saved to personal memory." else "Memory updated."
          onSaved?.invoke()
        },
        onFailure = { err ->
          errorMessage.value = err.localizedMessage ?: "Failed to save memory."
        },
      )
    }
    return true
  }

  fun approveMemory(memoryId: String) {
    viewModelScope.launch {
      cloudSync.updateMemory(userId = currentUserId, memoryId = memoryId, approved = true)
        .onSuccess { statusMessage.value = "Memory approved for AI context." }
        .onFailure { errorMessage.value = it.localizedMessage ?: "Failed to approve memory." }
    }
  }

  fun togglePinMemory(memory: CloudMemory) {
    viewModelScope.launch {
      cloudSync.updateMemory(userId = currentUserId, memoryId = memory.id, pinned = !memory.pinned)
        .onFailure { errorMessage.value = it.localizedMessage ?: "Failed to update pin." }
    }
  }

  fun deleteMemory(memoryId: String) {
    viewModelScope.launch {
      cloudSync.deleteMemory(userId = currentUserId, memoryId = memoryId)
        .onSuccess { statusMessage.value = "Memory deleted." }
        .onFailure { errorMessage.value = it.localizedMessage ?: "Failed to delete memory." }
    }
  }

  fun saveModeInstruction(
    modeId: String,
    rawInstruction: String,
    responseTone: ResponseTone,
    onSaved: (() -> Unit)? = null,
  ): Boolean {
    val trimmed = rawInstruction.trim()
    if (trimmed.isNotEmpty()) {
      if (trimmed.length > 600) {
        guardrailWarning.value = "Custom instruction must be 600 characters or fewer."
        return false
      }
      val check = MemoryGuardrail.inspect(trimmed)
      if (check is MemoryGuardrailResult.Blocked) {
        guardrailWarning.value = check.reason
        return false
      }
    }
    guardrailWarning.value = null

    viewModelScope.launch {
      cloudSync.upsertModeInstruction(
        userId = currentUserId,
        modeId = modeId,
        customInstruction = trimmed,
        responseTone = responseTone,
      ).fold(
        onSuccess = {
          statusMessage.value = "Updated instructions for $modeId mode."
          onSaved?.invoke()
        },
        onFailure = { err ->
          errorMessage.value = err.localizedMessage ?: "Failed to save mode instructions."
        },
      )
    }
    return true
  }

  fun resetModeInstruction(modeId: String) {
    viewModelScope.launch {
      cloudSync.deleteModeInstruction(userId = currentUserId, modeId = modeId)
        .onSuccess { statusMessage.value = "Reset $modeId mode to default instructions." }
        .onFailure { errorMessage.value = it.localizedMessage ?: "Failed to reset mode instruction." }
    }
  }

  fun retrieveContextForChat(
    prompt: String,
    modeId: String,
    consentEnabled: Boolean,
  ): List<String> {
    val selected = MemoryContextRetriever.selectRelevantMemories(
      memories = memoriesFlow.value,
      prompt = prompt,
      modeId = modeId,
      consentEnabled = consentEnabled,
    )
    return selected.map { mem ->
      val cat = MemoryCategory.fromKey(mem.category).label
      "[$cat] ${mem.content}"
    }
  }

  fun getModeCustomization(modeId: String): CloudModeInstruction? =
    modeInstructionsFlow.value[modeId]

  class Factory(
    private val currentUserId: String,
    private val cloudSync: CloudSyncRepository,
  ) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
      if (modelClass.isAssignableFrom(MemoryAndModesViewModel::class.java)) {
        return MemoryAndModesViewModel(currentUserId, cloudSync) as T
      }
      throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
  }
}
