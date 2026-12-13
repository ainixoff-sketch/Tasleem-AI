package com.example.core.data.remote

import android.content.Context
import com.example.R
import com.example.core.auth.AuthUser
import com.example.core.data.local.ChatMessageEntity
import com.example.core.data.local.ConversationEntity
import com.example.core.memory.MemoryCategory
import com.example.core.memory.ResponseTone
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

interface CloudSyncRepository {
  fun observeUserProfile(userId: String): Flow<CloudUserProfile?>
  fun observeUsageLogs(userId: String): Flow<List<CloudUsageLog>>
  fun observeConversations(userId: String): Flow<List<CloudConversation>>
  fun observeMessages(userId: String, conversationId: String): Flow<List<CloudMessage>>

  suspend fun upsertUserProfileOnLogin(
    user: AuthUser,
    preferredLanguage: String,
    preferredTheme: String,
  ): Result<Unit>

  suspend fun syncUserPreferences(
    userId: String,
    preferredLanguage: String,
    preferredTheme: String,
  ): Result<Unit>

  suspend fun createConversation(userId: String, conversation: ConversationEntity): Result<Unit>
  suspend fun updateConversationPartial(
    userId: String,
    conversationId: String,
    title: String? = null,
    modeId: String? = null,
    pinned: Boolean? = null,
    lastMessagePreview: String? = null,
    clientUpdatedAtMs: Long,
  ): Result<Unit>

  suspend fun deleteConversation(userId: String, conversationId: String): Result<Unit>

  suspend fun createMessage(userId: String, message: ChatMessageEntity): Result<Unit>
  suspend fun updateMessagePartial(
    userId: String,
    conversationId: String,
    messageId: String,
    text: String? = null,
    status: String? = null,
    feedback: String? = null,
    modelUsed: String? = null,
    errorMessage: String? = null,
  ): Result<Unit>

  suspend fun deleteMessage(userId: String, conversationId: String, messageId: String): Result<Unit>

  suspend fun logAiUsage(
    userId: String,
    modeId: String,
    modelUsed: String,
    promptChars: Int,
    responseChars: Int,
  ): Result<Unit>

  fun observeMemories(userId: String): Flow<List<CloudMemory>>
  suspend fun saveMemory(
    userId: String,
    memoryId: String? = null,
    content: String,
    category: MemoryCategory,
    sourceModeId: String,
    pinned: Boolean = false,
    approved: Boolean = true,
  ): Result<String>
  suspend fun updateMemory(
    userId: String,
    memoryId: String,
    content: String? = null,
    category: MemoryCategory? = null,
    pinned: Boolean? = null,
    approved: Boolean? = null,
  ): Result<Unit>
  suspend fun deleteMemory(userId: String, memoryId: String): Result<Unit>

  fun observeModeInstructions(userId: String): Flow<List<CloudModeInstruction>>
  suspend fun upsertModeInstruction(
    userId: String,
    modeId: String,
    customInstruction: String,
    responseTone: ResponseTone,
  ): Result<Unit>
  suspend fun deleteModeInstruction(userId: String, modeId: String): Result<Unit>
}

class FirestoreCloudSyncRepository(
  private val db: FirebaseFirestore,
  private val auth: FirebaseAuth = Firebase.auth,
) : CloudSyncRepository {

  constructor(context: Context) : this(
    FirebaseFirestore.getInstance(
      context.applicationContext.getString(R.string.firestore_database_id)
    )
  )

  private fun requireVerifiedUserId(expectedUid: String): String {
    val activeUid = auth.currentUser?.uid
      ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    require(expectedUid.isNotBlank()) { "Expected userId must not be blank." }
    check(activeUid == expectedUid) { "Authenticated user mismatch; refusing cross-user Firestore operation." }
    return activeUid
  }

  private fun currentDayKey(): String =
    SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

  private fun sanitizeId(id: String): String {
    require(id.isNotBlank() && id.length <= 128) { "Invalid document ID." }
    return id
  }

  override fun observeUserProfile(userId: String): Flow<CloudUserProfile?> = flow {
    val uid = requireVerifiedUserId(userId)
    val docRef = db.collection("users").document(uid)
    emitAll(
      docRef.snapshots()
        .map { snapshot ->
          if (snapshot.exists()) {
            snapshot.toObject(CloudUserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          } else {
            null
          }
        }
        .catch { error ->
          handleStreamError(error, OperationType.GET, docRef.path, uid)
        }
    )
  }

  override fun observeUsageLogs(userId: String): Flow<List<CloudUsageLog>> = flow {
    val uid = requireVerifiedUserId(userId)
    val path = "users/$uid/usage_logs"
    emitAll(
      db.collection("users").document(uid).collection("usage_logs")
        .orderBy("createdAt", Query.Direction.DESCENDING)
        .limit(30)
        .snapshots()
        .map { snapshot ->
          snapshot.toObjects(CloudUsageLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }
        .catch { error ->
          handleStreamError(error, OperationType.LIST, path, uid)
        }
    )
  }

  override fun observeConversations(userId: String): Flow<List<CloudConversation>> = flow {
    val uid = requireVerifiedUserId(userId)
    val path = "users/$uid/conversations"
    emitAll(
      db.collection("users").document(uid).collection("conversations")
        .orderBy("clientUpdatedAtMs", Query.Direction.DESCENDING)
        .limit(100)
        .snapshots()
        .map { snapshot ->
          snapshot.toObjects(CloudConversation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }
        .catch { error ->
          handleStreamError(error, OperationType.LIST, path, uid)
        }
    )
  }

  override fun observeMessages(userId: String, conversationId: String): Flow<List<CloudMessage>> = flow {
    val uid = requireVerifiedUserId(userId)
    val convId = sanitizeId(conversationId)
    val path = "users/$uid/conversations/$convId/messages"
    emitAll(
      db.collection("users").document(uid)
        .collection("conversations").document(convId)
        .collection("messages")
        .orderBy("clientCreatedAtMs", Query.Direction.ASCENDING)
        .snapshots()
        .map { snapshot ->
          snapshot.toObjects(CloudMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }
        .catch { error ->
          handleStreamError(error, OperationType.LIST, path, uid)
        }
    )
  }

  override fun observeMemories(userId: String): Flow<List<CloudMemory>> = flow {
    val uid = requireVerifiedUserId(userId)
    val path = "users/$uid/memories"
    emitAll(
      db.collection("users").document(uid).collection("memories")
        .orderBy("clientUpdatedAtMs", Query.Direction.DESCENDING)
        .limit(100)
        .snapshots()
        .map { snapshot ->
          snapshot.toObjects(CloudMemory::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }
        .catch { error ->
          handleStreamError(error, OperationType.LIST, path, uid)
        }
    )
  }

  override fun observeModeInstructions(userId: String): Flow<List<CloudModeInstruction>> = flow {
    val uid = requireVerifiedUserId(userId)
    val path = "users/$uid/mode_instructions"
    emitAll(
      db.collection("users").document(uid).collection("mode_instructions")
        .limit(30)
        .snapshots()
        .map { snapshot ->
          snapshot.toObjects(CloudModeInstruction::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }
        .catch { error ->
          handleStreamError(error, OperationType.LIST, path, uid)
        }
    )
  }

  private fun handleStreamError(
    error: Throwable,
    operationType: OperationType,
    path: String,
    uid: String,
  ): Nothing {
    val firestoreError = generateSequence(error) { it.cause }
      .filterIsInstance<FirebaseFirestoreException>()
      .firstOrNull()
    if (firestoreError == null && error is CancellationException) throw error
    val exceptionToLog = firestoreError ?: (error as? Exception)
    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
      handleFirestoreError(exceptionToLog, operationType, path)
    }
    throw (firestoreError ?: error)
  }

  override suspend fun upsertUserProfileOnLogin(
    user: AuthUser,
    preferredLanguage: String,
    preferredTheme: String,
  ): Result<Unit> {
    var docPath = "users/${user.uid}"
    return try {
      val uid = requireVerifiedUserId(user.uid)
      val docRef = db.collection("users").document(uid)
      docPath = docRef.path
      val snapshot = docRef.get().await()
      val safeName = user.displayName.trim().ifBlank { "Tasleem User" }.take(100)
      val safeLang = preferredLanguage.trim().ifBlank { "en" }.take(12)
      val safeTheme = if (preferredTheme in setOf("DARK", "LIGHT", "SYSTEM")) preferredTheme else "DARK"
      val today = currentDayKey()

      if (!snapshot.exists()) {
        val createPayload = buildMap<String, Any> {
          put("userId", uid)
          put("displayName", safeName)
          user.email?.trim()?.takeIf { it.isNotEmpty() }?.let { put("email", it.take(200)) }
          user.photoUrl?.trim()?.takeIf { it.isNotEmpty() }?.let { put("photoUrl", it.take(1000)) }
          put("preferredLanguage", safeLang)
          put("preferredTheme", safeTheme)
          put("dailyRequestCount", 0L)
          put("lastQuotaDate", today)
          put("totalTokensEstimate", 0L)
          put("createdAt", FieldValue.serverTimestamp())
          put("updatedAt", FieldValue.serverTimestamp())
        }
        docRef.set(createPayload).await()
      } else {
        val existingDate = snapshot.getString("lastQuotaDate") ?: today
        val updatePayload = buildMap<String, Any> {
          put("displayName", safeName)
          user.email?.trim()?.takeIf { it.isNotEmpty() }?.let { put("email", it.take(200)) }
          user.photoUrl?.trim()?.takeIf { it.isNotEmpty() }?.let { put("photoUrl", it.take(1000)) }
          put("preferredLanguage", safeLang)
          put("preferredTheme", safeTheme)
          if (existingDate != today) {
            put("dailyRequestCount", 0L)
            put("lastQuotaDate", today)
          }
          put("updatedAt", FieldValue.serverTimestamp())
        }
        docRef.update(updatePayload).await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, docPath)
      Result.failure(e)
    }
  }

  override suspend fun syncUserPreferences(
    userId: String,
    preferredLanguage: String,
    preferredTheme: String,
  ): Result<Unit> {
    var docPath = "users/$userId"
    return try {
      val uid = requireVerifiedUserId(userId)
      val docRef = db.collection("users").document(uid)
      docPath = docRef.path
      val safeLang = preferredLanguage.trim().ifBlank { "en" }.take(12)
      val safeTheme = if (preferredTheme in setOf("DARK", "LIGHT", "SYSTEM")) preferredTheme else "DARK"
      val snapshot = docRef.get().await()
      if (!snapshot.exists()) {
        return Result.success(Unit)
      }
      docRef.update(
        mapOf(
          "preferredLanguage" to safeLang,
          "preferredTheme" to safeTheme,
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      ).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docPath)
      Result.failure(e)
    }
  }

  override suspend fun createConversation(
    userId: String,
    conversation: ConversationEntity,
  ): Result<Unit> {
    var docPath = "users/$userId/conversations/${conversation.id}"
    return try {
      val uid = requireVerifiedUserId(userId)
      val convId = sanitizeId(conversation.id)
      val docRef = db.collection("users").document(uid).collection("conversations").document(convId)
      docPath = docRef.path
      val snapshot = docRef.get().await()
      val safeTitle = conversation.title.trim().ifBlank { "New Conversation" }.take(120)
      val safeMode = conversation.modeId.trim().ifBlank { "general" }.take(40)
      val safePreview = conversation.lastMessagePreview.take(200)

      if (!snapshot.exists()) {
        docRef.set(
          mapOf(
            "userId" to uid,
            "title" to safeTitle,
            "modeId" to safeMode,
            "pinned" to conversation.isPinned,
            "lastMessagePreview" to safePreview,
            "clientUpdatedAtMs" to conversation.updatedAt.coerceAtLeast(0L),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        ).await()
      } else {
        docRef.update(
          mapOf(
            "title" to safeTitle,
            "modeId" to safeMode,
            "pinned" to conversation.isPinned,
            "lastMessagePreview" to safePreview,
            "clientUpdatedAtMs" to conversation.updatedAt.coerceAtLeast(0L),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        ).await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, docPath)
      Result.failure(e)
    }
  }

  override suspend fun updateConversationPartial(
    userId: String,
    conversationId: String,
    title: String?,
    modeId: String?,
    pinned: Boolean?,
    lastMessagePreview: String?,
    clientUpdatedAtMs: Long,
  ): Result<Unit> {
    var docPath = "users/$userId/conversations/$conversationId"
    return try {
      val uid = requireVerifiedUserId(userId)
      val convId = sanitizeId(conversationId)
      val docRef = db.collection("users").document(uid).collection("conversations").document(convId)
      docPath = docRef.path
      val updates = buildMap<String, Any> {
        title?.trim()?.takeIf { it.isNotEmpty() }?.let { put("title", it.take(120)) }
        modeId?.trim()?.takeIf { it.isNotEmpty() }?.let { put("modeId", it.take(40)) }
        pinned?.let { put("pinned", it) }
        lastMessagePreview?.let { put("lastMessagePreview", it.take(200)) }
        put("clientUpdatedAtMs", clientUpdatedAtMs.coerceAtLeast(0L))
        put("updatedAt", FieldValue.serverTimestamp())
      }
      docRef.update(updates).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docPath)
      Result.failure(e)
    }
  }

  override suspend fun deleteConversation(userId: String, conversationId: String): Result<Unit> {
    var docPath = "users/$userId/conversations/$conversationId"
    return try {
      val uid = requireVerifiedUserId(userId)
      val convId = sanitizeId(conversationId)
      val convRef = db.collection("users").document(uid).collection("conversations").document(convId)
      docPath = convRef.path
      // Delete nested messages first so no orphaned message documents remain.
      val messagesSnap = convRef.collection("messages").get().await()
      for (doc in messagesSnap.documents) {
        doc.reference.delete().await()
      }
      convRef.delete().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, docPath)
      Result.failure(e)
    }
  }

  override suspend fun createMessage(userId: String, message: ChatMessageEntity): Result<Unit> {
    var docPath = "users/$userId/conversations/${message.conversationId}/messages/${message.id}"
    return try {
      val uid = requireVerifiedUserId(userId)
      val convId = sanitizeId(message.conversationId)
      val msgId = sanitizeId(message.id)
      val docRef = db.collection("users").document(uid)
        .collection("conversations").document(convId)
        .collection("messages").document(msgId)
      docPath = docRef.path

      val safeText = message.text.ifBlank { "(empty)" }.take(100_000)
      val safeRole = if (message.role in setOf("USER", "MODEL")) message.role else "USER"
      val safeStatus = if (message.status in setOf("SENT", "QUEUED_OFFLINE", "STOPPED_PARTIAL", "FAILED")) {
        message.status
      } else {
        "SENT"
      }
      val safeFeedback = if (message.feedback in setOf("NONE", "UP", "DOWN")) message.feedback else "NONE"
      val safeModel = message.modelUsed.take(80)

      val snapshot = docRef.get().await()
      if (!snapshot.exists()) {
        val payload = buildMap<String, Any> {
          put("userId", uid)
          put("conversationId", convId)
          put("role", safeRole)
          put("text", safeText)
          put("status", safeStatus)
          put("feedback", safeFeedback)
          put("modelUsed", safeModel)
          message.errorMessage?.takeIf { it.isNotBlank() }?.let { put("errorMessage", it.take(500)) }
          put("clientCreatedAtMs", message.createdAt.coerceAtLeast(0L))
          put("createdAt", FieldValue.serverTimestamp())
          put("updatedAt", FieldValue.serverTimestamp())
        }
        docRef.set(payload).await()
      } else {
        val updates = buildMap<String, Any> {
          put("text", safeText)
          put("status", safeStatus)
          put("feedback", safeFeedback)
          put("modelUsed", safeModel)
          message.errorMessage?.takeIf { it.isNotBlank() }?.let { put("errorMessage", it.take(500)) }
          put("updatedAt", FieldValue.serverTimestamp())
        }
        docRef.update(updates).await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, docPath)
      Result.failure(e)
    }
  }

  override suspend fun updateMessagePartial(
    userId: String,
    conversationId: String,
    messageId: String,
    text: String?,
    status: String?,
    feedback: String?,
    modelUsed: String?,
    errorMessage: String?,
  ): Result<Unit> {
    var docPath = "users/$userId/conversations/$conversationId/messages/$messageId"
    return try {
      val uid = requireVerifiedUserId(userId)
      val convId = sanitizeId(conversationId)
      val msgId = sanitizeId(messageId)
      val docRef = db.collection("users").document(uid)
        .collection("conversations").document(convId)
        .collection("messages").document(msgId)
      docPath = docRef.path

      val updates = buildMap<String, Any> {
        text?.let { put("text", it.ifBlank { "(empty)" }.take(100_000)) }
        status?.let {
          if (it in setOf("SENT", "QUEUED_OFFLINE", "STOPPED_PARTIAL", "FAILED")) put("status", it)
        }
        feedback?.let {
          if (it in setOf("NONE", "UP", "DOWN")) put("feedback", it)
        }
        modelUsed?.let { put("modelUsed", it.take(80)) }
        errorMessage?.takeIf { it.isNotBlank() }?.let { put("errorMessage", it.take(500)) }
        put("updatedAt", FieldValue.serverTimestamp())
      }
      docRef.update(updates).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docPath)
      Result.failure(e)
    }
  }

  override suspend fun deleteMessage(
    userId: String,
    conversationId: String,
    messageId: String,
  ): Result<Unit> {
    var docPath = "users/$userId/conversations/$conversationId/messages/$messageId"
    return try {
      val uid = requireVerifiedUserId(userId)
      val convId = sanitizeId(conversationId)
      val msgId = sanitizeId(messageId)
      val docRef = db.collection("users").document(uid)
        .collection("conversations").document(convId)
        .collection("messages").document(msgId)
      docPath = docRef.path
      docRef.delete().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, docPath)
      Result.failure(e)
    }
  }

  override suspend fun logAiUsage(
    userId: String,
    modeId: String,
    modelUsed: String,
    promptChars: Int,
    responseChars: Int,
  ): Result<Unit> {
    var docPath = "users/$userId/usage_logs"
    return try {
      val uid = requireVerifiedUserId(userId)
      val today = currentDayKey()
      val safePrompt = promptChars.coerceIn(0, 500_000).toLong()
      val safeResponse = responseChars.coerceIn(0, 500_000).toLong()
      val estimatedTokens = ((safePrompt + safeResponse + 3L) / 4L).coerceIn(1L, 500_000L)
      val logId = UUID.randomUUID().toString()
      val logRef = db.collection("users").document(uid).collection("usage_logs").document(logId)
      docPath = logRef.path

      logRef.set(
        mapOf(
          "userId" to uid,
          "modeId" to modeId.ifBlank { "general" }.take(40),
          "modelUsed" to modelUsed.ifBlank { "gemini" }.take(80),
          "promptChars" to safePrompt,
          "responseChars" to safeResponse,
          "estimatedTokens" to estimatedTokens,
          "dayKey" to today,
          "createdAt" to FieldValue.serverTimestamp(),
        )
      ).await()

      val userRef = db.collection("users").document(uid)
      val userSnap = userRef.get().await()
      if (userSnap.exists()) {
        val lastDate = userSnap.getString("lastQuotaDate") ?: ""
        val userUpdates = if (lastDate == today) {
          mapOf(
            "dailyRequestCount" to FieldValue.increment(1L),
            "totalTokensEstimate" to FieldValue.increment(estimatedTokens),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        } else {
          mapOf(
            "dailyRequestCount" to 1L,
            "lastQuotaDate" to today,
            "totalTokensEstimate" to FieldValue.increment(estimatedTokens),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        }
        userRef.update(userUpdates).await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, docPath)
      Result.failure(e)
    }
  }

  override suspend fun saveMemory(
    userId: String,
    memoryId: String?,
    content: String,
    category: MemoryCategory,
    sourceModeId: String,
    pinned: Boolean,
    approved: Boolean,
  ): Result<String> {
    val targetId = memoryId?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString()
    var docPath = "users/$userId/memories/$targetId"
    return try {
      val uid = requireVerifiedUserId(userId)
      val id = sanitizeId(targetId)
      val docRef = db.collection("users").document(uid).collection("memories").document(id)
      docPath = docRef.path
      val safeContent = content.trim().ifBlank { throw IllegalArgumentException("Memory cannot be blank.") }.take(500)
      val safeMode = sourceModeId.trim().ifBlank { "general" }.take(40)
      val nowMs = System.currentTimeMillis()
      val snapshot = docRef.get().await()

      if (!snapshot.exists()) {
        docRef.set(
          mapOf(
            "userId" to uid,
            "content" to safeContent,
            "category" to category.name,
            "sourceModeId" to safeMode,
            "pinned" to pinned,
            "approved" to approved,
            "clientUpdatedAtMs" to nowMs,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        ).await()
      } else {
        docRef.update(
          mapOf(
            "content" to safeContent,
            "category" to category.name,
            "sourceModeId" to safeMode,
            "pinned" to pinned,
            "approved" to approved,
            "clientUpdatedAtMs" to nowMs,
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        ).await()
      }
      Result.success(id)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, docPath)
      Result.failure(e)
    }
  }

  override suspend fun updateMemory(
    userId: String,
    memoryId: String,
    content: String?,
    category: MemoryCategory?,
    pinned: Boolean?,
    approved: Boolean?,
  ): Result<Unit> {
    var docPath = "users/$userId/memories/$memoryId"
    return try {
      val uid = requireVerifiedUserId(userId)
      val id = sanitizeId(memoryId)
      val docRef = db.collection("users").document(uid).collection("memories").document(id)
      docPath = docRef.path
      val updates = buildMap<String, Any> {
        content?.trim()?.takeIf { it.isNotEmpty() }?.let { put("content", it.take(500)) }
        category?.let { put("category", it.name) }
        pinned?.let { put("pinned", it) }
        approved?.let { put("approved", it) }
        put("clientUpdatedAtMs", System.currentTimeMillis())
        put("updatedAt", FieldValue.serverTimestamp())
      }
      docRef.update(updates).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docPath)
      Result.failure(e)
    }
  }

  override suspend fun deleteMemory(userId: String, memoryId: String): Result<Unit> {
    var docPath = "users/$userId/memories/$memoryId"
    return try {
      val uid = requireVerifiedUserId(userId)
      val id = sanitizeId(memoryId)
      val docRef = db.collection("users").document(uid).collection("memories").document(id)
      docPath = docRef.path
      docRef.delete().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, docPath)
      Result.failure(e)
    }
  }

  override suspend fun upsertModeInstruction(
    userId: String,
    modeId: String,
    customInstruction: String,
    responseTone: ResponseTone,
  ): Result<Unit> {
    var docPath = "users/$userId/mode_instructions/$modeId"
    return try {
      val uid = requireVerifiedUserId(userId)
      val safeModeId = sanitizeId(modeId.trim().take(40))
      val docRef = db.collection("users").document(uid).collection("mode_instructions").document(safeModeId)
      docPath = docRef.path
      val safeInstruction = customInstruction.trim().take(600)
      val nowMs = System.currentTimeMillis()
      val snapshot = docRef.get().await()

      if (!snapshot.exists()) {
        docRef.set(
          mapOf(
            "userId" to uid,
            "modeId" to safeModeId,
            "customInstruction" to safeInstruction,
            "responseTone" to responseTone.name,
            "clientUpdatedAtMs" to nowMs,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        ).await()
      } else {
        docRef.update(
          mapOf(
            "customInstruction" to safeInstruction,
            "responseTone" to responseTone.name,
            "clientUpdatedAtMs" to nowMs,
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        ).await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, docPath)
      Result.failure(e)
    }
  }

  override suspend fun deleteModeInstruction(userId: String, modeId: String): Result<Unit> {
    var docPath = "users/$userId/mode_instructions/$modeId"
    return try {
      val uid = requireVerifiedUserId(userId)
      val safeModeId = sanitizeId(modeId.trim().take(40))
      val docRef = db.collection("users").document(uid).collection("mode_instructions").document(safeModeId)
      docPath = docRef.path
      docRef.delete().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, docPath)
      Result.failure(e)
    }
  }
}
