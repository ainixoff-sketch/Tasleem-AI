package com.example.core.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import com.example.core.i18n.AppLanguage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.UUID

private const val TAG = "VoiceController"

interface VoiceController {
  val isListening: StateFlow<Boolean>
  val isSpeaking: StateFlow<Boolean>
  val ttsReady: StateFlow<Boolean>
  val partialTranscript: StateFlow<String>
  val rmsLevel: StateFlow<Float>
  val speechAvailable: Boolean

  fun configureVoice(voiceName: String, speechRate: Float, language: AppLanguage)
  fun startListening(
    language: AppLanguage,
    onResult: (String) -> Unit,
    onError: (String) -> Unit,
  )
  fun stopListening()
  fun speak(text: String, onDone: () -> Unit = {})
  fun stopSpeaking()
  fun release()
}

class AndroidVoiceController(context: Context) : VoiceController {
  private val appContext = context.applicationContext

  private val _isListening = MutableStateFlow(false)
  override val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

  private val _isSpeaking = MutableStateFlow(false)
  override val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

  private val _ttsReady = MutableStateFlow(false)
  override val ttsReady: StateFlow<Boolean> = _ttsReady.asStateFlow()

  private val _partialTranscript = MutableStateFlow("")
  override val partialTranscript: StateFlow<String> = _partialTranscript.asStateFlow()

  private val _rmsLevel = MutableStateFlow(0f)
  override val rmsLevel: StateFlow<Float> = _rmsLevel.asStateFlow()

  override val speechAvailable: Boolean
    get() = SpeechRecognizer.isRecognitionAvailable(appContext)

  private var speechRecognizer: SpeechRecognizer? = null
  private var tts: TextToSpeech? = null
  private var activeVoiceName: String = "Aurora"
  private var activeSpeechRate: Float = 1.0f
  private var activeLocale: Locale = Locale.US
  private var currentUtteranceCallback: (() -> Unit)? = null

  init {
    tts = TextToSpeech(appContext) { status ->
      if (status == TextToSpeech.SUCCESS) {
        _ttsReady.value = true
        applyTtsProfile()
        tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
          override fun onStart(utteranceId: String?) {
            _isSpeaking.value = true
          }

          override fun onDone(utteranceId: String?) {
            _isSpeaking.value = false
            val cb = currentUtteranceCallback
            currentUtteranceCallback = null
            cb?.invoke()
          }

          @Deprecated("Deprecated in Java")
          override fun onError(utteranceId: String?) {
            _isSpeaking.value = false
            currentUtteranceCallback = null
          }

          override fun onError(utteranceId: String?, errorCode: Int) {
            _isSpeaking.value = false
            currentUtteranceCallback = null
          }
        })
      } else {
        Log.w(TAG, "TextToSpeech initialization failed with status=$status")
        _ttsReady.value = false
      }
    }
  }

  override fun configureVoice(voiceName: String, speechRate: Float, language: AppLanguage) {
    activeVoiceName = voiceName
    activeSpeechRate = speechRate.coerceIn(0.5f, 2.0f)
    activeLocale = mapLanguageToLocale(language.code)
    if (_ttsReady.value) {
      applyTtsProfile()
    }
  }

  private fun applyTtsProfile() {
    val engine = tts ?: return
    val langResult = engine.setLanguage(activeLocale)
    if (langResult == TextToSpeech.LANG_MISSING_DATA || langResult == TextToSpeech.LANG_NOT_SUPPORTED) {
      engine.setLanguage(Locale.US)
    }
    engine.setSpeechRate(activeSpeechRate)
    val pitch = when (activeVoiceName) {
      "Aurora" -> 1.05f
      "Atlas" -> 0.86f
      "Lyra" -> 1.14f
      "Orion" -> 0.92f
      "Sora" -> 1.0f
      else -> 1.0f
    }
    engine.setPitch(pitch)

    try {
      val voices = engine.voices
      if (!voices.isNullOrEmpty()) {
        val matchingLangVoices = voices.filter {
          it.locale.language == activeLocale.language && !it.isNetworkConnectionRequired
        }
        if (matchingLangVoices.isNotEmpty()) {
          val index = when (activeVoiceName) {
            "Aurora" -> 0
            "Atlas" -> 1
            "Lyra" -> 2
            "Orion" -> 3
            else -> 4
          } % matchingLangVoices.size
          engine.voice = matchingLangVoices[index]
        }
      }
    } catch (e: Exception) {
      Log.d(TAG, "Voice selection fallback to pitch tuning: ${e.message}")
    }
  }

  override fun startListening(
    language: AppLanguage,
    onResult: (String) -> Unit,
    onError: (String) -> Unit,
  ) {
    if (!speechAvailable) {
      onError("Speech recognition service is not available on this device.")
      return
    }
    stopSpeaking()
    destroyRecognizer()

    val localeTag = mapLanguageToBcp47(language.code)
    val recognizer = SpeechRecognizer.createSpeechRecognizer(appContext)
    speechRecognizer = recognizer

    recognizer.setRecognitionListener(object : RecognitionListener {
      override fun onReadyForSpeech(params: Bundle?) {
        _isListening.value = true
        _partialTranscript.value = ""
      }

      override fun onBeginningOfSpeech() {
        _isListening.value = true
      }

      override fun onRmsChanged(rmsdB: Float) {
        val normalized = ((rmsdB + 2f) / 12f).coerceIn(0.05f, 1f)
        _rmsLevel.value = normalized
      }

      override fun onBufferReceived(buffer: ByteArray?) = Unit

      override fun onEndOfSpeech() {
        _rmsLevel.value = 0f
      }

      override fun onError(error: Int) {
        _isListening.value = false
        _rmsLevel.value = 0f
        if (error == SpeechRecognizer.ERROR_CLIENT) return
        val message = mapSpeechError(error)
        Log.w(TAG, "SpeechRecognizer error=$error ($message)")
        onError(message)
      }

      override fun onResults(results: Bundle?) {
        _isListening.value = false
        _rmsLevel.value = 0f
        val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
        val best = matches?.firstOrNull()?.trim().orEmpty()
        _partialTranscript.value = ""
        if (best.isNotEmpty()) {
          onResult(best)
        } else {
          onError("Didn't catch any speech. Please try again.")
        }
      }

      override fun onPartialResults(partialResults: Bundle?) {
        val partial = partialResults
          ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
          ?.firstOrNull()
          .orEmpty()
        if (partial.isNotBlank()) {
          _partialTranscript.value = partial
        }
      }

      override fun onEvent(eventType: Int, params: Bundle?) = Unit
    })

    val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
      putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
      putExtra(RecognizerIntent.EXTRA_LANGUAGE, localeTag)
      putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, localeTag)
      putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
      putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
      putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, appContext.packageName)
    }

    try {
      _isListening.value = true
      recognizer.startListening(intent)
    } catch (e: Exception) {
      _isListening.value = false
      Log.e(TAG, "Failed to start SpeechRecognizer", e)
      onError(e.localizedMessage ?: "Unable to start microphone listening.")
    }
  }

  override fun stopListening() {
    _isListening.value = false
    _rmsLevel.value = 0f
    try {
      speechRecognizer?.stopListening()
    } catch (e: Exception) {
      Log.w(TAG, "Error stopping recognizer: ${e.message}")
    }
  }

  override fun speak(text: String, onDone: () -> Unit) {
    val clean = stripMarkdownForSpeech(text)
    if (clean.isBlank() || !_ttsReady.value) {
      _isSpeaking.value = false
      onDone()
      return
    }
    val engine = tts ?: run {
      _isSpeaking.value = false
      onDone()
      return
    }
    applyTtsProfile()
    val utteranceId = UUID.randomUUID().toString()
    currentUtteranceCallback = onDone
    _isSpeaking.value = true
    // Android TTS has a ~4000 char limit per utterance; chunk safely for long responses.
    val bounded = clean.take(3800)
    val result = engine.speak(bounded, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
    if (result == TextToSpeech.ERROR) {
      _isSpeaking.value = false
      currentUtteranceCallback = null
      onDone()
    }
  }

  override fun stopSpeaking() {
    currentUtteranceCallback = null
    _isSpeaking.value = false
    try {
      tts?.stop()
    } catch (e: Exception) {
      Log.w(TAG, "Error stopping TTS: ${e.message}")
    }
  }

  private fun destroyRecognizer() {
    try {
      speechRecognizer?.cancel()
      speechRecognizer?.destroy()
    } catch (e: Exception) {
      Log.d(TAG, "Recognizer cleanup note: ${e.message}")
    } finally {
      speechRecognizer = null
    }
  }

  override fun release() {
    stopListening()
    destroyRecognizer()
    stopSpeaking()
    try {
      tts?.shutdown()
    } catch (e: Exception) {
      Log.d(TAG, "TTS shutdown note: ${e.message}")
    } finally {
      tts = null
    }
  }
}

internal fun stripMarkdownForSpeech(raw: String): String =
  raw
    .replace(Regex("```[\\s\\S]*?```"), " code block omitted. ")
    .replace(Regex("\\$\\$[\\s\\S]*?\\$\\$"), " equation ")
    .replace(Regex("`([^`]*)`"), "$1")
    .replace(Regex("\\*\\*|__|~~|#+\\s*"), "")
    .replace(Regex("\\[([^\\]]+)]\\([^)]+\\)"), "$1")
    .replace(Regex("\\|"), ", ")
    .replace(Regex("\\s+"), " ")
    .trim()

internal fun mapLanguageToBcp47(code: String): String = when (code.lowercase()) {
  "hi" -> "hi-IN"
  "ur" -> "ur-PK"
  "ar" -> "ar-SA"
  "es" -> "es-ES"
  "fr" -> "fr-FR"
  "de" -> "de-DE"
  "zh" -> "zh-CN"
  "ja" -> "ja-JP"
  "pt" -> "pt-BR"
  "tr" -> "tr-TR"
  "id" -> "id-ID"
  else -> "en-US"
}

private fun mapLanguageToLocale(code: String): Locale =
  Locale.forLanguageTag(mapLanguageToBcp47(code))

private fun mapSpeechError(errorCode: Int): String = when (errorCode) {
  SpeechRecognizer.ERROR_AUDIO -> "Microphone audio recording error."
  SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission is required for voice input."
  SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
    "Network unavailable for speech recognition. Check your internet connection."
  SpeechRecognizer.ERROR_NO_MATCH -> "No speech recognized. Speak clearly and try again."
  SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Speech recognizer is busy. Wait a moment and retry."
  SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech detected before timeout."
  SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED, SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE ->
    "Selected voice language is not installed on this device; try English or install language data."
  else -> "Voice recognition failed (code $errorCode). Please try again."
}
