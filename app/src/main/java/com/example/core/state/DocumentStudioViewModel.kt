package com.example.core.state

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.data.remote.CloudSyncRepository
import com.example.core.docs.DocumentClient
import com.example.core.docs.DocumentParserHelper
import com.example.core.docs.DocumentTask
import com.example.core.docs.DocumentValidationResult
import com.example.core.docs.ParsedDocument
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.SupportedLanguages
import com.example.core.network.NetworkMonitor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "DocumentStudioVM"

data class DocumentStudioUiState(
  val selectedDocument: ParsedDocument? = null,
  val selectedTask: DocumentTask = DocumentTask.SUMMARIZE,
  val customQuestion: String = "",
  val streamState: StreamUiState = StreamUiState.Idle,
  val analysisResult: String = "",
  val modelUsed: String = "",
  val isParsingFile: Boolean = false,
  val isOnline: Boolean = true,
)

class DocumentStudioViewModel(
  private val documentClient: DocumentClient,
  private val networkMonitor: NetworkMonitor,
  private val cloudSync: CloudSyncRepository? = null,
  private val currentUserId: String = "",
) : ViewModel() {

  private val selectedDocument = MutableStateFlow<ParsedDocument?>(null)
  private val selectedTask = MutableStateFlow(DocumentTask.SUMMARIZE)
  private val customQuestion = MutableStateFlow("")
  private val streamState = MutableStateFlow<StreamUiState>(StreamUiState.Idle)
  private val analysisResult = MutableStateFlow("")
  private val modelUsed = MutableStateFlow("")
  private val isParsingFile = MutableStateFlow(false)

  private var activeLanguage: AppLanguage = SupportedLanguages.findByCode("en")
  private var activeJob: Job? = null

  val uiState: StateFlow<DocumentStudioUiState> = combine(
    selectedDocument,
    selectedTask,
    customQuestion,
    streamState,
    analysisResult,
    modelUsed,
    isParsingFile,
    networkMonitor.isOnline,
  ) { values ->
    DocumentStudioUiState(
      selectedDocument = values[0] as ParsedDocument?,
      selectedTask = values[1] as DocumentTask,
      customQuestion = values[2] as String,
      streamState = values[3] as StreamUiState,
      analysisResult = values[4] as String,
      modelUsed = values[5] as String,
      isParsingFile = values[6] as Boolean,
      isOnline = values[7] as Boolean,
    )
  }.stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(5_000),
    initialValue = DocumentStudioUiState(isOnline = networkMonitor.isOnline.value),
  )

  fun syncLanguage(language: AppLanguage) {
    activeLanguage = language
  }

  fun selectTask(task: DocumentTask) {
    selectedTask.value = task
  }

  fun updateCustomQuestion(question: String) {
    customQuestion.value = question
  }

  fun loadDocument(context: Context, uri: Uri) {
    viewModelScope.launch {
      isParsingFile.value = true
      streamState.value = StreamUiState.Idle
      when (val result = DocumentParserHelper.loadAndValidateDocument(context, uri)) {
        is DocumentValidationResult.Valid -> {
          selectedDocument.value = result.document
          analysisResult.value = ""
          modelUsed.value = ""
        }
        is DocumentValidationResult.Invalid -> {
          streamState.value = StreamUiState.Error(result.reason)
        }
      }
      isParsingFile.value = false
    }
  }

  fun setParsedDocumentForTest(document: ParsedDocument) {
    selectedDocument.value = document
    analysisResult.value = ""
    modelUsed.value = ""
    streamState.value = StreamUiState.Idle
  }

  fun clearDocument() {
    stopAnalysis()
    selectedDocument.value = null
    analysisResult.value = ""
    modelUsed.value = ""
  }

  fun analyzeDocument() {
    val doc = selectedDocument.value
    if (doc == null) {
      streamState.value = StreamUiState.Error("Select a supported file (PDF, DOCX, TXT, CSV, XLSX, PPTX) first.")
      return
    }
    if (!networkMonitor.isOnline.value) {
      streamState.value = StreamUiState.Error(
        message = "Internet connection is required for Gemini document analysis.",
        isOffline = true,
      )
      return
    }
    if (activeJob?.isActive == true) return

    val task = selectedTask.value
    val question = customQuestion.value
    analysisResult.value = ""
    modelUsed.value = ""

    activeJob = viewModelScope.launch {
      streamState.value = StreamUiState.Loading("document")
      try {
        val result = documentClient.streamAnalyzeDocument(
          document = doc,
          task = task,
          customQuestion = question,
          language = activeLanguage,
          onFirstToken = { model -> modelUsed.value = model },
          onChunk = { accumulated, model ->
            modelUsed.value = model
            streamState.value = StreamUiState.Streaming(accumulated, model)
          },
        )
        analysisResult.value = result.text
        modelUsed.value = result.modelUsed
        streamState.value = StreamUiState.Idle

        if (cloudSync != null && currentUserId.isNotBlank()) {
          launch {
            cloudSync.logAiUsage(
              userId = currentUserId,
              modeId = "document_${doc.extension.lowercase()}",
              modelUsed = result.modelUsed,
              promptChars = question.length + doc.extractedText.length.coerceAtMost(20_000),
              responseChars = result.text.length,
            )
          }
        }
      } catch (e: TimeoutCancellationException) {
        Log.e(TAG, "Document analysis timed out", e)
        streamState.value = StreamUiState.Error("Document analysis timed out. Please try again.")
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.e(TAG, "Document analysis failed", e)
        streamState.value = StreamUiState.Error(
          message = e.localizedMessage ?: "Failed to analyze document.",
          isOffline = !networkMonitor.isOnline.value,
        )
      }
    }
  }

  fun stopAnalysis() {
    val currentStream = streamState.value
    activeJob?.cancel()
    activeJob = null
    if (currentStream is StreamUiState.Streaming && currentStream.text.isNotBlank()) {
      analysisResult.value = currentStream.text
      modelUsed.value = currentStream.modelUsed
    }
    streamState.value = StreamUiState.Idle
  }

  fun clearError() {
    if (streamState.value is StreamUiState.Error) {
      streamState.value = StreamUiState.Idle
    }
  }

  class Factory(
    private val documentClient: DocumentClient,
    private val networkMonitor: NetworkMonitor,
    private val cloudSync: CloudSyncRepository? = null,
    private val currentUserId: String = "",
  ) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
      if (modelClass.isAssignableFrom(DocumentStudioViewModel::class.java)) {
        return DocumentStudioViewModel(documentClient, networkMonitor, cloudSync, currentUserId) as T
      }
      throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
  }
}
