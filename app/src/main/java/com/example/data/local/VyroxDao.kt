package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface VyroxDao {
  @Query(
    """
    SELECT c.id, c.title, c.languageMode, c.providerId, c.createdAt, c.updatedAt,
           COUNT(m.id) AS messageCount
    FROM conversations c
    LEFT JOIN messages m ON m.conversationId = c.id
    GROUP BY c.id
    ORDER BY c.updatedAt DESC
    """
  )
  fun observeConversations(): Flow<List<ConversationSummary>>

  @Query(
    """
    SELECT c.id, c.title, c.languageMode, c.providerId, c.createdAt, c.updatedAt,
           COUNT(m.id) AS messageCount
    FROM conversations c
    LEFT JOIN messages m ON m.conversationId = c.id
    WHERE c.title LIKE '%' || :query || '%'
       OR EXISTS (
         SELECT 1 FROM messages m2
         WHERE m2.conversationId = c.id AND m2.content LIKE '%' || :query || '%'
       )
    GROUP BY c.id
    ORDER BY c.updatedAt DESC
    """
  )
  fun searchConversations(query: String): Flow<List<ConversationSummary>>

  @Query("SELECT * FROM conversations WHERE id = :id LIMIT 1")
  suspend fun getConversation(id: String): ConversationEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertConversation(conversation: ConversationEntity)

  @Query("UPDATE conversations SET title = :title, updatedAt = :updatedAt WHERE id = :id")
  suspend fun renameConversation(id: String, title: String, updatedAt: Long = System.currentTimeMillis())

  @Query("UPDATE conversations SET updatedAt = :updatedAt, providerId = :providerId WHERE id = :id")
  suspend fun touchConversation(id: String, providerId: String, updatedAt: Long = System.currentTimeMillis())

  @Query("DELETE FROM conversations WHERE id = :id")
  suspend fun deleteConversation(id: String)

  @Query("SELECT * FROM messages WHERE conversationId = :conversationId ORDER BY timestamp ASC")
  fun observeMessages(conversationId: String): Flow<List<MessageEntity>>

  @Query("SELECT * FROM messages WHERE conversationId = :conversationId ORDER BY timestamp ASC")
  suspend fun getMessagesOnce(conversationId: String): List<MessageEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertMessage(message: MessageEntity)

  @Update
  suspend fun updateMessage(message: MessageEntity)

  @Query("DELETE FROM messages WHERE id = :messageId")
  suspend fun deleteMessage(messageId: String)

  @Query("SELECT * FROM notes ORDER BY isPinned DESC, updatedAt DESC")
  fun observeNotes(): Flow<List<NoteEntity>>

  @Query(
    """
    SELECT * FROM notes
    WHERE title LIKE '%' || :query || '%' OR content LIKE '%' || :query || '%'
       OR category LIKE '%' || :query || '%'
    ORDER BY isPinned DESC, updatedAt DESC
    """
  )
  fun searchNotes(query: String): Flow<List<NoteEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertNote(note: NoteEntity)

  @Query("UPDATE notes SET isPinned = :isPinned, updatedAt = :updatedAt WHERE id = :id")
  suspend fun setNotePinned(id: String, isPinned: Boolean, updatedAt: Long = System.currentTimeMillis())

  @Query("DELETE FROM notes WHERE id = :id")
  suspend fun deleteNote(id: String)
}
