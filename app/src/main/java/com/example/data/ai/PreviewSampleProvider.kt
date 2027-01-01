package com.example.data.ai

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/**
 * Honest sample-preview adapter used ONLY when Firebase AI Logic was declined
 * and no custom backend URL is configured.
 *
 * Every output is unmistakably tagged as a sample preview so the app never pretends
 * an unconnected model is generating live AI responses.
 */
class PreviewSampleProvider : AiProvider {
  override val descriptor: AiProviderDescriptor = AiProviderDescriptor(
    id = PROVIDER_ID,
    name = "UI Sample Preview (No Live AI)",
    shortName = "Sample Preview",
    modelId = "unconnected-preview",
    description = "Clearly labeled sample output for testing chat streaming, Markdown, code formatting, history, and offline notes while live AI is not yet connected.",
    status = ProviderStatus.PREVIEW_ONLY,
    statusDetail = "Live AI requires Firebase AI Logic or a deployed backend URL",
    requiresInternet = false,
    requiresBackendUrl = false,
    isSamplePreview = true,
    capabilities = listOf(
      ProviderCapability.STREAMING,
      ProviderCapability.MARKDOWN_CODE,
      ProviderCapability.MULTILINGUAL,
      ProviderCapability.LOCAL_OFFLINE,
    ),
  )

  override fun streamChat(
    messages: List<ChatMessageInput>,
    languageMode: AiLanguageMode,
    modelOverride: String?,
  ): Flow<AiStreamEvent> = flow {
    emit(AiStreamEvent.Started)
    val latestPrompt = messages.lastOrNull { it.role == "user" }?.content.orEmpty().trim()
    val effectiveLang = detectLanguage(latestPrompt, languageMode)
    val fullResponse = buildLabeledSample(latestPrompt, effectiveLang)

    val chunks = fullResponse.split(Regex("(?<=\\s)"))
    val accumulated = StringBuilder()
    for (chunk in chunks) {
      accumulated.append(chunk)
      emit(AiStreamEvent.Delta(chunk))
      delay(14)
    }

    emit(
      AiStreamEvent.Completed(
        fullText = accumulated.toString(),
        providerId = PROVIDER_ID,
        providerLabel = "Sample Preview · Not Live AI",
        isSamplePreview = true,
      )
    )
  }

  override suspend fun checkHealth(): HealthCheckResult {
    return HealthCheckResult(
      isReachable = true,
      endpoint = "local://sample-preview",
      statusCode = 200,
      latencyMs = 0L,
      serverVersion = "preview-only",
      activeBackendModel = "none (unconnected)",
      message = "UI preview active. Connect Firebase AI Logic or deploy the VYROX backend for live AI.",
    )
  }

  private fun detectLanguage(prompt: String, selected: AiLanguageMode): AiLanguageMode {
    if (selected != AiLanguageMode.AUTO) return selected
    if (prompt.any { it in '\u0900'..'\u097F' }) return AiLanguageMode.HINDI
    val hinglishHints = setOf(
      "kya", "kaise", "hai", "hain", "mujhe", "batao", "samjhao", "nahi",
      "mera", "karo", "banaye", "accha", "thik", "chahiye", "bhai", "yaar", "hindi",
    )
    val tokens = prompt.lowercase().split(Regex("[^a-zA-Z0-9]+"))
    if (tokens.any { it in hinglishHints }) return AiLanguageMode.HINGLISH
    return AiLanguageMode.ENGLISH
  }

  private fun buildLabeledSample(prompt: String, lang: AiLanguageMode): String {
    val safePrompt = prompt.ifBlank { "empty prompt" }.take(140)
    return when (lang) {
      AiLanguageMode.HINDI -> """
> **सैंपल प्रीव्यू · लाइव AI कनेक्ट नहीं है**  
> Firebase AI Logic को सेटअप के दौरान स्वीकार नहीं किया गया था और कोई बैकएंड URL सेट नहीं है। यह उत्तर केवल UI, Markdown और हिंदी रेंडरिंग दिखाने के लिए एक स्पष्ट रूप से चिह्नित सैंपल है।

**आपका संदेश:** "$safePrompt"

### वर्तमान में क्या काम कर रहा है
- ऑफ़लाइन चैट इतिहास और नोट्स (Room डेटाबेस में सुरक्षित)
- Markdown, कोड ब्लॉक, कॉपी और रीजनरेट एक्शन
- मॉड्यूलर `AiProvider` आर्किटेक्चर और भविष्य के **VYROX Foundation Model** का इंटरफ़ेस

```kotlin
// लाइव बैकएंड से जोड़ने पर यही इंटरफ़ेस असली स्ट्रीमिंग देगा
interface AiProvider {
    fun streamChat(messages: List<ChatMessageInput>, languageMode: AiLanguageMode): Flow<AiStreamEvent>
}
```

*लाइव AI उत्तर प्राप्त करने के लिए: Firebase AI Logic सक्षम करें या Models & Backend में अपना सुरक्षित HTTPS बैकएंड URL जोड़ें।*
      """.trimIndent()

      AiLanguageMode.HINGLISH -> """
> **Sample Preview · Live AI Connected Nahi Hai**  
> Firebase AI Logic setup mein decline kiya gaya tha aur koi custom backend URL abhi configure nahi hai. Yeh response sirf UI, streaming, Markdown, aur Hinglish layout dikhane ke liye **clearly labeled sample** hai — fake AI nahi.

**Aapka prompt:** "$safePrompt"

### Abhi real features jo kaam kar rahe hain
- **Offline Chat History & Notes** (device par Room DB mein saved)
- **Markdown + Code Blocks** (copy button ke saath)
- **Modular Provider Adapter** (Firebase, Custom Backend, ya future **VYROX Transformer**)

```typescript
// Secure server-side call (no API keys inside Android app)
const res = await fetch("/api/v1/health");
const status = await res.json();
```

*Live AI chalu karne ke liye Models & Backend tab mein apna deployed HTTPS server URL daalein ya AI Studio mein Firebase enable karein.*
      """.trimIndent()

      else -> """
> **Sample Preview · Live AI Not Connected**  
> Firebase AI Logic was declined during setup, and no backend URL is configured yet. This is a clearly labeled sample output so you can verify streaming, Markdown, code formatting, copy, regenerate, and offline storage — **not** a live AI response.

**Prompt received:** "$safePrompt"

### What is wired right now
- **Offline-first storage:** Saved chats and notes persist locally via Room.
- **Modular provider architecture:** Switch between replaceable `AiProvider` adapters in **Models & Backend**.
- **Future-ready model slot:** `VyroxFoundationModelProvider` defines clean tokenizer, checkpoint, and inference interfaces (marked *Not Trained Yet*).

```kotlin
// Real streaming adapter contract used across VYROX AI
val provider: AiProvider = VyroxBackendProvider(
    baseUrlProvider = { preferences.backendBaseUrl }
)
```

*To enable live cloud responses, enable Firebase AI Logic or configure your deployed server URL in **Models & Backend** (reference server included in `/backend`).*
      """.trimIndent()
    }
  }

  companion object {
    const val PROVIDER_ID = "preview_sample"
  }
}

/**
 * Placeholder slot documenting the declined Firebase AI Logic adapter.
 * Does NOT import or invoke Firebase SDKs.
 */
class FirebaseAiLogicSlotProvider : AiProvider {
  override val descriptor: AiProviderDescriptor = AiProviderDescriptor(
    id = PROVIDER_ID,
    name = "Firebase AI Logic (Gemini)",
    shortName = "Firebase AI",
    modelId = "not-enabled",
    description = "Recommended zero-key Android Gemini integration via Firebase App Check. Currently disabled because Firebase setup was declined.",
    status = ProviderStatus.NEEDS_CONFIGURATION,
    statusDetail = "Declined during setup — enable Firebase to connect live Gemini",
    requiresInternet = true,
    requiresBackendUrl = false,
    isSamplePreview = false,
    capabilities = listOf(
      ProviderCapability.STREAMING,
      ProviderCapability.MARKDOWN_CODE,
      ProviderCapability.MULTILINGUAL,
      ProviderCapability.SERVER_SIDE_KEYS,
    ),
  )

  override fun streamChat(
    messages: List<ChatMessageInput>,
    languageMode: AiLanguageMode,
    modelOverride: String?,
  ): Flow<AiStreamEvent> = flow {
    emit(
      AiStreamEvent.Error(
        message = "Firebase AI Logic is not enabled because Firebase setup was declined. Enable Firebase in AI Studio to connect live Gemini models without an API key, or configure your own backend URL.",
        isConfigurationError = true,
      )
    )
  }

  override suspend fun checkHealth(): HealthCheckResult {
    return HealthCheckResult(
      isReachable = false,
      endpoint = "firebase://ai-logic",
      message = "Not provisioned. Firebase setup was declined.",
    )
  }

  companion object {
    const val PROVIDER_ID = "firebase_ai_logic"
  }
}
