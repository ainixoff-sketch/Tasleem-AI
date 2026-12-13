package com.example.core.state

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.data.remote.CloudSyncRepository
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.SupportedLanguages
import com.example.core.network.NetworkMonitor
import com.example.core.research.ResearchClient
import com.example.core.research.ResearchFilter
import com.example.core.research.ResearchMode
import com.example.core.research.ResearchSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "ResearchVM"

data class ResearchUiState(
  val query: String = "",
  val selectedMode: ResearchMode = ResearchMode.CURRENT_WEB,
  val selectedFilter: ResearchFilter = ResearchFilter.ALL,
  val streamState: StreamUiState = StreamUiState.Idle,
  val synthesisText: String = "",
  val modelUsed: String = "",
  val searchQueries: List<String> = emptyList(),
  val sources: List<ResearchSource> = emptyList(),
  val sourceDomainFilter: String = "",
  val isOnline: Boolean = true,
) {
  val filteredSources: List<ResearchSource>
    get() = if (sourceDomainFilter.isBlank()) {
      sources
    } else {
      sources.filter {
        it.domain.contains(sourceDomainFilter, ignoreCase = true) ||
          it.title.contains(sourceDomainFilter, ignoreCase = true)
      }
    }
}

class ResearchViewModel(
  private val researchClient: ResearchClient,
  private val networkMonitor: NetworkMonitor,
  private val cloudSync: CloudSyncRepository? = null,
  private val currentUserId: String = "",
) : ViewModel() {

  private val query = MutableStateFlow("")
  private val selectedMode = MutableStateFlow(ResearchMode.CURRENT_WEB)
  private val selectedFilter = MutableStateFlow(ResearchFilter.ALL)
  private val streamState = MutableStateFlow<StreamUiState>(StreamUiState.Idle)
  private val synthesisText = MutableStateFlow("")
  private val modelUsed = MutableStateFlow("")
  private val searchQueries = MutableStateFlow<List<String>>(emptyList())
  private val sources = MutableStateFlow<List<ResearchSource>>(emptyList())
  private val sourceDomainFilter = MutableStateFlow("")

  private var activeLanguage: AppLanguage = SupportedLanguages.findByCode("en")
  private var activeJob: Job? = null

  val uiState: StateFlow<ResearchUiState> = combine(
    query,
    selectedMode,
    selectedFilter,
    streamState,
    synthesisText,
    modelUsed,
    searchQueries,
    sources,
    sourceDomainFilter,
    networkMonitor.isOnline,
  ) { values ->
    @Suppress("UNCHECKED_CAST")
    ResearchUiState(
      query = values[0] as String,
      selectedMode = values[1] as ResearchMode,
      selectedFilter = values[2] as ResearchFilter,
      streamState = values[3] as StreamUiState,
      synthesisText = values[4] as String,
      modelUsed = values[5] as String,
      searchQueries = values[6] as List<String>,
      sources = values[7] as List<ResearchSource>,
      sourceDomainFilter = values[8] as String,
      isOnline = values[9] as Boolean,
    )
  }.stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(5_000),
    initialValue = ResearchUiState(isOnline = networkMonitor.isOnline.value),
  )

  fun syncLanguage(language: AppLanguage) {
    activeLanguage = language
  }

  fun updateQuery(newQuery: String) {
    query.value = newQuery
  }

  fun selectMode(mode: ResearchMode) {
    selectedMode.value = mode
  }

  fun selectFilter(filter: ResearchFilter) {
    selectedFilter.value = filter
  }

  fun updateSourceDomainFilter(filter: String) {
    sourceDomainFilter.value = filter
  }

  fun runResearch(overrideQuery: String? = null) {
    val activeQuery = (overrideQuery ?: query.value).trim()
    if (activeQuery.isEmpty()) {
      streamState.value = StreamUiState.Error("Enter a topic, question, or website URL to research.")
      return
    }
    if (overrideQuery != null) {
      query.value = activeQuery
    }
    if (!networkMonitor.isOnline.value) {
      streamState.value = StreamUiState.Error(
        message = "Internet connection is required for live Google Search research.",
        isOffline = true,
      )
      return
    }
    if (activeJob?.isActive == true) return

    val mode = selectedMode.value
    val filter = selectedFilter.value
    synthesisText.value = ""
    modelUsed.value = ""
    searchQueries.value = emptyList()
    sources.value = emptyList()
    sourceDomainFilter.value = ""

    activeJob = viewModelScope.launch {
      streamState.value = StreamUiState.Loading("research")
      try {
        val result = researchClient.streamResearch(
          query = activeQuery,
          mode = mode,
          filter = filter,
          language = activeLanguage,
          onFirstToken = { model -> modelUsed.value = model },
          onChunk = { accumulated, model, queries, chunks ->
            modelUsed.value = model
            searchQueries.value = queries
            sources.value = chunks
            streamState.value = StreamUiState.Streaming(accumulated, model)
          },
        )
        synthesisText.value = result.text
        modelUsed.value = result.modelUsed
        searchQueries.value = result.searchQueries
        sources.value = result.sources
        streamState.value = StreamUiState.Idle

        if (cloudSync != null && currentUserId.isNotBlank()) {
          launch {
            cloudSync.logAiUsage(
              userId = currentUserId,
              modeId = "research_${mode.name.lowercase()}",
              modelUsed = result.modelUsed,
              promptChars = activeQuery.length,
              responseChars = result.text.length,
            )
          }
        }
      } catch (e: TimeoutCancellationException) {
        Log.e(TAG, "Web research timed out", e)
        streamState.value = StreamUiState.Error("Research timed out. Please try a narrower query.")
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.e(TAG, "Web research failed", e)
        streamState.value = StreamUiState.Error(
          message = e.localizedMessage ?: "Failed to complete live web research.",
          isOffline = !networkMonitor.isOnline.value,
        )
      }
    }
  }

  fun stopResearch() {
    val currentStream = streamState.value
    activeJob?.cancel()
    activeJob = null
    if (currentStream is StreamUiState.Streaming && currentStream.text.isNotBlank()) {
      synthesisText.value = currentStream.text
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
    private val researchClient: ResearchClient,
    private val networkMonitor: NetworkMonitor,
    private val cloudSync: CloudSyncRepository? = null,
    private val currentUserId: String = "",
  ) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
      if (modelClass.isAssignableFrom(ResearchViewModel::class.java)) {
        return ResearchViewModel(researchClient, networkMonitor, cloudSync, currentUserId) as T
      }
      throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
  }
}
