package com.example.core.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

enum class MessageRole {
  USER,
  MODEL;

  companion object {
    fun from(value: String): MessageRole =
      entries.firstOrNull { it.name == value } ?: USER
  }
}

enum class MessageStatus {
  SENT,
  QUEUED_OFFLINE,
  STOPPED_PARTIAL,
  FAILED;

  companion object {
    fun from(value: String): MessageStatus =
      entries.firstOrNull { it.name == value } ?: SENT
  }
}

enum class MessageFeedback {
  NONE,
  UP,
  DOWN;

  companion object {
    fun from(value: String): MessageFeedback =
      entries.firstOrNull { it.name == value } ?: NONE
  }
}

@Entity(tableName = "conversations")
data class ConversationEntity(
  @PrimaryKey val id: String = UUID.randomUUID().toString(),
  val ownerUid: String = "",
  val title: String,
  val modeId: String = "general",
  val isPinned: Boolean = false,
  val lastMessagePreview: String = "",
  val createdAt: Long = System.currentTimeMillis(),
  val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(
  tableName = "chat_messages",
  foreignKeys = [
    ForeignKey(
      entity = ConversationEntity::class,
      parentColumns = ["id"],
      childColumns = ["conversationId"],
      onDelete = ForeignKey.CASCADE,
    )
  ],
  indices = [Index(value = ["conversationId", "createdAt"])],
)
data class ChatMessageEntity(
  @PrimaryKey val id: String = UUID.randomUUID().toString(),
  val conversationId: String,
  val role: String,
  val text: String,
  val status: String = MessageStatus.SENT.name,
  val feedback: String = MessageFeedback.NONE.name,
  val modelUsed: String = "",
  val errorMessage: String? = null,
  val createdAt: Long = System.currentTimeMillis(),
) {
  val roleEnum: MessageRole get() = MessageRole.from(role)
  val statusEnum: MessageStatus get() = MessageStatus.from(status)
  val feedbackEnum: MessageFeedback get() = MessageFeedback.from(feedback)
}
