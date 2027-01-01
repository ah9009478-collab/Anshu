package com.example.data.ai

enum class AiLanguageMode(val code: String, val label: String, val nativeHint: String) {
  AUTO("AUTO", "Auto", "EN · हि · Hinglish"),
  ENGLISH("ENGLISH", "English", "English"),
  HINDI("HINDI", "हिंदी", "Devanagari Hindi"),
  HINGLISH("HINGLISH", "Hinglish", "Hindi + English");

  companion object {
    fun fromCode(code: String): AiLanguageMode {
      return entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: AUTO
    }
  }
}

enum class ProviderStatus(val label: String) {
  PREVIEW_ONLY("Preview Only"),
  CONNECTED("Connected"),
  NEEDS_CONFIGURATION("Needs Configuration"),
  NOT_TRAINED("Not Trained Yet"),
  OFFLINE("Offline"),
}

enum class ProviderCapability(val label: String) {
  STREAMING("Streaming"),
  MARKDOWN_CODE("Markdown & Code"),
  MULTILINGUAL("EN / HI / Hinglish"),
  SERVER_SIDE_KEYS("Server-Side Keys"),
  LOCAL_OFFLINE("Offline Access"),
  FUTURE_WEIGHTS("Custom Weights"),
}

data class AiProviderDescriptor(
  val id: String,
  val name: String,
  val shortName: String,
  val modelId: String,
  val description: String,
  val status: ProviderStatus,
  val statusDetail: String,
  val requiresInternet: Boolean,
  val requiresBackendUrl: Boolean = false,
  val isSamplePreview: Boolean = false,
  val capabilities: List<ProviderCapability>,
  val requiredEnvVars: List<String> = emptyList(),
)

data class ChatMessageInput(
  val role: String,
  val content: String,
)

sealed interface AiStreamEvent {
  data object Started : AiStreamEvent
  data class Delta(val text: String) : AiStreamEvent
  data class Completed(
    val fullText: String,
    val providerId: String,
    val providerLabel: String,
    val isSamplePreview: Boolean,
  ) : AiStreamEvent

  data class Error(val message: String, val isConfigurationError: Boolean = false) : AiStreamEvent
}

data class HealthCheckResult(
  val isReachable: Boolean,
  val endpoint: String,
  val statusCode: Int? = null,
  val latencyMs: Long? = null,
  val serverVersion: String? = null,
  val activeBackendProvider: String? = null,
  val activeBackendModel: String? = null,
  val providerConfigured: Boolean? = null,
  val authRequired: Boolean? = null,
  val message: String,
  val checkedAtMs: Long = System.currentTimeMillis(),
)
