package com.example.data.system

import android.content.Context
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.UUID

class VoiceController(context: Context) {
  private val appContext = context.applicationContext
  private var tts: TextToSpeech? = null
  private var isTtsReady = false

  private val _speakingMessageId = MutableStateFlow<String?>(null)
  val speakingMessageId: StateFlow<String?> = _speakingMessageId.asStateFlow()

  private val _ttsError = MutableStateFlow<String?>(null)
  val ttsError: StateFlow<String?> = _ttsError.asStateFlow()

  val isSpeechRecognitionAvailable: Boolean
    get() = runCatching { SpeechRecognizer.isRecognitionAvailable(appContext) }.getOrDefault(false)

  fun ensureInitialized(onReady: (() -> Unit)? = null) {
    if (tts != null) {
      if (isTtsReady) onReady?.invoke()
      return
    }
    tts = TextToSpeech(appContext) { status ->
      if (status == TextToSpeech.SUCCESS) {
        isTtsReady = true
        tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
          override fun onStart(utteranceId: String?) {}
          override fun onDone(utteranceId: String?) {
            _speakingMessageId.value = null
          }

          @Deprecated("Deprecated in Java")
          override fun onError(utteranceId: String?) {
            _speakingMessageId.value = null
            _ttsError.value = "Audio playback failed on this device."
          }
        })
        onReady?.invoke()
      } else {
        isTtsReady = false
        _ttsError.value = "On-device text-to-speech engine unavailable."
      }
    }
  }

  fun speak(messageId: String, rawText: String, languageCode: String = "AUTO") {
    if (_speakingMessageId.value == messageId) {
      stop()
      return
    }
    val cleanText = rawText
      .replace(Regex("```[\\s\\S]*?```"), " Code block omitted. ")
      .replace(Regex("[#*_>`]"), "")
      .trim()
    if (cleanText.isBlank()) return

    _ttsError.value = null
    ensureInitialized {
      val engine = tts ?: return@ensureInitialized
      val locale = when {
        languageCode == "HINDI" || cleanText.any { it in '\u0900'..'\u097F' } -> Locale.forLanguageTag("hi-IN")
        else -> Locale.ENGLISH
      }
      val avail = engine.isLanguageAvailable(locale)
      if (avail >= TextToSpeech.LANG_AVAILABLE) {
        engine.language = locale
      } else {
        engine.language = Locale.getDefault()
      }
      _speakingMessageId.value = messageId
      engine.speak(cleanText.take(2000), TextToSpeech.QUEUE_FLUSH, null, UUID.randomUUID().toString())
    }
  }

  fun stop() {
    runCatching { tts?.stop() }
    _speakingMessageId.value = null
  }

  fun clearError() {
    _ttsError.value = null
  }

  fun shutdown() {
    stop()
    runCatching { tts?.shutdown() }
    tts = null
    isTtsReady = false
  }
}
