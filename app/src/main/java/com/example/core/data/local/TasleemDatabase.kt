package com.example.core.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Dao
interface ChatDao {
  @Query(
    """
    SELECT * FROM conversations
    WHERE ownerUid = :ownerUid
    ORDER BY isPinned DESC, updatedAt DESC
    """
  )
  fun observeConversationsForUser(ownerUid: String): Flow<List<ConversationEntity>>

  @Query("SELECT * FROM conversations WHERE ownerUid = :ownerUid ORDER BY isPinned DESC, updatedAt DESC")
  suspend fun getConversationsOnceForUser(ownerUid: String): List<ConversationEntity>

  @Query("UPDATE conversations SET ownerUid = :ownerUid WHERE ownerUid = ''")
  suspend fun claimLegacyConversations(ownerUid: String)

  @Query("SELECT * FROM conversations WHERE id = :conversationId LIMIT 1")
  fun observeConversation(conversationId: String): Flow<ConversationEntity?>

  @Query("SELECT * FROM conversations WHERE id = :conversationId LIMIT 1")
  suspend fun getConversationById(conversationId: String): ConversationEntity?

  @Query("SELECT * FROM chat_messages WHERE conversationId = :conversationId ORDER BY createdAt ASC")
  fun observeMessages(conversationId: String): Flow<List<ChatMessageEntity>>

  @Query("SELECT * FROM chat_messages WHERE conversationId = :conversationId ORDER BY createdAt ASC")
  suspend fun getMessagesOnce(conversationId: String): List<ChatMessageEntity>

  @Query("SELECT * FROM chat_messages WHERE conversationId = :conversationId AND status = 'QUEUED_OFFLINE' ORDER BY createdAt ASC")
  suspend fun getQueuedMessages(conversationId: String): List<ChatMessageEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertConversation(conversation: ConversationEntity)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertConversations(conversations: List<ConversationEntity>)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertMessage(message: ChatMessageEntity)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertMessages(messages: List<ChatMessageEntity>)

  @Query("UPDATE conversations SET title = :title, updatedAt = :updatedAt WHERE id = :conversationId")
  suspend fun renameConversation(conversationId: String, title: String, updatedAt: Long)

  @Query("UPDATE conversations SET isPinned = :pinned WHERE id = :conversationId")
  suspend fun setPinned(conversationId: String, pinned: Boolean)

  @Query("UPDATE conversations SET modeId = :modeId WHERE id = :conversationId")
  suspend fun updateMode(conversationId: String, modeId: String)

  @Query("UPDATE conversations SET lastMessagePreview = :preview, updatedAt = :updatedAt WHERE id = :conversationId")
  suspend fun updatePreview(conversationId: String, preview: String, updatedAt: Long)

  @Query("UPDATE chat_messages SET feedback = :feedback WHERE id = :messageId")
  suspend fun updateFeedback(messageId: String, feedback: String)

  @Query("UPDATE chat_messages SET status = :status, errorMessage = :errorMessage WHERE id = :messageId")
  suspend fun updateMessageStatus(messageId: String, status: String, errorMessage: String?)

  @Query("UPDATE chat_messages SET text = :text, status = :status, errorMessage = NULL WHERE id = :messageId")
  suspend fun updateMessageTextAndStatus(messageId: String, text: String, status: String)

  @Query("DELETE FROM chat_messages WHERE conversationId = :conversationId AND createdAt >= :fromTimestamp")
  suspend fun deleteMessagesFrom(conversationId: String, fromTimestamp: Long)

  @Query("DELETE FROM chat_messages WHERE id = :messageId")
  suspend fun deleteMessageById(messageId: String)

  @Query("DELETE FROM conversations WHERE id = :conversationId")
  suspend fun deleteConversation(conversationId: String)
}

@Database(
  entities = [ConversationEntity::class, ChatMessageEntity::class],
  version = 2,
  exportSchema = false,
)
abstract class TasleemDatabase : RoomDatabase() {
  abstract fun chatDao(): ChatDao

  companion object {
    @Volatile
    private var INSTANCE: TasleemDatabase? = null

    val MIGRATION_1_2 = object : Migration(1, 2) {
      override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE conversations ADD COLUMN ownerUid TEXT NOT NULL DEFAULT ''")
      }
    }

    fun getInstance(context: Context): TasleemDatabase {
      return INSTANCE ?: synchronized(this) {
        INSTANCE ?: Room.databaseBuilder(
          context.applicationContext,
          TasleemDatabase::class.java,
          "tasleem_ai_local.db",
        )
          .addMigrations(MIGRATION_1_2)
          .build()
          .also { INSTANCE = it }
      }
    }
  }
}
