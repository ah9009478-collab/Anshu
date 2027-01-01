package com.example.data.local

import android.content.Context
import kotlinx.coroutines.flow.Flow

class VyroxPreferences(context: Context) {
  private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

  var selectedProviderId: String
    get() = prefs.getString(KEY_PROVIDER_ID, DEFAULT_PROVIDER_ID) ?: DEFAULT_PROVIDER_ID
    set(value) { prefs.edit().putString(KEY_PROVIDER_ID, value).apply() }

  var backendBaseUrl: String
    get() = prefs.getString(KEY_BACKEND_URL, "") ?: ""
    set(value) { prefs.edit().putString(KEY_BACKEND_URL, value.trim()).apply() }

  var languageMode: String
    get() = prefs.getString(KEY_LANGUAGE_MODE, "AUTO") ?: "AUTO"
    set(value) { prefs.edit().putString(KEY_LANGUAGE_MODE, value).apply() }

  var selectedModelName: String
    get() = prefs.getString(KEY_MODEL_NAME, "auto") ?: "auto"
    set(value) { prefs.edit().putString(KEY_MODEL_NAME, value.trim().ifBlank { "auto" }).apply() }

  // Optional gateway token matching VYROX_APP_TOKEN on the server (NOT an AI provider API key).
  var backendAppToken: String
    get() = prefs.getString(KEY_BACKEND_TOKEN, "") ?: ""
    set(value) { prefs.edit().putString(KEY_BACKEND_TOKEN, value.trim()).apply() }

  companion object {
    private const val PREFS_NAME = "vyrox_ai_prefs"
    private const val KEY_PROVIDER_ID = "selected_provider_id"
    private const val KEY_BACKEND_URL = "backend_base_url"
    private const val KEY_LANGUAGE_MODE = "language_mode"
    private const val KEY_MODEL_NAME = "selected_model_name"
    private const val KEY_BACKEND_TOKEN = "backend_app_token"
    const val DEFAULT_PROVIDER_ID = "preview_sample"
  }
}

class LocalRepository(private val dao: VyroxDao) {
  fun observeConversations(query: String = ""): Flow<List<ConversationSummary>> {
    return if (query.isBlank()) dao.observeConversations() else dao.searchConversations(query.trim())
  }

  fun observeMessages(conversationId: String): Flow<List<MessageEntity>> {
    return dao.observeMessages(conversationId)
  }

  suspend fun getMessagesOnce(conversationId: String): List<MessageEntity> {
    return dao.getMessagesOnce(conversationId)
  }

  suspend fun createConversation(
    title: String,
    languageMode: String,
    providerId: String,
  ): ConversationEntity {
    val entity = ConversationEntity(
      title = title.trim().ifBlank { "New Conversation" }.take(64),
      languageMode = languageMode,
      providerId = providerId,
    )
    dao.insertConversation(entity)
    return entity
  }

  suspend fun ensureConversationExists(
    id: String,
    title: String,
    languageMode: String,
    providerId: String,
  ): ConversationEntity {
    val existing = dao.getConversation(id)
    if (existing != null) return existing
    val created = ConversationEntity(
      id = id,
      title = title.trim().ifBlank { "New Conversation" }.take(64),
      languageMode = languageMode,
      providerId = providerId,
    )
    dao.insertConversation(created)
    return created
  }

  suspend fun renameConversation(id: String, title: String) {
    val clean = title.trim()
    if (clean.isNotEmpty()) {
      dao.renameConversation(id, clean.take(64))
    }
  }

  suspend fun touchConversation(id: String, providerId: String) {
    dao.touchConversation(id, providerId)
  }

  suspend fun deleteConversation(id: String) {
    dao.deleteConversation(id)
  }

  suspend fun insertMessage(message: MessageEntity) {
    dao.insertMessage(message)
  }

  suspend fun updateMessage(message: MessageEntity) {
    dao.updateMessage(message)
  }

  suspend fun deleteMessage(messageId: String) {
    dao.deleteMessage(messageId)
  }

  fun observeNotes(query: String = ""): Flow<List<NoteEntity>> {
    return if (query.isBlank()) dao.observeNotes() else dao.searchNotes(query.trim())
  }

  suspend fun saveNote(note: NoteEntity) {
    dao.upsertNote(note.copy(updatedAt = System.currentTimeMillis()))
  }

  suspend fun togglePinNote(note: NoteEntity) {
    dao.setNotePinned(note.id, !note.isPinned)
  }

  suspend fun deleteNote(id: String) {
    dao.deleteNote(id)
  }
}
