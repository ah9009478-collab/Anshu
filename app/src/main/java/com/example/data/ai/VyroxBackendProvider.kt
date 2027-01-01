package com.example.data.ai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.concurrent.TimeUnit

/**
 * Production-ready HTTP / SSE client adapter for the user-deployed VYROX backend server.
 * Security contract:
 * - Zero AI provider API keys are ever stored in Android code or sent from the client.
 * - No backend URL is invented or hardcoded; the user supplies their deployed URL in Models & Backend.
 * - Never claims CONNECTED until a real /api/v1/health call confirms providerConfigured == true.
 */
class VyroxBackendProvider(
  private val baseUrlProvider: () -> String,
  private val appTokenProvider: () -> String = { "" },
  private val client: OkHttpClient = OkHttpClient.Builder()
    .connectTimeout(15, TimeUnit.SECONDS)
    .readTimeout(60, TimeUnit.SECONDS)
    .writeTimeout(20, TimeUnit.SECONDS)
    .build(),
) : AiProvider {

  @Volatile
  private var lastHealth: HealthCheckResult? = null

  fun clearHealthCache() {
    lastHealth = null
  }

  override val descriptor: AiProviderDescriptor
    get() {
      val baseUrl = normalizedBaseUrl()
      val health = lastHealth?.takeIf { baseUrl != null && it.endpoint == "$baseUrl/api/v1/health" }
      val (status, detail, modelId) = when {
        baseUrl == null -> Triple(
          ProviderStatus.NEEDS_CONFIGURATION,
          "No backend URL configured yet",
          "unconfigured",
        )
        health == null -> Triple(
          ProviderStatus.NEEDS_CONFIGURATION,
          "URL saved — tap Check /health to verify",
          "unverified",
        )
        !health.isReachable -> Triple(
          ProviderStatus.NEEDS_CONFIGURATION,
          "Unreachable — verify URL and server status",
          "unreachable",
        )
        health.providerConfigured == false -> Triple(
          ProviderStatus.NEEDS_CONFIGURATION,
          "Server reachable, but AI key is missing in server env",
          health.activeBackendProvider ?: "server-missing-key",
        )
        else -> Triple(
          ProviderStatus.CONNECTED,
          "Verified · ${health.activeBackendProvider ?: "backend"} ready",
          health.activeBackendModel ?: health.activeBackendProvider ?: "server-selected",
        )
      }

      return AiProviderDescriptor(
        id = PROVIDER_ID,
        name = "VYROX Secure Backend API",
        shortName = "Backend API",
        modelId = modelId,
        description = "Routes chat securely through your server-side API (SSE streaming + JSON fallback). Supports OpenAI-compatible free tiers (Groq/OpenRouter), Gemini REST, and future VYROX-FM — all keys stay on the server.",
        status = status,
        statusDetail = detail,
        requiresInternet = true,
        requiresBackendUrl = true,
        isSamplePreview = false,
        capabilities = listOf(
          ProviderCapability.STREAMING,
          ProviderCapability.MARKDOWN_CODE,
          ProviderCapability.MULTILINGUAL,
          ProviderCapability.SERVER_SIDE_KEYS,
        ),
        requiredEnvVars = listOf(
          "VYROX_ACTIVE_PROVIDER",
          "PROVIDER_BASE_URL / PROVIDER_API_KEY / PROVIDER_MODEL",
          "or GEMINI_API_KEY / GEMINI_MODEL (server only)",
          "VYROX_APP_TOKEN (optional gateway token)",
        ),
      )
    }

  private fun normalizedBaseUrl(): String? {
    val raw = baseUrlProvider().trim().trimEnd('/')
    if (raw.isEmpty()) return null
    if (!raw.startsWith("https://") && !raw.startsWith("http://")) return null
    return raw
  }

  private fun Request.Builder.applyAppToken(): Request.Builder {
    val token = appTokenProvider().trim()
    if (token.isNotEmpty()) {
      header("X-Vyrox-Token", token)
    }
    return this
  }

  override fun streamChat(
    messages: List<ChatMessageInput>,
    languageMode: AiLanguageMode,
    modelOverride: String?,
  ): Flow<AiStreamEvent> = flow {
    val baseUrl = normalizedBaseUrl()
    if (baseUrl == null) {
      emit(
        AiStreamEvent.Error(
          message = "No backend URL configured. Open Models & Backend and enter your deployed HTTPS server URL (see /backend/README.md for free hosting steps).",
          isConfigurationError = true,
        )
      )
      return@flow
    }

    emit(AiStreamEvent.Started)

    val payload = JSONObject().apply {
      put("languageMode", languageMode.code)
      if (!modelOverride.isNullOrBlank() && modelOverride != "auto") {
        put("model", modelOverride)
      }
      put(
        "messages",
        JSONArray().apply {
          messages.forEach { msg ->
            put(
              JSONObject().apply {
                put("role", msg.role)
                put("content", msg.content)
              }
            )
          }
        },
      )
    }.toString()

    val mediaType = "application/json; charset=utf-8".toMediaType()
    val streamRequest = Request.Builder()
      .url("$baseUrl/api/v1/chat/stream")
      .header("Accept", "text/event-stream")
      .applyAppToken()
      .post(payload.toRequestBody(mediaType))
      .build()

    val accumulated = StringBuilder()
    var shouldFallbackUnary = false

    try {
      client.newCall(streamRequest).execute().use { response ->
        if (response.code == 404 || response.code == 405) {
          shouldFallbackUnary = true
        } else if (!response.isSuccessful) {
          val errBody = extractErrorMessage(response.body?.string().orEmpty())
          emit(
            AiStreamEvent.Error(
              message = "Backend returned HTTP ${response.code}${if (errBody.isNotBlank()) ": $errBody" else ""}",
              isConfigurationError = response.code == 401 || response.code == 503,
            )
          )
          return@flow
        } else {
          val body = response.body ?: run {
            emit(AiStreamEvent.Error("Backend returned an empty streaming response."))
            return@flow
          }
          BufferedReader(InputStreamReader(body.byteStream(), Charsets.UTF_8)).use { reader ->
            while (true) {
              currentCoroutineContext().ensureActive()
              val line = reader.readLine() ?: break
              if (!line.startsWith("data:")) continue
              val data = line.removePrefix("data:").trim()
              if (data == "[DONE]" || data.isEmpty()) continue
              val parsed = runCatching { JSONObject(data) }.getOrNull()
              if (parsed != null) {
                val errMsg = parsed.optString("error")
                if (errMsg.isNotBlank()) {
                  emit(
                    AiStreamEvent.Error(
                      message = errMsg,
                      isConfigurationError = errMsg.contains("not configured", ignoreCase = true),
                    )
                  )
                  return@flow
                }
                val delta = parsed.optString("delta").ifEmpty { parsed.optString("text") }
                if (delta.isNotEmpty()) {
                  accumulated.append(delta)
                  emit(AiStreamEvent.Delta(delta))
                }
              } else {
                accumulated.append(data)
                emit(AiStreamEvent.Delta(data))
              }
            }
          }
        }
      }
    } catch (e: kotlinx.coroutines.CancellationException) {
      throw e
    } catch (e: Exception) {
      emit(
        AiStreamEvent.Error(
          message = "Could not reach backend at $baseUrl (${e.localizedMessage ?: "connection error"}).",
        )
      )
      return@flow
    }

    if (shouldFallbackUnary) {
      val unaryRequest = Request.Builder()
        .url("$baseUrl/api/v1/chat")
        .header("Accept", "application/json")
        .applyAppToken()
        .post(payload.toRequestBody(mediaType))
        .build()
      try {
        client.newCall(unaryRequest).execute().use { response ->
          val raw = response.body?.string().orEmpty()
          if (!response.isSuccessful) {
            val errMsg = extractErrorMessage(raw)
            emit(
              AiStreamEvent.Error(
                message = "Backend HTTP ${response.code}${if (errMsg.isNotBlank()) ": $errMsg" else ""}",
                isConfigurationError = response.code == 401 || response.code == 503,
              )
            )
            return@flow
          }
          val json = JSONObject(raw)
          val reply = json.optString("reply").ifEmpty { json.optString("text") }
          if (reply.isBlank()) {
            emit(AiStreamEvent.Error("Backend returned an empty reply."))
            return@flow
          }
          accumulated.append(reply)
          emit(AiStreamEvent.Delta(reply))
        }
      } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
      } catch (e: Exception) {
        emit(AiStreamEvent.Error("Backend unary request failed: ${e.localizedMessage ?: "unknown error"}"))
        return@flow
      }
    }

    val full = accumulated.toString()
    if (full.isBlank()) {
      emit(AiStreamEvent.Error("Backend closed the stream without sending content."))
    } else {
      emit(
        AiStreamEvent.Completed(
          fullText = full,
          providerId = PROVIDER_ID,
          providerLabel = "VYROX Backend API",
          isSamplePreview = false,
        )
      )
    }
  }.flowOn(Dispatchers.IO)

  override suspend fun checkHealth(): HealthCheckResult = withContext(Dispatchers.IO) {
    val baseUrl = normalizedBaseUrl() ?: run {
      val res = HealthCheckResult(
        isReachable = false,
        endpoint = "Not configured",
        message = "Enter a valid HTTP/HTTPS backend URL to run a live health check.",
      )
      lastHealth = res
      return@withContext res
    }
    val endpoint = "$baseUrl/api/v1/health"
    val startNs = System.nanoTime()
    val result = try {
      val req = Request.Builder().url(endpoint).get().build()
      client.newCall(req).execute().use { response ->
        val latencyMs = (System.nanoTime() - startNs) / 1_000_000L
        val body = response.body?.string().orEmpty()
        val json = runCatching { JSONObject(body) }.getOrNull()
        val version = json?.optString("version")?.takeIf { it.isNotBlank() }
        val activeProvider = json?.optString("activeProvider")?.takeIf { it.isNotBlank() }
        val activeModel = json?.optString("model")?.takeIf { it.isNotBlank() && it != "null" }
        val statusMsg = json?.optString("status")?.takeIf { it.isNotBlank() }
        val providerConfigured = if (json != null && json.has("providerConfigured")) {
          json.optBoolean("providerConfigured")
        } else {
          null
        }
        val authRequired = if (json != null && json.has("authRequired")) {
          json.optBoolean("authRequired")
        } else {
          null
        }
        val summary = when {
          !response.isSuccessful -> "Endpoint responded with HTTP ${response.code}"
          providerConfigured == false ->
            "Server reachable (${latencyMs}ms), but server AI env vars are NOT set yet."
          else -> "Healthy (${statusMsg ?: "ok"}) in ${latencyMs}ms"
        }
        HealthCheckResult(
          isReachable = response.isSuccessful,
          endpoint = endpoint,
          statusCode = response.code,
          latencyMs = latencyMs,
          serverVersion = version,
          activeBackendProvider = activeProvider,
          activeBackendModel = activeModel,
          providerConfigured = providerConfigured,
          authRequired = authRequired,
          message = summary,
        )
      }
    } catch (e: Exception) {
      val latencyMs = (System.nanoTime() - startNs) / 1_000_000L
      HealthCheckResult(
        isReachable = false,
        endpoint = endpoint,
        latencyMs = latencyMs,
        message = "Unreachable: ${e.localizedMessage ?: "network error"}",
      )
    }
    lastHealth = result
    result
  }

  private fun extractErrorMessage(raw: String): String {
    val parsed = runCatching { JSONObject(raw).optString("error") }.getOrNull()
    return parsed?.takeIf { it.isNotBlank() } ?: raw.take(220)
  }

  companion object {
    const val PROVIDER_ID = "vyrox_backend_api"
  }
}
