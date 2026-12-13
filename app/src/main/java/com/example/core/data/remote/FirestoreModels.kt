package com.example.core.data.remote

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class CloudUserProfile(
  @DocumentId val id: String = "",
  val userId: String = "",
  val displayName: String = "",
  val email: String? = null,
  val photoUrl: String? = null,
  val preferredLanguage: String = "en",
  val preferredTheme: String = "DARK",
  val dailyRequestCount: Long = 0L,
  val lastQuotaDate: String = "",
  val totalTokensEstimate: Long = 0L,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class CloudConversation(
  @DocumentId val id: String = "",
  val userId: String = "",
  val title: String = "",
  val modeId: String = "general",
  val pinned: Boolean = false,
  val lastMessagePreview: String = "",
  val clientUpdatedAtMs: Long = 0L,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class CloudMessage(
  @DocumentId val id: String = "",
  val userId: String = "",
  val conversationId: String = "",
  val role: String = "USER",
  val text: String = "",
  val status: String = "SENT",
  val feedback: String = "NONE",
  val modelUsed: String = "",
  val errorMessage: String? = null,
  val clientCreatedAtMs: Long = 0L,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class CloudUsageLog(
  @DocumentId val id: String = "",
  val userId: String = "",
  val modeId: String = "general",
  val modelUsed: String = "",
  val promptChars: Long = 0L,
  val responseChars: Long = 0L,
  val estimatedTokens: Long = 0L,
  val dayKey: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class CloudMemory(
  @DocumentId val id: String = "",
  val userId: String = "",
  val content: String = "",
  val category: String = "CONTEXT",
  val sourceModeId: String = "general",
  val pinned: Boolean = false,
  val approved: Boolean = true,
  val clientUpdatedAtMs: Long = 0L,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class CloudModeInstruction(
  @DocumentId val id: String = "",
  val userId: String = "",
  val modeId: String = "general",
  val customInstruction: String = "",
  val responseTone: String = "BALANCED",
  val clientUpdatedAtMs: Long = 0L,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

sealed interface UiState<out T> {
  data object Loading : UiState<Nothing>
  data class Success<T>(val data: T) : UiState<T>
  data class Error(val message: String) : UiState<Nothing>
}
