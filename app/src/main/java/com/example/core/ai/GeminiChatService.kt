package com.example.core.ai

import android.util.Log
import com.example.core.data.local.ChatMessageEntity
import com.example.core.data.local.MessageRole
import com.example.core.data.local.MessageStatus
import com.example.core.i18n.AppLanguage
import com.example.core.memory.ResponseTone
import com.example.core.model.AiMode
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout

private const val TAG = "GeminiChatService"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
  "unavailable",
  "overloaded",
  "high demand",
  "resource exhausted",
  "resource_exhausted",
  "quota",
  "rate limit",
  "too many requests",
  "deadline exceeded",
)

data class GeminiStreamResult(
  val text: String,
  val modelUsed: String,
)

interface AiChatClient {
  suspend fun streamChatReply(
    mode: AiMode,
    language: AppLanguage,
    autoDetectLanguage: Boolean,
    history: List<ChatMessageEntity>,
    prompt: String,
    customModeInstruction: String = "",
    responseTone: ResponseTone = ResponseTone.BALANCED,
    memoryContext: List<String> = emptyList(),
    onFirstToken: (modelName: String) -> Unit,
    onChunk: (accumulatedText: String, modelName: String) -> Unit,
  ): GeminiStreamResult
}

class FirebaseAiChatClient : AiChatClient {

  private fun buildSystemInstruction(
    mode: AiMode,
    language: AppLanguage,
    autoDetectLanguage: Boolean,
    customModeInstruction: String,
    responseTone: ResponseTone,
    memoryContext: List<String>,
  ): Content {
    val languageRule = if (autoDetectLanguage) {
      "Detect the user's message language automatically and reply in that same language (preferred fallback: ${language.englishName} / ${language.nativeName})."
    } else {
      "Always reply in ${language.englishName} (${language.nativeName}) unless the user explicitly asks for a translation."
    }

    val instructionText = buildString {
      appendLine("You are Tasleem AI operating in '${mode.title}' mode (id=${mode.id}).")
      appendLine("Role & Behavior: ${mode.routingDirective}")
      appendLine("Response Tone (${responseTone.label}): ${responseTone.directive}")
      if (customModeInstruction.isNotBlank()) {
        appendLine("User's Custom Mode Instruction: ${customModeInstruction.trim()}")
      }
      appendLine("Language Rule: $languageRule")
      if (memoryContext.isNotEmpty()) {
        appendLine("User-Approved Personal Memory (use naturally when relevant; never claim memories that are not listed):")
        memoryContext.forEach { entry ->
          appendLine("- $entry")
        }
      }
      appendLine("Formatting: Use clean Markdown headings, lists, fenced code blocks with language names (e.g. ```kotlin), Markdown tables for comparisons, and $$...$$ or $...$ for mathematical expressions where helpful.")
      append("Integrity: Never invent facts or fake tool output. Be clear, accurate, and concise.")
    }
    return content { text(instructionText) }
  }

  private fun createModel(
    modelName: String,
    level: ThinkingLevel,
    systemInstruction: Content,
  ): GenerativeModel =
    Firebase.ai.generativeModel(
      modelName = modelName,
      generationConfig = generationConfig {
        thinkingConfig = thinkingConfig {
          thinkingLevel = level
        }
      },
      systemInstruction = systemInstruction,
    )

  private fun isTransientAiFailure(e: Exception): Boolean {
    if (e is RequestTimeoutException || e is QuotaExceededException) {
      return true
    }
    if (e is ServerException) {
      val message = e.message.orEmpty().lowercase()
      if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
        return false
      }
      return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
        TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
    }
    return false
  }

  private suspend fun <T> runWithFallback(
    primary: GenerativeModel,
    fallback: GenerativeModel,
    block: suspend (model: GenerativeModel, modelName: String) -> T,
  ): T {
    try {
      return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary, PRIMARY_MODEL) }
    } catch (e: TimeoutCancellationException) {
      currentCoroutineContext().ensureActive()
      Log.w(TAG, "Primary model ($PRIMARY_MODEL) timed out after ${PRIMARY_TIMEOUT_MS}ms; failing over", e)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      if (!isTransientAiFailure(e)) {
        throw e
      }
      Log.w(TAG, "Primary model ($PRIMARY_MODEL) hit transient error; failing over", e)
    }
    return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback, FALLBACK_MODEL) }
  }

  override suspend fun streamChatReply(
    mode: AiMode,
    language: AppLanguage,
    autoDetectLanguage: Boolean,
    history: List<ChatMessageEntity>,
    prompt: String,
    customModeInstruction: String,
    responseTone: ResponseTone,
    memoryContext: List<String>,
    onFirstToken: (modelName: String) -> Unit,
    onChunk: (accumulatedText: String, modelName: String) -> Unit,
  ): GeminiStreamResult {
    val systemInstruction = buildSystemInstruction(
      mode = mode,
      language = language,
      autoDetectLanguage = autoDetectLanguage,
      customModeInstruction = customModeInstruction,
      responseTone = responseTone,
      memoryContext = memoryContext,
    )
    // Lazy creation only upon actual inference, preserving shared systemInstruction across failover.
    val primary by lazy { createModel(PRIMARY_MODEL, ThinkingLevel.LOW, systemInstruction) }
    val fallback by lazy { createModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, systemInstruction) }

    val sdkHistory = history
      .filter {
        it.text.isNotBlank() &&
          (it.statusEnum == MessageStatus.SENT || it.statusEnum == MessageStatus.STOPPED_PARTIAL)
      }
      .takeLast(24)
      .map { msg ->
        val role = if (msg.roleEnum == MessageRole.USER) "user" else "model"
        content(role) { text(msg.text) }
      }

    return runWithFallback(primary, fallback) { model, modelName ->
      val chat = model.startChat(history = sdkHistory)
      val accumulated = StringBuilder()
      var emittedFirstToken = false

      chat.sendMessageStream(prompt).collect { chunk ->
        val delta = chunk.text
        if (!delta.isNullOrEmpty()) {
          if (!emittedFirstToken) {
            emittedFirstToken = true
            onFirstToken(modelName)
          }
          accumulated.append(delta)
          onChunk(accumulated.toString(), modelName)
        }
      }

      val finalText = accumulated.toString()
      if (finalText.isBlank()) {
        throw IllegalStateException("Gemini returned an empty response.")
      }
      GeminiStreamResult(text = finalText, modelUsed = modelName)
    }
  }
}
