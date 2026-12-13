package com.example.core.state

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.auth.AuthUser
import com.example.core.data.ChatRepository
import com.example.core.data.remote.CloudSyncRepository
import com.example.core.data.remote.CloudUsageLog
import com.example.core.data.remote.CloudUserProfile
import com.example.core.data.remote.UiState
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "CloudProfileVM"
private const val STOP_TIMEOUT_MS = 5_000L

class CloudProfileViewModel(
  private val authUser: AuthUser,
  private val cloudSync: CloudSyncRepository,
  private val chatRepository: ChatRepository,
) : ViewModel() {

  private val currentUserId = authUser.uid

  val profileState: StateFlow<UiState<CloudUserProfile?>> =
    cloudSync.observeUserProfile(currentUserId)
      .map<CloudUserProfile?, UiState<CloudUserProfile?>> { UiState.Success(it) }
      .catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
          .filterIsInstance<FirebaseFirestoreException>()
          .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(TAG, "Error observing user profile", rootError)
        emit(UiState.Error(rootError.localizedMessage ?: "Failed to load cloud profile"))
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
        initialValue = UiState.Loading,
      )

  val usageLogsState: StateFlow<UiState<List<CloudUsageLog>>> =
    cloudSync.observeUsageLogs(currentUserId)
      .map<List<CloudUsageLog>, UiState<List<CloudUsageLog>>> { UiState.Success(it) }
      .catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
          .filterIsInstance<FirebaseFirestoreException>()
          .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(TAG, "Error observing usage logs", rootError)
        emit(UiState.Error(rootError.localizedMessage ?: "Failed to load usage telemetry"))
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
        initialValue = UiState.Loading,
      )

  init {
    // 1. Ensure user profile doc exists in Firestore and claim any legacy Phase 2 local chats.
    viewModelScope.launch {
      chatRepository.claimLegacyLocalChatsAndPush()
    }
    // 2. Continuously mirror remote conversations into Room while authenticated.
    viewModelScope.launch {
      cloudSync.observeConversations(currentUserId)
        .catch { error ->
          val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          Log.w(TAG, "Cloud conversation sync warning", firestoreError ?: error)
        }
        .collect { remoteConversations ->
          chatRepository.mergeRemoteConversations(remoteConversations)
        }
    }
  }

  fun syncProfileOnLaunchOrPreferenceChange(preferredLanguage: String, preferredTheme: String) {
    viewModelScope.launch {
      cloudSync.upsertUserProfileOnLogin(
        user = authUser,
        preferredLanguage = preferredLanguage,
        preferredTheme = preferredTheme,
      )
    }
  }

  fun syncPreferences(preferredLanguage: String, preferredTheme: String) {
    viewModelScope.launch {
      cloudSync.syncUserPreferences(
        userId = currentUserId,
        preferredLanguage = preferredLanguage,
        preferredTheme = preferredTheme,
      )
    }
  }

  class Factory(
    private val authUser: AuthUser,
    private val cloudSync: CloudSyncRepository,
    private val chatRepository: ChatRepository,
  ) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
      if (modelClass.isAssignableFrom(CloudProfileViewModel::class.java)) {
        return CloudProfileViewModel(authUser, cloudSync, chatRepository) as T
      }
      throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
  }
}
