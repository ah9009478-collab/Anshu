package com.example.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

@Entity(tableName = "conversations")
data class ConversationEntity(
  @PrimaryKey val id: String = UUID.randomUUID().toString(),
  val title: String,
  val languageMode: String = "AUTO",
  val providerId: String = "preview_sample",
  val createdAt: Long = System.currentTimeMillis(),
  val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(
  tableName = "messages",
  foreignKeys = [
    ForeignKey(
      entity = ConversationEntity::class,
      parentColumns = ["id"],
      childColumns = ["conversationId"],
      onDelete = ForeignKey.CASCADE,
    )
  ],
  indices = [Index("conversationId")],
)
data class MessageEntity(
  @PrimaryKey val id: String = UUID.randomUUID().toString(),
  val conversationId: String,
  val role: String, // "user" | "assistant" | "system"
  val content: String,
  val providerId: String = "",
  val providerLabel: String = "",
  val isSamplePreview: Boolean = false,
  val isError: Boolean = false,
  val timestamp: Long = System.currentTimeMillis(),
)

@Entity(tableName = "notes")
data class NoteEntity(
  @PrimaryKey val id: String = UUID.randomUUID().toString(),
  val title: String,
  val content: String,
  val category: String = "General",
  val isPinned: Boolean = false,
  val sourceConversationId: String? = null,
  val updatedAt: Long = System.currentTimeMillis(),
)

data class ConversationSummary(
  val id: String,
  val title: String,
  val languageMode: String,
  val providerId: String,
  val createdAt: Long,
  val updatedAt: Long,
  @ColumnInfo(name = "messageCount") val messageCount: Int,
)
