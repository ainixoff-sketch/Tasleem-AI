package com.example.core.data

import com.example.core.data.local.ChatDao
import com.example.core.data.local.ChatMessageEntity
import com.example.core.data.local.ConversationEntity
import com.example.core.data.local.MessageFeedback
import com.example.core.data.local.MessageRole
import com.example.core.data.local.MessageStatus
import com.example.core.data.remote.CloudConversation
import com.example.core.data.remote.CloudMessage
import com.example.core.data.remote.CloudSyncRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import java.util.UUID

interface ChatRepository {
  fun observeConversations(): Flow<List<ConversationEntity>>
  fun observeConversation(conversationId: String): Flow<ConversationEntity?>
  fun observeMessages(conversationId: String): Flow<List<ChatMessageEntity>>
  suspend fun getConversation(conversationId: String): ConversationEntity?
  suspend fun getMessagesOnce(conversationId: String): List<ChatMessageEntity>
  suspend fun getQueuedMessages(conversationId: String): List<ChatMessageEntity>
  suspend fun createConversation(title: String, modeId: String): ConversationEntity
  suspend fun renameConversation(conversationId: String, title: String)
  suspend fun setPinned(conversationId: String, pinned: Boolean)
  suspend fun updateConversationMode(conversationId: String, modeId: String)
  suspend fun deleteConversation(conversationId: String)
  suspend fun addMessage(
    conversationId: String,
    role: MessageRole,
    text: String,
    status: MessageStatus = MessageStatus.SENT,
    modelUsed: String = "",
    errorMessage: String? = null,
    createdAt: Long = System.currentTimeMillis(),
  ): ChatMessageEntity
  suspend fun updateMessageStatus(messageId: String, status: MessageStatus, errorMessage: String? = null)
  suspend fun updateMessageTextAndStatus(messageId: String, text: String, status: MessageStatus)
  suspend fun updateMessageFeedback(messageId: String, feedback: MessageFeedback)
  suspend fun deleteMessagesFrom(conversationId: String, fromTimestamp: Long)
  suspend fun deleteMessage(messageId: String)

  suspend fun claimLegacyLocalChatsAndPush() {}
  suspend fun mergeRemoteConversations(remote: List<CloudConversation>) {}
  suspend fun mergeRemoteMessages(conversationId: String, remote: List<CloudMessage>) {}
  suspend fun recordAiUsage(modeId: String, modelUsed: String, promptChars: Int, responseChars: Int) {}
}

class LocalChatRepository(
  private val dao: ChatDao,
  private val ownerUid: String = "",
  private val cloudSync: CloudSyncRepository? = null,
) : ChatRepository {

  private val syncScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

  override fun observeConversations(): Flow<List<ConversationEntity>> =
    dao.observeConversationsForUser(ownerUid)

  override fun observeConversation(conversationId: String): Flow<ConversationEntity?> =
    dao.observeConversation(conversationId)

  override fun observeMessages(conversationId: String): Flow<List<ChatMessageEntity>> =
    dao.observeMessages(conversationId)

  override suspend fun getConversation(conversationId: String): ConversationEntity? =
    dao.getConversationById(conversationId)

  override suspend fun getMessagesOnce(conversationId: String): List<ChatMessageEntity> =
    dao.getMessagesOnce(conversationId)

  override suspend fun getQueuedMessages(conversationId: String): List<ChatMessageEntity> =
    dao.getQueuedMessages(conversationId)

  override suspend fun createConversation(title: String, modeId: String): ConversationEntity {
    val now = System.currentTimeMillis()
    val entity = ConversationEntity(
      id = UUID.randomUUID().toString(),
      ownerUid = ownerUid,
      title = title.trim().ifBlank { "New Conversation" }.take(80),
      modeId = modeId,
      createdAt = now,
      updatedAt = now,
    )
    dao.upsertConversation(entity)
    if (cloudSync != null && ownerUid.isNotBlank()) {
      syncScope.launch { cloudSync.createConversation(ownerUid, entity) }
    }
    return entity
  }

  override suspend fun renameConversation(conversationId: String, title: String) {
    val clean = title.trim()
    if (clean.isNotEmpty()) {
      val now = System.currentTimeMillis()
      val bounded = clean.take(80)
      dao.renameConversation(conversationId, bounded, now)
      if (cloudSync != null && ownerUid.isNotBlank()) {
        syncScope.launch {
          cloudSync.updateConversationPartial(
            userId = ownerUid,
            conversationId = conversationId,
            title = bounded,
            clientUpdatedAtMs = now,
          )
        }
      }
    }
  }

  override suspend fun setPinned(conversationId: String, pinned: Boolean) {
    dao.setPinned(conversationId, pinned)
    val now = System.currentTimeMillis()
    if (cloudSync != null && ownerUid.isNotBlank()) {
      syncScope.launch {
        cloudSync.updateConversationPartial(
          userId = ownerUid,
          conversationId = conversationId,
          pinned = pinned,
          clientUpdatedAtMs = now,
        )
      }
    }
  }

  override suspend fun updateConversationMode(conversationId: String, modeId: String) {
    dao.updateMode(conversationId, modeId)
    val now = System.currentTimeMillis()
    if (cloudSync != null && ownerUid.isNotBlank()) {
      syncScope.launch {
        cloudSync.updateConversationPartial(
          userId = ownerUid,
          conversationId = conversationId,
          modeId = modeId,
          clientUpdatedAtMs = now,
        )
      }
    }
  }

  override suspend fun deleteConversation(conversationId: String) {
    dao.deleteConversation(conversationId)
    if (cloudSync != null && ownerUid.isNotBlank()) {
      syncScope.launch { cloudSync.deleteConversation(ownerUid, conversationId) }
    }
  }

  override suspend fun addMessage(
    conversationId: String,
    role: MessageRole,
    text: String,
    status: MessageStatus,
    modelUsed: String,
    errorMessage: String?,
    createdAt: Long,
  ): ChatMessageEntity {
    val msg = ChatMessageEntity(
      id = UUID.randomUUID().toString(),
      conversationId = conversationId,
      role = role.name,
      text = text,
      status = status.name,
      feedback = MessageFeedback.NONE.name,
      modelUsed = modelUsed,
      errorMessage = errorMessage,
      createdAt = createdAt,
    )
    dao.upsertMessage(msg)
    val preview = text.replace("\n", " ").trim().take(120)
    dao.updatePreview(conversationId, preview, createdAt)

    if (cloudSync != null && ownerUid.isNotBlank()) {
      syncScope.launch {
        cloudSync.createMessage(ownerUid, msg)
        cloudSync.updateConversationPartial(
          userId = ownerUid,
          conversationId = conversationId,
          lastMessagePreview = preview,
          clientUpdatedAtMs = createdAt,
        )
      }
    }
    return msg
  }

  override suspend fun updateMessageStatus(
    messageId: String,
    status: MessageStatus,
    errorMessage: String?,
  ) {
    dao.updateMessageStatus(messageId, status.name, errorMessage)
    if (cloudSync != null && ownerUid.isNotBlank()) {
      // Lookup conversationId from message if needed via existing chats
      val convs = dao.getConversationsOnceForUser(ownerUid)
      for (conv in convs) {
        val msg = dao.getMessagesOnce(conv.id).firstOrNull { it.id == messageId }
        if (msg != null) {
          syncScope.launch {
            cloudSync.updateMessagePartial(
              userId = ownerUid,
              conversationId = conv.id,
              messageId = messageId,
              status = status.name,
              errorMessage = errorMessage,
            )
          }
          break
        }
      }
    }
  }

  override suspend fun updateMessageTextAndStatus(
    messageId: String,
    text: String,
    status: MessageStatus,
  ) {
    dao.updateMessageTextAndStatus(messageId, text, status.name)
    if (cloudSync != null && ownerUid.isNotBlank()) {
      val convs = dao.getConversationsOnceForUser(ownerUid)
      for (conv in convs) {
        val msg = dao.getMessagesOnce(conv.id).firstOrNull { it.id == messageId }
        if (msg != null) {
          syncScope.launch {
            cloudSync.updateMessagePartial(
              userId = ownerUid,
              conversationId = conv.id,
              messageId = messageId,
              text = text,
              status = status.name,
            )
          }
          break
        }
      }
    }
  }

  override suspend fun updateMessageFeedback(messageId: String, feedback: MessageFeedback) {
    dao.updateFeedback(messageId, feedback.name)
    if (cloudSync != null && ownerUid.isNotBlank()) {
      val convs = dao.getConversationsOnceForUser(ownerUid)
      for (conv in convs) {
        val msg = dao.getMessagesOnce(conv.id).firstOrNull { it.id == messageId }
        if (msg != null) {
          syncScope.launch {
            cloudSync.updateMessagePartial(
              userId = ownerUid,
              conversationId = conv.id,
              messageId = messageId,
              feedback = feedback.name,
            )
          }
          break
        }
      }
    }
  }

  override suspend fun deleteMessagesFrom(conversationId: String, fromTimestamp: Long) {
    val toDelete = dao.getMessagesOnce(conversationId).filter { it.createdAt >= fromTimestamp }
    dao.deleteMessagesFrom(conversationId, fromTimestamp)
    if (cloudSync != null && ownerUid.isNotBlank()) {
      syncScope.launch {
        toDelete.forEach { cloudSync.deleteMessage(ownerUid, conversationId, it.id) }
      }
    }
  }

  override suspend fun deleteMessage(messageId: String) {
    var parentConvId: String? = null
    if (cloudSync != null && ownerUid.isNotBlank()) {
      val convs = dao.getConversationsOnceForUser(ownerUid)
      for (conv in convs) {
        if (dao.getMessagesOnce(conv.id).any { it.id == messageId }) {
          parentConvId = conv.id
          break
        }
      }
    }
    dao.deleteMessageById(messageId)
    if (cloudSync != null && ownerUid.isNotBlank() && parentConvId != null) {
      val convId = parentConvId
      syncScope.launch { cloudSync.deleteMessage(ownerUid, convId, messageId) }
    }
  }

  override suspend fun claimLegacyLocalChatsAndPush() {
    if (ownerUid.isBlank()) return
    dao.claimLegacyConversations(ownerUid)
    if (cloudSync == null) return
    val localConversations = dao.getConversationsOnceForUser(ownerUid)
    for (conv in localConversations) {
      cloudSync.createConversation(ownerUid, conv)
      val messages = dao.getMessagesOnce(conv.id)
      for (msg in messages) {
        cloudSync.createMessage(ownerUid, msg)
      }
    }
  }

  override suspend fun mergeRemoteConversations(remote: List<CloudConversation>) {
    if (ownerUid.isBlank() || remote.isEmpty()) return
    val existingById = dao.getConversationsOnceForUser(ownerUid).associateBy { it.id }
    val merged = remote.mapNotNull { cloud ->
      val docId = cloud.id.takeIf { it.isNotBlank() } ?: return@mapNotNull null
      val local = existingById[docId]
      val cloudUpdated = cloud.clientUpdatedAtMs.takeIf { it > 0L }
        ?: cloud.updatedAt?.toDate()?.time
        ?: System.currentTimeMillis()
      val cloudCreated = cloud.createdAt?.toDate()?.time ?: cloudUpdated
      if (local != null && local.updatedAt > cloudUpdated) {
        local
      } else {
        ConversationEntity(
          id = docId,
          ownerUid = ownerUid,
          title = cloud.title.ifBlank { "Conversation" },
          modeId = cloud.modeId.ifBlank { "general" },
          isPinned = cloud.pinned,
          lastMessagePreview = cloud.lastMessagePreview,
          createdAt = local?.createdAt ?: cloudCreated,
          updatedAt = cloudUpdated,
        )
      }
    }
    if (merged.isNotEmpty()) {
      dao.upsertConversations(merged)
    }
  }

  override suspend fun mergeRemoteMessages(conversationId: String, remote: List<CloudMessage>) {
    if (ownerUid.isBlank() || remote.isEmpty()) return
    val localById = dao.getMessagesOnce(conversationId).associateBy { it.id }
    val merged = remote.mapNotNull { cloud ->
      val docId = cloud.id.takeIf { it.isNotBlank() } ?: return@mapNotNull null
      val local = localById[docId]
      // Preserve local queued offline prompts if still pending delivery.
      if (local != null && local.statusEnum == MessageStatus.QUEUED_OFFLINE) {
        local
      } else {
        ChatMessageEntity(
          id = docId,
          conversationId = conversationId,
          role = MessageRole.from(cloud.role).name,
          text = cloud.text,
          status = MessageStatus.from(cloud.status).name,
          feedback = MessageFeedback.from(cloud.feedback).name,
          modelUsed = cloud.modelUsed,
          errorMessage = cloud.errorMessage,
          createdAt = cloud.clientCreatedAtMs.takeIf { it > 0L }
            ?: cloud.createdAt?.toDate()?.time
            ?: System.currentTimeMillis(),
        )
      }
    }
    if (merged.isNotEmpty()) {
      dao.upsertMessages(merged)
    }
  }

  override suspend fun recordAiUsage(
    modeId: String,
    modelUsed: String,
    promptChars: Int,
    responseChars: Int,
  ) {
    if (cloudSync != null && ownerUid.isNotBlank()) {
      syncScope.launch {
        cloudSync.logAiUsage(
          userId = ownerUid,
          modeId = modeId,
          modelUsed = modelUsed,
          promptChars = promptChars,
          responseChars = responseChars,
        )
      }
    }
  }
}
