package com.example.core.memory

import com.example.core.data.remote.CloudMemory

enum class MemoryCategory(val label: String) {
  PREFERENCE("Preference"),
  GOAL("Goal"),
  CONTEXT("Context"),
  LANGUAGE("Language"),
  STYLE("Style");

  companion object {
    fun fromKey(raw: String?): MemoryCategory =
      entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: CONTEXT
  }
}

enum class ResponseTone(
  val label: String,
  val directive: String,
) {
  BALANCED("Balanced", "Keep answers well-structured, accurate, and appropriately detailed."),
  CONCISE("Concise", "Be brief, direct, and bullet-focused with minimal fluff."),
  DETAILED("Detailed", "Provide thorough step-by-step explanations, nuances, and concrete examples."),
  SOCRATIC("Socratic", "Guide the user thoughtfully with clarifying questions and structured hints.");

  companion object {
    fun fromKey(raw: String?): ResponseTone =
      entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: BALANCED
  }
}

sealed interface MemoryGuardrailResult {
  data object Allowed : MemoryGuardrailResult
  data class Blocked(val reason: String, val ruleTag: String) : MemoryGuardrailResult
}

object MemoryGuardrail {

  private val SECRET_KEYWORDS = Regex(
    "\\b(password|passcode|passphrase|pin code|otp|secret key|private key|api[_\\s-]?key|access[_\\s-]?token|bearer)\\b",
    RegexOption.IGNORE_CASE,
  )
  private val API_TOKEN_PREFIX = Regex("\\b(AIza[0-9A-Za-z\\-_]{16,}|sk-[0-9A-Za-z]{16,}|ghp_[0-9A-Za-z]{20,})\\b")
  private val CARD_OR_LONG_DIGITS = Regex("\\b(?:\\d[ -]*?){13,19}\\b")
  private val CVV_MENTION = Regex("\\b(cvv|cvc|card security code)\\b", RegexOption.IGNORE_CASE)
  private val SSN_PATTERN = Regex("\\b\\d{3}-\\d{2}-\\d{4}\\b")
  private val AADHAAR_PATTERN = Regex("\\b\\d{4}[ -]\\d{4}[ -]\\d{4}\\b")
  private val GOV_ID_KEYWORDS = Regex(
    "\\b(passport number|social security|ssn|aadhaar|pan card|national id|driver'?s? license)\\b",
    RegexOption.IGNORE_CASE,
  )
  private val MEDICAL_SENSITIVE = Regex(
    "\\b(medical record|patient id|prescription number|blood group|hiv|diagnosis)\\b",
    RegexOption.IGNORE_CASE,
  )

  fun inspect(rawText: String): MemoryGuardrailResult {
    val text = rawText.trim()
    if (text.isEmpty()) {
      return MemoryGuardrailResult.Blocked("Memory entry cannot be empty.", "EMPTY")
    }
    if (text.length > 500) {
      return MemoryGuardrailResult.Blocked("Keep memory entries concise (max 500 characters).", "TOO_LONG")
    }
    if (SECRET_KEYWORDS.containsMatchIn(text) || API_TOKEN_PREFIX.containsMatchIn(text)) {
      return MemoryGuardrailResult.Blocked(
        reason = "Blocked by privacy guardrail: passwords, PINs, OTPs, and API keys cannot be saved to memory.",
        ruleTag = "CREDENTIAL",
      )
    }
    if (CVV_MENTION.containsMatchIn(text) || CARD_OR_LONG_DIGITS.containsMatchIn(text)) {
      return MemoryGuardrailResult.Blocked(
        reason = "Blocked by privacy guardrail: payment card numbers or security codes cannot be stored.",
        ruleTag = "PAYMENT",
      )
    }
    if (SSN_PATTERN.containsMatchIn(text) || AADHAAR_PATTERN.containsMatchIn(text) || GOV_ID_KEYWORDS.containsMatchIn(text)) {
      return MemoryGuardrailResult.Blocked(
        reason = "Blocked by privacy guardrail: government IDs and passport numbers cannot be stored.",
        ruleTag = "GOVERNMENT_ID",
      )
    }
    if (MEDICAL_SENSITIVE.containsMatchIn(text)) {
      return MemoryGuardrailResult.Blocked(
        reason = "Blocked by privacy guardrail: sensitive medical records or patient identifiers cannot be saved automatically.",
        ruleTag = "MEDICAL",
      )
    }
    return MemoryGuardrailResult.Allowed
  }
}

data class MemoryCandidate(
  val content: String,
  val category: MemoryCategory,
  val sourceModeId: String,
)

object MemoryCandidateDetector {

  private val REMEMBER_EXPLICIT = Regex(
    "^(?:please\\s+)?remember(?:\\s+that)?\\s+(.+)$",
    RegexOption.IGNORE_CASE,
  )
  private val PREFER_CUE = Regex(
    "^(?:i\\s+(?:always\\s+)?prefer|always\\s+(?:use|answer|respond)|my\\s+preferred\\s+style\\s+is)\\s+(.+)$",
    RegexOption.IGNORE_CASE,
  )
  private val GOAL_CUE = Regex(
    "^(?:my\\s+goal\\s+is|i\\s+am\\s+(?:preparing|studying|learning)\\s+for)\\s+(.+)$",
    RegexOption.IGNORE_CASE,
  )

  fun detectCandidate(prompt: String, modeId: String): MemoryCandidate? {
    val cleaned = prompt.trim().replace(Regex("\\s+"), " ")
    if (cleaned.length < 10 || cleaned.length > 360) return null

    var extracted: String? = null
    var category = MemoryCategory.CONTEXT

    REMEMBER_EXPLICIT.matchEntire(cleaned)?.let { match ->
      extracted = match.groupValues[1].trim()
      category = MemoryCategory.CONTEXT
    }

    if (extracted == null) {
      PREFER_CUE.matchEntire(cleaned)?.let {
        extracted = cleaned
        category = MemoryCategory.PREFERENCE
      }
    }

    if (extracted == null) {
      GOAL_CUE.matchEntire(cleaned)?.let {
        extracted = cleaned
        category = MemoryCategory.GOAL
      }
    }

    val candidateText = extracted?.take(280)?.trim()?.trimEnd('.', ',', ';') ?: return null
    if (candidateText.length < 6) return null
    if (MemoryGuardrail.inspect(candidateText) !is MemoryGuardrailResult.Allowed) {
      return null
    }

    return MemoryCandidate(
      content = candidateText,
      category = category,
      sourceModeId = modeId.ifBlank { "general" },
    )
  }
}

object MemoryContextRetriever {

  private val TOKEN_SPLIT = Regex("[^\\p{L}\\p{N}]+")

  fun selectRelevantMemories(
    memories: List<CloudMemory>,
    prompt: String,
    modeId: String,
    consentEnabled: Boolean,
    limit: Int = 8,
  ): List<CloudMemory> {
    if (!consentEnabled || memories.isEmpty() || limit <= 0) return emptyList()

    val activeMemories = memories.filter { it.approved && it.content.isNotBlank() }
    if (activeMemories.isEmpty()) return emptyList()

    val queryTokens = prompt.lowercase()
      .split(TOKEN_SPLIT)
      .filter { it.length >= 3 }
      .toSet()

    return activeMemories
      .sortedWith(
        compareByDescending<CloudMemory> { memory ->
          var score = 0
          if (memory.pinned) score += 100
          if (memory.sourceModeId.equals(modeId, ignoreCase = true)) score += 25
          if (queryTokens.isNotEmpty()) {
            val memTokens = memory.content.lowercase().split(TOKEN_SPLIT).toSet()
            score += queryTokens.count { it in memTokens } * 12
          }
          score
        }.thenByDescending { it.clientUpdatedAtMs }
      )
      .take(limit)
  }
}
