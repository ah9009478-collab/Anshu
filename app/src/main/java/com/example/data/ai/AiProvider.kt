package com.example.data.ai

import kotlinx.coroutines.flow.Flow

/**
 * Replaceable contract for every AI backend or model adapter plugged into VYROX AI.
 * Keeping UI and ViewModel bound solely to this interface lets providers be swapped
 * without rewriting chat, storage, or tool layers.
 */
interface AiProvider {
  val descriptor: AiProviderDescriptor

  fun streamChat(
    messages: List<ChatMessageInput>,
    languageMode: AiLanguageMode,
    modelOverride: String? = null,
  ): Flow<AiStreamEvent>

  suspend fun checkHealth(): HealthCheckResult
}
