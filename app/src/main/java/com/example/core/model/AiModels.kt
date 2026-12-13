package com.example.core.model

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.vector.ImageVector

enum class ModeCategory(val label: String) {
  ALL("All"),
  CORE("Core"),
  LEARNING("Learning"),
  TECHNICAL("Technical"),
  CREATIVE("Creative"),
  MEDIA("Media"),
}

@Immutable
data class AiMode(
  val id: String,
  val title: String,
  val shortTitle: String,
  val description: String,
  val category: ModeCategory,
  val icon: ImageVector,
  val systemInstructionSummary: String,
  val starterPrompts: List<String>,
  val accentIndex: Int, // 0 = primary violet, 1 = secondary blue, 2 = tertiary aurora
  val routingDirective: String = systemInstructionSummary,
)

object SpecializedModes {
  val all: List<AiMode> = listOf(
    AiMode(
      id = "general",
      title = "General Assistant",
      shortTitle = "General",
      description = "Natural conversations, everyday planning, and balanced answers.",
      category = ModeCategory.CORE,
      icon = Icons.Rounded.AutoAwesome,
      systemInstructionSummary = "Helpful, concise, accurate personal assistant adapting tone to user intent.",
      starterPrompts = listOf(
        "Plan a focused 2-hour deep work session",
        "Summarize the key trade-offs of EVs vs hybrids",
        "Draft a polite follow-up message after an interview",
      ),
      accentIndex = 0,
    ),
    AiMode(
      id = "study",
      title = "Study Assistant",
      shortTitle = "Study",
      description = "Structured explanations, quizzes, flashcards, and guided revision.",
      category = ModeCategory.LEARNING,
      icon = Icons.Rounded.School,
      systemInstructionSummary = "Patient Socratic tutor breaking complex concepts into clear steps and recall checks.",
      starterPrompts = listOf(
        "Explain photosynthesis in 3 simple stages",
        "Create a 5-question quiz on World War II",
        "Turn my notes into active-recall flashcards",
      ),
      accentIndex = 1,
    ),
    AiMode(
      id = "research",
      title = "Research Assistant",
      shortTitle = "Research",
      description = "Evidence-based synthesis, source comparison, and citation clarity.",
      category = ModeCategory.LEARNING,
      icon = Icons.Rounded.Public,
      systemInstructionSummary = "Distinguish sourced facts from AI synthesis; never fabricate citations.",
      starterPrompts = listOf(
        "Compare recent breakthroughs in solid-state batteries",
        "Outline a literature review structure on remote work",
        "List primary metrics to evaluate cloud security",
      ),
      accentIndex = 2,
    ),
    AiMode(
      id = "coding",
      title = "Coding Assistant",
      shortTitle = "Coding",
      description = "Architecture, debugging, refactoring, and clean idiomatic code.",
      category = ModeCategory.TECHNICAL,
      icon = Icons.Rounded.Code,
      systemInstructionSummary = "Senior software engineer producing secure, readable, well-typed code with brief rationale.",
      starterPrompts = listOf(
        "Review a Kotlin Flow state management pattern",
        "Explain Big-O complexity of merge sort vs quicksort",
        "Write an accessible Jetpack Compose card component",
      ),
      accentIndex = 1,
    ),
    AiMode(
      id = "math",
      title = "Mathematics Assistant",
      shortTitle = "Math",
      description = "Step-by-step algebra, calculus, probability, and proof verification.",
      category = ModeCategory.TECHNICAL,
      icon = Icons.Rounded.Calculate,
      systemInstructionSummary = "Verify each algebraic step explicitly and highlight formulas and final answers.",
      starterPrompts = listOf(
        "Solve ∫ x · e^x dx step by step",
        "Explain Bayes' theorem with a real-world example",
        "Derive the quadratic formula clearly",
      ),
      accentIndex = 0,
    ),
    AiMode(
      id = "writing",
      title = "Writing Assistant",
      shortTitle = "Writing",
      description = "Polished emails, essays, reports, grammar, and tone refinement.",
      category = ModeCategory.CREATIVE,
      icon = Icons.Rounded.EditNote,
      systemInstructionSummary = "Preserve the author's voice while improving clarity, structure, and flow.",
      starterPrompts = listOf(
        "Rewrite this paragraph to sound concise and executive",
        "Outline a persuasive product proposal memo",
        "Proofread text and explain grammar adjustments",
      ),
      accentIndex = 2,
    ),
    AiMode(
      id = "translator",
      title = "Translator",
      shortTitle = "Translate",
      description = "Context-aware multilingual translation across major world languages.",
      category = ModeCategory.CORE,
      icon = Icons.Rounded.Translate,
      systemInstructionSummary = "Translate faithfully preserving nuance, idioms, register, and script accuracy.",
      starterPrompts = listOf(
        "Translate a formal greeting into Urdu, Hindi, and Arabic",
        "Compare formal vs casual phrasing in Spanish",
        "Explain cultural nuance in this Japanese expression",
      ),
      accentIndex = 1,
    ),
    AiMode(
      id = "creative",
      title = "Creative Assistant",
      shortTitle = "Creative",
      description = "Brainstorming, storytelling, naming, scripts, and visual concepts.",
      category = ModeCategory.CREATIVE,
      icon = Icons.Rounded.Brush,
      systemInstructionSummary = "Imaginative creative partner offering distinct directions instead of cliches.",
      starterPrompts = listOf(
        "Brainstorm 8 brand names for a sustainable coffee roaster",
        "Write an opening scene set on a quiet orbital station",
        "Create 3 distinct campaign angles for a reading app",
      ),
      accentIndex = 0,
    ),
    AiMode(
      id = "document",
      title = "Document Assistant",
      shortTitle = "Docs",
      description = "Summaries, Q&A, table extraction, and key clause analysis.",
      category = ModeCategory.MEDIA,
      icon = Icons.Rounded.Description,
      systemInstructionSummary = "Ground every answer strictly in uploaded document excerpts and flag ambiguities.",
      starterPrompts = listOf(
        "Extract action items and deadlines from a PDF report",
        "Summarize key figures from a quarterly CSV file",
        "Compare two policy sections side by side",
      ),
      accentIndex = 2,
    ),
    AiMode(
      id = "voice",
      title = "Voice Assistant",
      shortTitle = "Voice",
      description = "Hands-free spoken dialogue tuned for natural speech cadence.",
      category = ModeCategory.MEDIA,
      icon = Icons.Rounded.GraphicEq,
      systemInstructionSummary = "Keep responses crisp, conversational, and easy to listen to without dense formatting.",
      starterPrompts = listOf(
        "Give me a 30-second morning briefing checklist",
        "Help me practice answering behavioral interview questions",
        "Coach me through a calm breathing exercise",
      ),
      accentIndex = 0,
    ),
  )

  fun findById(id: String?): AiMode =
    all.firstOrNull { it.id == id } ?: all.first()
}

@Immutable
data class DocumentFormatSpec(
  val extension: String,
  val label: String,
  val maxSizeMb: Int = 20,
)

val SupportedDocumentFormats = listOf(
  DocumentFormatSpec("PDF", "Portable Document", 20),
  DocumentFormatSpec("DOCX", "Word Document", 20),
  DocumentFormatSpec("TXT", "Plain Text", 10),
  DocumentFormatSpec("CSV", "Comma-Separated", 15),
  DocumentFormatSpec("XLSX", "Excel Spreadsheet", 15),
  DocumentFormatSpec("PPTX", "Presentation Slides", 20),
)

enum class PhaseStatus(val label: String) {
  COMPLETE("Active"),
  NEXT("Up Next"),
  PLANNED("Planned"),
}

@Immutable
data class RoadmapPhase(
  val number: Int,
  val title: String,
  val summary: String,
  val status: PhaseStatus,
)

val DevelopmentRoadmap = listOf(
  RoadmapPhase(1, "UI, Navigation & Theme System", "Premium Dark/Light themes, 19+ screens, bottom nav & adaptive rail, localization + RTL, DataStore persistence.", PhaseStatus.COMPLETE),
  RoadmapPhase(2, "Real Gemini AI Chat", "Firebase AI Logic streaming, Room offline chat persistence, offline outbox queue, Markdown/code/tables/math, stop/regenerate/edit & feedback.", PhaseStatus.COMPLETE),
  RoadmapPhase(3, "Firebase Auth & Firestore", "Google Sign-In via Credential Manager, zero-trust Firestore collections, security rules & usage logging.", PhaseStatus.COMPLETE),
  RoadmapPhase(4, "Voice & Image Understanding", "Microphone permission flow, Speech-to-Text, Text-to-Speech, Photo Picker & multimodal Gemini vision.", PhaseStatus.COMPLETE),
  RoadmapPhase(5, "Document Processing & Web Research", "Safe file validation, PDF/Office/CSV parsing, grounded web search citations & source comparison.", PhaseStatus.COMPLETE),
  RoadmapPhase(6, "Memory & Specialized Modes", "User-consented persistent memory retrieval, PII guardrails, and per-mode system instruction routing.", PhaseStatus.COMPLETE),
  RoadmapPhase(7, "Security, Testing & Deployment", "Firestore rules emulator suite, rate limits, CUJ regression tests, and release readiness.", PhaseStatus.NEXT),
)

@Immutable
data class FaqItem(
  val question: String,
  val answer: String,
)

val SupportFaqs = listOf(
  FaqItem(
    question = "Why are AI responses not generated yet in Phase 1?",
    answer = "Tasleem AI is being built in structured phases. Phase 1 establishes the complete UI, navigation graph, Dark/Light theme system, and multilingual RTL architecture. Live Gemini AI streaming connects in Phase 2 via Firebase AI Logic with no exposed client API keys.",
  ),
  FaqItem(
    question = "How are Dark/Light themes and language preferences saved?",
    answer = "Preferences are persisted locally using Jetpack DataStore Preferences so your selected theme, language, RTL layout direction, voice speed, and memory consent choice survive app restarts.",
  ),
  FaqItem(
    question = "Which languages support Right-to-Left (RTL) layout?",
    answer = "Urdu (اردو) and Arabic (العربية) automatically flip the Compose layout direction to RTL along with directional icons and navigation transitions.",
  ),
  FaqItem(
    question = "How does Tasleem AI protect my personal memory?",
    answer = "Memory is strictly opt-in and user-controlled. Sensitive personal information such as passwords, payment details, or government IDs is never saved automatically.",
  ),
)
