package com.example.data.ai

import com.example.data.local.VyroxPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/**
 * Single repository coordinating all replaceable AI providers, connectivity guards,
 * and backend health diagnostics.
 */
class AiRepository(
  private val preferences: VyroxPreferences,
  private val isOnlineProvider: () -> Boolean,
) {
  private val previewProvider = PreviewSampleProvider()
  private val backendProvider = VyroxBackendProvider(
    baseUrlProvider = { preferences.backendBaseUrl },
    appTokenProvider = { preferences.backendAppToken },
  )
  private val firebaseSlotProvider = FirebaseAiLogicSlotProvider()
  private val foundationModelProvider = VyroxFoundationModelProvider()

  fun clearBackendHealthCache() {
    backendProvider.clearHealthCache()
  }

  fun getProviders(): List<AiProvider> = listOf(
    previewProvider,
    backendProvider,
    firebaseSlotProvider,
    foundationModelProvider,
  )

  fun getActiveProvider(): AiProvider {
    val selected = preferences.selectedProviderId
    return getProviders().firstOrNull { it.descriptor.id == selected } ?: previewProvider
  }

  fun getProviderById(id: String): AiProvider? = getProviders().firstOrNull { it.descriptor.id == id }

  fun getVyroxTransformerConfig(): VyroxTransformerConfig = foundationModelProvider.config

  fun streamChat(
    messages: List<ChatMessageInput>,
    languageMode: AiLanguageMode,
    providerIdOverride: String? = null,
    modelOverride: String? = null,
  ): Flow<AiStreamEvent> {
    val provider = providerIdOverride?.let { getProviderById(it) } ?: getActiveProvider()
    if (provider.descriptor.requiresInternet && !isOnlineProvider()) {
      return flow {
        emit(
          AiStreamEvent.Error(
            message = "You are offline. Saved conversations and notes remain accessible, but cloud AI (${provider.descriptor.shortName}) requires an active internet connection.",
            isConfigurationError = false,
          )
        )
      }
    }
    return provider.streamChat(messages, languageMode, modelOverride ?: preferences.selectedModelName)
  }

  suspend fun checkProviderHealth(providerId: String): HealthCheckResult {
    val provider = getProviderById(providerId) ?: getActiveProvider()
    if (provider.descriptor.requiresInternet && !isOnlineProvider()) {
      return HealthCheckResult(
        isReachable = false,
        endpoint = if (provider.descriptor.id == VyroxBackendProvider.PROVIDER_ID) {
          preferences.backendBaseUrl.ifBlank { "Not configured" }
        } else {
          provider.descriptor.modelId
        },
        message = "Device is offline. Cannot reach cloud endpoint.",
      )
    }
    return provider.checkHealth()
  }
}
