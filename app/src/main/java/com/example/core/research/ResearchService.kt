package com.example.core.research

import android.net.Uri
import android.util.Log
import com.example.core.i18n.AppLanguage
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout

private const val TAG = "ResearchService"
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

enum class ResearchMode(
  val title: String,
  val subtitle: String,
) {
  CURRENT_WEB(
    title = "Web Research",
    subtitle = "Verified facts & citations",
  ),
  COMPARE_SOURCES(
    title = "Compare Sources",
    subtitle = "Multi-source consensus",
  ),
  WEBSITE_SUMMARY(
    title = "Website Summary",
    subtitle = "Summarize URL or domain",
  ),
}

enum class ResearchFilter(
  val label: String,
  val searchDirective: String,
) {
  ALL("All Web", "Search authoritative web sources broadly."),
  ACADEMIC("Academic", "Prioritize peer-reviewed journals, academic institutions (.edu), arxiv, or official research papers."),
  NEWS("News", "Prioritize recent reputable news reporting and verified primary announcements."),
  DOCS("Docs", "Prioritize official technical documentation, specifications, and developer references."),
  RECENT("Recent", "Prioritize the latest 2025–2026 developments and most recent updates."),
}

data class ResearchSource(
  val index: Int,
  val title: String,
  val url: String,
  val domain: String,
)

data class ResearchStreamResult(
  val text: String,
  val modelUsed: String,
  val searchQueries: List<String>,
  val sources: List<ResearchSource>,
)

interface ResearchClient {
  suspend fun streamResearch(
    query: String,
    mode: ResearchMode,
    filter: ResearchFilter,
    language: AppLanguage,
    onFirstToken: (modelName: String) -> Unit,
    onChunk: (
      accumulatedText: String,
      modelName: String,
      queries: List<String>,
      sources: List<ResearchSource>,
    ) -> Unit,
  ): ResearchStreamResult
}

internal fun extractDomainFromUrl(url: String): String {
  return try {
    val host = Uri.parse(url).host.orEmpty()
    host.removePrefix("www.").ifBlank { url }
  } catch (_: Exception) {
    url
  }
}

class FirebaseAiResearchClient : ResearchClient {

  private fun buildSystemInstruction(
    mode: ResearchMode,
    filter: ResearchFilter,
    language: AppLanguage,
  ): Content {
    val modeDirective = when (mode) {
      ResearchMode.CURRENT_WEB ->
        "Organize your answer into two explicit sections: '## Sourced Facts' (strictly grounded in Google Search results with source numbers like [1], [2]) and '## AI Synthesis & Context' (clearly labeled analytical commentary)."
      ResearchMode.COMPARE_SOURCES ->
        "Organize your answer into: '## Source Comparison Table' (comparing claims, dates, and perspectives across sources), '## Sourced Facts', and '## AI Synthesis & Trade-offs'."
      ResearchMode.WEBSITE_SUMMARY ->
        "If the user supplied a URL or website name, search specifically for that page/domain, summarize its primary points under '## Sourced Facts', and add concise commentary under '## AI Synthesis & Takeaways'."
    }

    val instruction = buildString {
      appendLine("You are Tasleem AI Web Research Workspace powered by Google Search grounding.")
      appendLine("Language: Respond clearly in ${language.englishName} (${language.nativeName}).")
      appendLine("Filter preference: ${filter.searchDirective}")
      appendLine(modeDirective)
      appendLine("CRITICAL INTEGRITY RULE: NEVER invent URLs, publication titles, quotes, or citations. Only state claims supported by retrieved web search results, and clearly distinguish sourced facts from AI-generated synthesis.")
    }
    return content { text(instruction) }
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
      tools = listOf(Tool.googleSearch()),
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
      Log.w(TAG, "Research primary model ($PRIMARY_MODEL) timed out; failing over", e)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      if (!isTransientAiFailure(e)) throw e
      Log.w(TAG, "Research primary model ($PRIMARY_MODEL) transient failure; failing over", e)
    }
    return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback, FALLBACK_MODEL) }
  }

  override suspend fun streamResearch(
    query: String,
    mode: ResearchMode,
    filter: ResearchFilter,
    language: AppLanguage,
    onFirstToken: (modelName: String) -> Unit,
    onChunk: (
      accumulatedText: String,
      modelName: String,
      queries: List<String>,
      sources: List<ResearchSource>,
    ) -> Unit,
  ): ResearchStreamResult {
    require(query.isNotBlank()) { "Enter a topic or URL to research." }
    val instruction = buildSystemInstruction(mode, filter, language)
    val primary by lazy { createModel(PRIMARY_MODEL, ThinkingLevel.LOW, instruction) }
    val fallback by lazy { createModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, instruction) }

    val promptText = buildString {
      appendLine("Research Mode: ${mode.title}")
      appendLine("Search Scope: ${filter.label}")
      append("Query: ").append(query.trim())
    }

    return runWithFallback(primary, fallback) { model, modelName ->
      val accumulated = StringBuilder()
      val discoveredQueries = linkedSetOf<String>()
      val discoveredSources = linkedMapOf<String, ResearchSource>()
      var emittedFirstToken = false

      model.generateContentStream(promptText).collect { chunk ->
        chunk.candidates.firstOrNull()?.groundingMetadata?.let { meta ->
          meta.webSearchQueries.forEach { q ->
            if (q.isNotBlank()) discoveredQueries.add(q)
          }
          meta.groundingChunks.forEach { gChunk ->
            gChunk.web?.let { web ->
              val uri = web.uri?.trim().orEmpty()
              val title = web.title?.trim().orEmpty()
              if (uri.isNotBlank() && uri !in discoveredSources) {
                val nextIndex = discoveredSources.size + 1
                discoveredSources[uri] = ResearchSource(
                  index = nextIndex,
                  title = title.ifBlank { extractDomainFromUrl(uri) },
                  url = uri,
                  domain = extractDomainFromUrl(uri),
                )
              }
            }
          }
        }

        val delta = chunk.text
        if (!delta.isNullOrEmpty()) {
          if (!emittedFirstToken) {
            emittedFirstToken = true
            onFirstToken(modelName)
          }
          accumulated.append(delta)
          onChunk(
            accumulated.toString(),
            modelName,
            discoveredQueries.toList(),
            discoveredSources.values.toList(),
          )
        }
      }

      val finalText = accumulated.toString()
      if (finalText.isBlank()) {
        throw IllegalStateException("Gemini Research returned an empty response.")
      }
      ResearchStreamResult(
        text = finalText,
        modelUsed = modelName,
        searchQueries = discoveredQueries.toList(),
        sources = discoveredSources.values.toList(),
      )
    }
  }
}
