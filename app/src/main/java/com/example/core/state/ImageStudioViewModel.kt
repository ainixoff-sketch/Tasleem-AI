package com.example.core.state

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.data.remote.CloudSyncRepository
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.SupportedLanguages
import com.example.core.network.NetworkMonitor
import com.example.core.vision.ImageDecoderHelper
import com.example.core.vision.SelectedVisionImage
import com.example.core.vision.VisionClient
import com.example.core.vision.VisionTask
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "ImageStudioVM"
private const val MAX_IMAGES = 4
private const val MAX_COMBINED_BYTES = 18 * 1024 * 1024

data class ImageStudioUiState(
  val selectedImages: List<SelectedVisionImage> = emptyList(),
  val selectedTask: VisionTask = VisionTask.UNDERSTAND,
  val customPrompt: String = "",
  val streamState: StreamUiState = StreamUiState.Idle,
  val analysisResult: String = "",
  val modelUsed: String = "",
  val isDecodingImages: Boolean = false,
  val isOnline: Boolean = true,
)

class ImageStudioViewModel(
  private val visionClient: VisionClient,
  private val networkMonitor: NetworkMonitor,
  private val cloudSync: CloudSyncRepository? = null,
  private val currentUserId: String = "",
) : ViewModel() {

  private val selectedImages = MutableStateFlow<List<SelectedVisionImage>>(emptyList())
  private val selectedTask = MutableStateFlow(VisionTask.UNDERSTAND)
  private val customPrompt = MutableStateFlow("")
  private val streamState = MutableStateFlow<StreamUiState>(StreamUiState.Idle)
  private val analysisResult = MutableStateFlow("")
  private val modelUsed = MutableStateFlow("")
  private val isDecodingImages = MutableStateFlow(false)

  private var activeLanguage: AppLanguage = SupportedLanguages.findByCode("en")
  private var activeJob: Job? = null

  val uiState: StateFlow<ImageStudioUiState> = combine(
    selectedImages,
    selectedTask,
    customPrompt,
    streamState,
    analysisResult,
    modelUsed,
    isDecodingImages,
    networkMonitor.isOnline,
  ) { values ->
    @Suppress("UNCHECKED_CAST")
    ImageStudioUiState(
      selectedImages = values[0] as List<SelectedVisionImage>,
      selectedTask = values[1] as VisionTask,
      customPrompt = values[2] as String,
      streamState = values[3] as StreamUiState,
      analysisResult = values[4] as String,
      modelUsed = values[5] as String,
      isDecodingImages = values[6] as Boolean,
      isOnline = values[7] as Boolean,
    )
  }.stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(5_000),
    initialValue = ImageStudioUiState(isOnline = networkMonitor.isOnline.value),
  )

  fun syncLanguage(language: AppLanguage) {
    activeLanguage = language
  }

  fun selectTask(task: VisionTask) {
    selectedTask.value = task
  }

  fun updateCustomPrompt(prompt: String) {
    customPrompt.value = prompt
  }

  fun addPickedUris(context: Context, uris: List<Uri>) {
    if (uris.isEmpty()) return
    viewModelScope.launch {
      isDecodingImages.value = true
      val current = selectedImages.value.toMutableList()
      var totalBytes = current.sumOf { it.encodedSizeBytes }
      var skippedCount = 0

      for ((idx, uri) in uris.withIndex()) {
        if (current.size >= MAX_IMAGES) {
          skippedCount++
          continue
        }
        val decoded = ImageDecoderHelper.decodeBitmapSafely(
          context = context,
          uri = uri,
          fallbackLabel = "Photo ${current.size + 1 + idx}",
        )
        if (decoded == null) {
          skippedCount++
          continue
        }
        if (totalBytes + decoded.encodedSizeBytes > MAX_COMBINED_BYTES) {
          decoded.bitmap.recycle()
          skippedCount++
          continue
        }
        current.add(decoded)
        totalBytes += decoded.encodedSizeBytes
      }

      selectedImages.value = current
      if (current.size >= 2 && selectedTask.value == VisionTask.UNDERSTAND) {
        selectedTask.value = VisionTask.COMPARE
      }
      isDecodingImages.value = false
      if (skippedCount > 0) {
        streamState.value = StreamUiState.Error(
          message = "Some images were skipped (max $MAX_IMAGES images and 18 MB combined payload).",
          isOffline = false,
        )
      }
    }
  }

  fun addCapturedUri(context: Context, uri: Uri) {
    addPickedUris(context, listOf(uri))
  }

  fun removeImage(imageId: String) {
    val existing = selectedImages.value
    val removed = existing.firstOrNull { it.id == imageId }
    selectedImages.value = existing.filterNot { it.id == imageId }
    removed?.bitmap?.recycle()
  }

  fun clearImages() {
    stopAnalysis()
    val old = selectedImages.value
    selectedImages.value = emptyList()
    analysisResult.value = ""
    modelUsed.value = ""
    old.forEach { it.bitmap.recycle() }
  }

  fun analyzeImages() {
    val images = selectedImages.value
    if (images.isEmpty()) {
      streamState.value = StreamUiState.Error("Select or capture at least one image first.")
      return
    }
    if (!networkMonitor.isOnline.value) {
      streamState.value = StreamUiState.Error(
        message = "Internet connection is required for Gemini Vision analysis.",
        isOffline = true,
      )
      return
    }
    if (activeJob?.isActive == true) return

    val task = selectedTask.value
    val prompt = customPrompt.value
    analysisResult.value = ""
    modelUsed.value = ""

    activeJob = viewModelScope.launch {
      streamState.value = StreamUiState.Loading("vision")
      try {
        val result = visionClient.streamAnalyzeImages(
          images = images.map { it.bitmap },
          task = task,
          customPrompt = prompt,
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
              modeId = "vision_${task.name.lowercase()}",
              modelUsed = result.modelUsed,
              promptChars = prompt.length + task.defaultPrompt.length,
              responseChars = result.text.length,
            )
          }
        }
      } catch (e: TimeoutCancellationException) {
        Log.e(TAG, "Gemini Vision timed out", e)
        streamState.value = StreamUiState.Error("Vision analysis timed out. Please try again.")
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.e(TAG, "Gemini Vision failed", e)
        streamState.value = StreamUiState.Error(
          message = e.localizedMessage ?: "Failed to analyze images.",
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

  override fun onCleared() {
    super.onCleared()
    selectedImages.value.forEach { it.bitmap.recycle() }
  }

  class Factory(
    private val visionClient: VisionClient,
    private val networkMonitor: NetworkMonitor,
    private val cloudSync: CloudSyncRepository? = null,
    private val currentUserId: String = "",
  ) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
      if (modelClass.isAssignableFrom(ImageStudioViewModel::class.java)) {
        return ImageStudioViewModel(visionClient, networkMonitor, cloudSync, currentUserId) as T
      }
      throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
  }
}
