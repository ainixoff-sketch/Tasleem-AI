package com.example

import com.example.core.ai.AiChatClient
import com.example.core.ai.GeminiStreamResult
import com.example.core.auth.AuthUser
import com.example.core.data.ChatRepository
import com.example.core.data.LocalChatRepository
import com.example.core.data.local.ChatDao
import com.example.core.data.local.ChatMessageEntity
import com.example.core.data.local.ConversationEntity
import com.example.core.data.local.MessageFeedback
import com.example.core.data.local.MessageRole
import com.example.core.data.local.MessageStatus
import com.example.core.data.remote.CloudConversation
import com.example.core.data.remote.CloudMemory
import com.example.core.data.remote.CloudMessage
import com.example.core.data.remote.CloudModeInstruction
import com.example.core.data.remote.CloudSyncRepository
import com.example.core.data.remote.CloudUsageLog
import com.example.core.data.remote.CloudUserProfile
import com.example.core.docs.DocumentClient
import com.example.core.docs.DocumentParserHelper
import com.example.core.docs.DocumentStreamResult
import com.example.core.docs.DocumentTask
import com.example.core.docs.DocumentValidationResult
import com.example.core.docs.ParsedDocument
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.LocalizationProvider
import com.example.core.i18n.SupportedLanguages
import com.example.core.memory.MemoryCandidateDetector
import com.example.core.memory.MemoryCategory
import com.example.core.memory.MemoryContextRetriever
import com.example.core.memory.MemoryGuardrail
import com.example.core.memory.MemoryGuardrailResult
import com.example.core.memory.ResponseTone
import com.example.core.model.AiMode
import com.example.core.model.DevelopmentRoadmap
import com.example.core.model.PhaseStatus
import com.example.core.model.SpecializedModes
import com.example.core.model.SupportedDocumentFormats
import com.example.core.network.NetworkMonitor
import com.example.core.preferences.PreferencesStore
import com.example.core.preferences.ThemeMode
import com.example.core.preferences.UserPreferences
import com.example.core.research.ResearchClient
import com.example.core.research.ResearchFilter
import com.example.core.research.ResearchMode
import com.example.core.research.ResearchSource
import com.example.core.research.ResearchStreamResult
import com.example.core.state.ChatViewModel
import com.example.core.state.DocumentStudioViewModel
import com.example.core.state.ImageStudioViewModel
import com.example.core.state.MainViewModel
import com.example.core.state.MemoryAndModesViewModel
import com.example.core.state.ResearchViewModel
import com.example.core.state.StreamUiState
import com.example.core.state.VoiceViewModel
import com.example.core.vision.VisionClient
import com.example.core.vision.VisionStreamResult
import com.example.core.vision.VisionTask
import com.example.core.voice.VoiceController
import com.example.core.voice.mapLanguageToBcp47
import com.example.core.voice.stripMarkdownForSpeech
import com.example.ui.components.MarkdownBlock
import com.example.ui.components.MarkdownParser
import android.graphics.Bitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.UUID

@OptIn(ExperimentalCoroutinesApi::class)
class ExampleUnitTest {

  private val testDispatcher = StandardTestDispatcher()

  @Before
  fun setUp() {
    Dispatchers.setMain(testDispatcher)
  }

  @After
  fun tearDown() {
    Dispatchers.resetMain()
  }

  @Test
  fun themeModeStorageKeysParseCorrectly() {
    assertEquals(ThemeMode.DARK, ThemeMode.fromKey("dark"))
    assertEquals(ThemeMode.LIGHT, ThemeMode.fromKey("light"))
    assertEquals(ThemeMode.SYSTEM, ThemeMode.fromKey("system"))
    assertEquals(ThemeMode.DARK, ThemeMode.fromKey(null))
    assertEquals(ThemeMode.DARK, ThemeMode.fromKey("unknown"))
  }

  @Test
  fun supportedLanguagesIncludeRtlAndFullTranslations() {
    assertEquals(12, SupportedLanguages.all.size)
    assertTrue(SupportedLanguages.findByCode("ur").isRtl)
    assertTrue(SupportedLanguages.findByCode("ar").isRtl)
    assertFalse(SupportedLanguages.findByCode("en").isRtl)
    assertFalse(SupportedLanguages.findByCode("hi").isRtl)
    assertEquals("تسلیم AI", LocalizationProvider.forCode("ur").appName)
    assertEquals("तसलीम AI", LocalizationProvider.forCode("hi").appName)
    assertEquals("Tasleem AI", LocalizationProvider.forCode("en").appName)
    assertEquals("Inicio", LocalizationProvider.forCode("es").navHome)
    assertEquals("Accueil", LocalizationProvider.forCode("fr").navHome)
  }

  @Test
  fun specializedModesAndDocumentFormatsAreComplete() {
    assertEquals(10, SpecializedModes.all.size)
    assertEquals(10, SpecializedModes.all.map { it.id }.toSet().size)
    assertEquals("Coding Assistant", SpecializedModes.findById("coding").title)
    assertEquals("General Assistant", SpecializedModes.findById("nonexistent").title)

    assertEquals(6, SupportedDocumentFormats.size)
    assertTrue(SupportedDocumentFormats.all { it.maxSizeMb in 1..20 })
    assertEquals(7, DevelopmentRoadmap.size)
    assertEquals(PhaseStatus.COMPLETE, DevelopmentRoadmap[0].status)
    assertEquals(PhaseStatus.COMPLETE, DevelopmentRoadmap[1].status)
    assertEquals(PhaseStatus.COMPLETE, DevelopmentRoadmap[2].status)
    assertEquals(PhaseStatus.COMPLETE, DevelopmentRoadmap[3].status)
    assertEquals(PhaseStatus.COMPLETE, DevelopmentRoadmap[4].status)
    assertEquals(PhaseStatus.COMPLETE, DevelopmentRoadmap[5].status)
    assertEquals(PhaseStatus.NEXT, DevelopmentRoadmap[6].status)
  }

  @Test
  fun mainViewModelUpdatesPreferencesAndLocalizationState() = runTest {
    val store = FakePreferencesStore()
    val vm = MainViewModel(store)
    val job = backgroundScope.launch { vm.uiState.collect {} }

    advanceUntilIdle()
    assertTrue(vm.uiState.value.isLoaded)
    assertEquals(ThemeMode.DARK, vm.uiState.value.preferences.themeMode)

    vm.toggleDarkLightTheme(currentlyDark = true)
    vm.setLanguageCode("ur")
    vm.setVoiceSpeed(2.5f)
    vm.setMemoryConsentEnabled(false)
    vm.completeOnboarding()
    advanceUntilIdle()

    val state = vm.uiState.first { it.currentLanguage.code == "ur" }
    assertEquals(ThemeMode.LIGHT, state.preferences.themeMode)
    assertTrue(state.currentLanguage.isRtl)
    assertEquals("تسلیم AI", state.strings.appName)
    assertEquals(2.0f, state.preferences.voiceSpeed, 0.001f)
    assertFalse(state.preferences.memoryConsentEnabled)
    assertTrue(state.preferences.hasCompletedOnboarding)
    job.cancel()
  }

  @Test
  fun chatViewModelOnlineStreamingPersistsContextFeedbackAndRegeneration() = runTest {
    val repo = InMemoryChatRepository()
    val ai = FakeAiClient()
    val network = MutableNetworkMonitor(true)
    val vm = ChatViewModel(repo, ai, network, initialConversationId = null, initialModeId = "coding")
    val job = backgroundScope.launch { vm.uiState.collect {} }

    advanceUntilIdle()
    vm.sendOrEditPrompt("Explain Kotlin Flow")
    advanceUntilIdle()

    val afterFirst = vm.uiState.value
    assertEquals(2, afterFirst.messages.size)
    assertEquals(MessageRole.USER, afterFirst.messages[0].roleEnum)
    assertEquals(MessageRole.MODEL, afterFirst.messages[1].roleEnum)
    assertEquals("gemini-4-hydrogen", afterFirst.messages[1].modelUsed)
    assertTrue(afterFirst.streamState is StreamUiState.Idle)

    // Test feedback persistence
    val modelMsgId = afterFirst.messages[1].id
    vm.setFeedback(modelMsgId, MessageFeedback.UP)
    advanceUntilIdle()
    assertEquals(MessageFeedback.UP, vm.uiState.value.messages[1].feedbackEnum)

    // Test regeneration keeps user message and replaces model reply
    ai.nextReply = "Updated Kotlin Flow explanation"
    vm.regenerateLastResponse()
    advanceUntilIdle()
    assertEquals(2, vm.uiState.value.messages.size)
    assertEquals("Updated Kotlin Flow explanation", vm.uiState.value.messages[1].text)
    job.cancel()
  }

  @Test
  fun chatViewModelOfflineQueuesPromptAndAutoFlushesWhenOnline() = runTest {
    val repo = InMemoryChatRepository()
    val ai = FakeAiClient()
    val network = MutableNetworkMonitor(false)
    val vm = ChatViewModel(repo, ai, network, initialConversationId = null, initialModeId = "general")
    val job = backgroundScope.launch { vm.uiState.collect {} }

    advanceUntilIdle()
    vm.sendOrEditPrompt("Offline question for Gemini")
    advanceUntilIdle()

    // Should be queued offline, with zero AI calls made
    assertEquals(0, ai.callCount)
    assertEquals(1, vm.uiState.value.messages.size)
    assertEquals(MessageStatus.QUEUED_OFFLINE, vm.uiState.value.messages[0].statusEnum)

    // Come back online -> auto-flushes queued message to Gemini
    network.isOnline.value = true
    advanceUntilIdle()

    assertEquals(1, ai.callCount)
    assertEquals(2, vm.uiState.value.messages.size)
    assertEquals(MessageStatus.SENT, vm.uiState.value.messages[0].statusEnum)
    assertEquals(MessageRole.MODEL, vm.uiState.value.messages[1].roleEnum)
    job.cancel()
  }

  @Test
  fun chatViewModelStopGenerationSavesPartialStreamedResponse() = runTest {
    val repo = InMemoryChatRepository()
    val ai = FakeAiClient(streamDelayMs = 1_000L)
    val network = MutableNetworkMonitor(true)
    val vm = ChatViewModel(repo, ai, network, initialConversationId = null, initialModeId = "general")
    val job = backgroundScope.launch { vm.uiState.collect {} }

    advanceUntilIdle()
    vm.sendOrEditPrompt("Write a long essay")
    advanceTimeBy(150L)
    vm.stopGeneration(savePartial = true)
    advanceUntilIdle()

    val msgs = vm.uiState.value.messages
    assertEquals(2, msgs.size)
    assertEquals(MessageStatus.STOPPED_PARTIAL, msgs[1].statusEnum)
    assertTrue(msgs[1].text.isNotBlank())
    job.cancel()
  }

  @Test
  fun markdownParserHandlesHeadingsCodeTablesAndMath() {
    val sample = """
      # Summary
      Here is **bold** text and `inline`.

      ```kotlin
      val x = 42
      ```

      | Mode | Speed |
      | :--- | :--- |
      | Hydrogen | Fast |

      $$
      \int x \, dx = \frac{1}{2}x^2
      $$
    """.trimIndent()

    val blocks = MarkdownParser.parse(sample)
    assertTrue(blocks.any { it is MarkdownBlock.Heading && it.level == 1 })
    assertTrue(blocks.any { it is MarkdownBlock.CodeBlock && it.language == "kotlin" })
    assertTrue(blocks.any { it is MarkdownBlock.TableBlock && it.headers == listOf("Mode", "Speed") })
    assertTrue(blocks.any { it is MarkdownBlock.MathBlock })
    assertEquals("∫ x", MarkdownParser.formatMathSymbols("\\int x"))
  }

  @Test
  fun chatViewModelRecordsAiUsageTelemetryOnCompletion() = runTest {
    val repo = InMemoryChatRepository()
    val ai = FakeAiClient()
    val network = MutableNetworkMonitor(true)
    val vm = ChatViewModel(repo, ai, network, initialConversationId = null, initialModeId = "research")
    val job = backgroundScope.launch { vm.uiState.collect {} }

    advanceUntilIdle()
    vm.sendOrEditPrompt("Summarize quantum error correction")
    advanceUntilIdle()

    assertEquals(1, repo.recordedUsage.size)
    val usage = repo.recordedUsage.first()
    assertEquals("research", usage.first)
    assertEquals("gemini-4-hydrogen", usage.second)
    assertTrue(usage.third > 0)
    job.cancel()
  }

  @Test
  fun localChatRepositoryIsolatesUsersAndPreservesQueuedOfflineMessagesOnCloudMerge() = runTest {
    val dao = InMemoryChatDao()
    val userARepo = LocalChatRepository(dao = dao, ownerUid = "uid_alpha", cloudSync = null)
    val userBRepo = LocalChatRepository(dao = dao, ownerUid = "uid_beta", cloudSync = null)

    val convA = userARepo.createConversation("Alpha Chat", "coding")
    userBRepo.createConversation("Beta Chat", "general")

    assertEquals(1, userARepo.observeConversations().first().size)
    assertEquals("Alpha Chat", userARepo.observeConversations().first().first().title)
    assertEquals(1, userBRepo.observeConversations().first().size)
    assertEquals("Beta Chat", userBRepo.observeConversations().first().first().title)

    // Merge remote cloud conversations and ensure newer cloud wins while ownerUid stays scoped
    userARepo.mergeRemoteConversations(
      listOf(
        CloudConversation(
          id = convA.id,
          userId = "uid_alpha",
          title = "Alpha Chat (Cloud Renamed)",
          modeId = "coding",
          pinned = true,
          lastMessagePreview = "Synced preview",
          clientUpdatedAtMs = convA.updatedAt + 5_000L,
        )
      )
    )
    val mergedConvA = userARepo.getConversation(convA.id)!!
    assertEquals("Alpha Chat (Cloud Renamed)", mergedConvA.title)
    assertTrue(mergedConvA.isPinned)

    // Local queued offline message must NOT be overwritten by older/SENT cloud payload
    val queuedMsg = userARepo.addMessage(
      conversationId = convA.id,
      role = MessageRole.USER,
      text = "Pending offline prompt",
      status = MessageStatus.QUEUED_OFFLINE,
    )
    userARepo.mergeRemoteMessages(
      conversationId = convA.id,
      remote = listOf(
        CloudMessage(
          id = queuedMsg.id,
          userId = "uid_alpha",
          conversationId = convA.id,
          role = "USER",
          text = "Stale cloud copy",
          status = "SENT",
          clientCreatedAtMs = queuedMsg.createdAt,
        ),
        CloudMessage(
          id = "cloud_only_msg_1",
          userId = "uid_alpha",
          conversationId = convA.id,
          role = "MODEL",
          text = "Synced model reply",
          status = "SENT",
          clientCreatedAtMs = queuedMsg.createdAt + 100L,
        ),
      ),
    )

    val msgs = userARepo.getMessagesOnce(convA.id)
    assertEquals(2, msgs.size)
    assertEquals(MessageStatus.QUEUED_OFFLINE, msgs.first { it.id == queuedMsg.id }.statusEnum)
    assertEquals("Pending offline prompt", msgs.first { it.id == queuedMsg.id }.text)
    assertEquals("Synced model reply", msgs.first { it.id == "cloud_only_msg_1" }.text)
  }

  @Test
  fun voiceMarkdownStripperAndLanguageBcp47MappingWorkCorrectly() {
    val raw = "# Heading\nHere is **bold** and `code` plus ```kotlin\nval x = 1\n```"
    val spoken = stripMarkdownForSpeech(raw)
    assertFalse(spoken.contains("**"))
    assertFalse(spoken.contains("#"))
    assertFalse(spoken.contains("```"))
    assertTrue(spoken.contains("Heading"))
    assertTrue(spoken.contains("bold"))
    assertEquals("ur-PK", mapLanguageToBcp47("ur"))
    assertEquals("hi-IN", mapLanguageToBcp47("hi"))
    assertEquals("ar-SA", mapLanguageToBcp47("ar"))
    assertEquals("en-US", mapLanguageToBcp47("en"))
  }

  @Test
  fun voiceViewModelSubmitsPromptStreamsReplyAndSupportsInterrupt() = runTest {
    val voiceCtrl = FakeVoiceController()
    val ai = FakeAiClient()
    val network = MutableNetworkMonitor(true)
    val vm = VoiceViewModel(voiceCtrl, ai, network)
    val job = backgroundScope.launch { vm.uiState.collect {} }

    vm.syncVoiceSettings(
      voiceName = "Atlas",
      speechRate = 1.25f,
      language = SupportedLanguages.findByCode("hi"),
      autoDetect = true,
    )
    assertEquals("Atlas", voiceCtrl.lastConfiguredVoice)
    assertEquals(1.25f, voiceCtrl.lastConfiguredRate, 0.001f)

    vm.submitPrompt("Give me a quick study tip")
    advanceUntilIdle()

    val state = vm.uiState.value
    assertEquals(2, state.turns.size)
    assertEquals(MessageRole.USER, state.turns[0].role)
    assertEquals(MessageRole.MODEL, state.turns[1].role)
    assertTrue(voiceCtrl.spokenTexts.contains(ai.nextReply))
    assertTrue(voiceCtrl.isSpeaking.value)

    vm.interruptSpeechAndGeneration()
    advanceUntilIdle()
    assertFalse(voiceCtrl.isSpeaking.value)
    job.cancel()
  }

  @Test
  fun imageStudioViewModelTracksTasksAndValidatesEmptySelection() = runTest {
    val vision = FakeVisionClient()
    val network = MutableNetworkMonitor(true)
    val vm = ImageStudioViewModel(vision, network)
    val job = backgroundScope.launch { vm.uiState.collect {} }

    advanceUntilIdle()
    assertEquals(VisionTask.UNDERSTAND, vm.uiState.value.selectedTask)

    vm.selectTask(VisionTask.OCR)
    vm.updateCustomPrompt("Extract invoice total")
    advanceUntilIdle()
    assertEquals(VisionTask.OCR, vm.uiState.value.selectedTask)
    assertEquals("Extract invoice total", vm.uiState.value.customPrompt)

    vm.analyzeImages()
    advanceUntilIdle()
    assertTrue(vm.uiState.value.streamState is StreamUiState.Error)

    vm.clearError()
    advanceUntilIdle()
    assertTrue(vm.uiState.value.streamState is StreamUiState.Idle)
    job.cancel()
  }

  @Test
  fun documentParserHelperResolvesExtensionsAndParsesTextAndCsv() {
    assertEquals("PDF", DocumentParserHelper.resolveExtension("report.pdf", ""))
    assertEquals("DOCX", DocumentParserHelper.resolveExtension("unknown", "application/vnd.openxmlformats-officedocument.wordprocessingml.document"))
    assertEquals("XLSX", DocumentParserHelper.resolveExtension("budget.xlsx", ""))
    assertEquals("PPTX", DocumentParserHelper.resolveExtension("slides.pptx", ""))
    assertEquals(null, DocumentParserHelper.resolveExtension("archive.exe", "application/octet-stream"))

    val txtValid = DocumentParserHelper.parsePlainText(
      uriString = "content://test/notes.txt",
      fileName = "notes.txt",
      extension = "TXT",
      mimeType = "text/plain",
      bytes = "Line 1\nLine 2".toByteArray(),
    )
    assertTrue(txtValid is DocumentValidationResult.Valid)
    assertEquals("Line 1\nLine 2", (txtValid as DocumentValidationResult.Valid).document.extractedText)

    val csvValid = DocumentParserHelper.parseCsvText(
      uriString = "content://test/data.csv",
      fileName = "data.csv",
      mimeType = "text/csv",
      bytes = "col1,col2\n1,2".toByteArray(),
    )
    assertTrue(csvValid is DocumentValidationResult.Valid)
    assertEquals("CSV", (csvValid as DocumentValidationResult.Valid).document.extension)

    val emptyCsv = DocumentParserHelper.parseCsvText(
      uriString = "content://test/empty.csv",
      fileName = "empty.csv",
      mimeType = "text/csv",
      bytes = "   \n ".toByteArray(),
    )
    assertTrue(emptyCsv is DocumentValidationResult.Invalid)
  }

  @Test
  fun documentStudioViewModelValidatesOfflineAndStreamsDocumentAnalysis() = runTest {
    val docClient = FakeDocumentClient()
    val network = MutableNetworkMonitor(false)
    val vm = DocumentStudioViewModel(docClient, network)
    val job = backgroundScope.launch { vm.uiState.collect {} }

    advanceUntilIdle()
    // No document selected -> error
    vm.analyzeDocument()
    advanceUntilIdle()
    assertTrue(vm.uiState.value.streamState is StreamUiState.Error)

    val parsed = ParsedDocument(
      uriString = "content://test/contract.txt",
      fileName = "contract.txt",
      extension = "TXT",
      mimeType = "text/plain",
      sizeBytes = 256L,
      extractedText = "Section 1: Payment due in 30 days.",
      previewSnippet = "Section 1: Payment due in 30 days.",
    )
    vm.setParsedDocumentForTest(parsed)
    vm.selectTask(DocumentTask.KEY_CLAUSES)
    vm.updateCustomQuestion("What is the payment deadline?")
    advanceUntilIdle()

    // Offline -> offline error
    vm.analyzeDocument()
    advanceUntilIdle()
    val offlineErr = vm.uiState.value.streamState as StreamUiState.Error
    assertTrue(offlineErr.isOffline)

    // Back online -> succeeds
    network.isOnline.value = true
    vm.clearError()
    vm.analyzeDocument()
    advanceUntilIdle()

    assertTrue(vm.uiState.value.streamState is StreamUiState.Idle)
    assertEquals("Payment due in 30 days [contract.txt]", vm.uiState.value.analysisResult)
    assertEquals("gemini-4-hydrogen", vm.uiState.value.modelUsed)
    job.cancel()
  }

  @Test
  fun researchViewModelStreamsGroundedSourcesFiltersDomainAndHandlesOffline() = runTest {
    val researchClient = FakeResearchClient()
    val network = MutableNetworkMonitor(false)
    val vm = ResearchViewModel(researchClient, network)
    val job = backgroundScope.launch { vm.uiState.collect {} }

    advanceUntilIdle()
    vm.runResearch("")
    advanceUntilIdle()
    assertTrue(vm.uiState.value.streamState is StreamUiState.Error)

    vm.updateQuery("Kotlin Multiplatform 2026")
    vm.selectMode(ResearchMode.COMPARE_SOURCES)
    vm.selectFilter(ResearchFilter.DOCS)
    advanceUntilIdle()

    // Offline check
    vm.runResearch()
    advanceUntilIdle()
    assertTrue((vm.uiState.value.streamState as StreamUiState.Error).isOffline)

    // Online run
    network.isOnline.value = true
    vm.clearError()
    vm.runResearch()
    advanceUntilIdle()

    val state = vm.uiState.value
    assertEquals(2, state.sources.size)
    assertEquals(listOf("kotlin multiplatform docs"), state.searchQueries)
    assertTrue(state.synthesisText.contains("Sourced Facts"))

    vm.updateSourceDomainFilter("kotlinlang")
    advanceUntilIdle()
    assertEquals(1, vm.uiState.value.filteredSources.size)
    assertEquals("kotlinlang.org", vm.uiState.value.filteredSources.first().domain)
    job.cancel()
  }

  @Test
  fun memoryGuardrailBlocksSensitiveDataAndAllowsPreferences() {
    assertTrue(MemoryGuardrail.inspect("My password is secret123") is MemoryGuardrailResult.Blocked)
    assertTrue(MemoryGuardrail.inspect("Here is my AIzaSyAbCdEfGhIjKlMnOpQrStUvWxYz12 token") is MemoryGuardrailResult.Blocked)
    assertTrue(MemoryGuardrail.inspect("Visa card 4111 2222 3333 4444") is MemoryGuardrailResult.Blocked)
    assertTrue(MemoryGuardrail.inspect("SSN 123-45-6789") is MemoryGuardrailResult.Blocked)
    assertTrue(MemoryGuardrail.inspect("Patient ID 9921 diagnosis report") is MemoryGuardrailResult.Blocked)

    assertEquals(MemoryGuardrailResult.Allowed, MemoryGuardrail.inspect("I prefer concise Kotlin Coroutines examples"))
    assertEquals(MemoryGuardrailResult.Allowed, MemoryGuardrail.inspect("Respond in bilingual English and Urdu"))
  }

  @Test
  fun memoryCandidateDetectorAndContextRetrieverRespectConsentAndPinning() {
    val safeCandidate = MemoryCandidateDetector.detectCandidate("Remember that I build Jetpack Compose apps", "coding")
    assertEquals("I build Jetpack Compose apps", safeCandidate?.content)
    assertEquals(MemoryCategory.CONTEXT, safeCandidate?.category)

    val blockedCandidate = MemoryCandidateDetector.detectCandidate("Remember my password is 998877", "general")
    assertEquals(null, blockedCandidate)

    val memories = listOf(
      CloudMemory(id = "unapproved", content = "Unapproved fact", category = "CONTEXT", approved = false, pinned = true),
      CloudMemory(id = "pinned_lang", content = "Respond in Urdu script", category = "LANGUAGE", approved = true, pinned = true, sourceModeId = "general", clientUpdatedAtMs = 100L),
      CloudMemory(id = "coding_match", content = "Use Kotlin Flow and Compose", category = "PREFERENCE", approved = true, pinned = false, sourceModeId = "coding", clientUpdatedAtMs = 200L),
      CloudMemory(id = "other", content = "Likes hiking on weekends", category = "CONTEXT", approved = true, pinned = false, sourceModeId = "general", clientUpdatedAtMs = 300L),
    )

    assertTrue(
      MemoryContextRetriever.selectRelevantMemories(
        memories = memories,
        prompt = "Explain Compose",
        modeId = "coding",
        consentEnabled = false,
      ).isEmpty()
    )

    val selected = MemoryContextRetriever.selectRelevantMemories(
      memories = memories,
      prompt = "Explain Kotlin Flow in Compose",
      modeId = "coding",
      consentEnabled = true,
      limit = 2,
    )
    assertEquals(2, selected.size)
    assertEquals("pinned_lang", selected[0].id)
    assertEquals("coding_match", selected[1].id)
    assertFalse(selected.any { it.id == "unapproved" })
  }

  @Test
  fun memoryAndModesViewModelAndChatViewModelRouteInstructionsAndConsentedMemory() = runTest {
    val syncRepo = InMemoryCloudSyncRepo()
    val memoryVm = MemoryAndModesViewModel("uid_test", syncRepo)
    val memJob = backgroundScope.launch { memoryVm.uiState.collect {} }

    advanceUntilIdle()
    assertFalse(memoryVm.saveMemory("My api_key is sk-1234567890abcdefghij", MemoryCategory.CONTEXT))
    advanceUntilIdle()
    assertTrue(memoryVm.uiState.value.guardrailWarning != null)

    assertTrue(memoryVm.saveMemory("Prefer Jetpack Compose M3 examples", MemoryCategory.PREFERENCE, sourceModeId = "coding", pinned = true))
    assertTrue(memoryVm.saveModeInstruction("coding", "Always add complexity notes", ResponseTone.CONCISE))
    advanceUntilIdle()

    val chatRepo = InMemoryChatRepository()
    val ai = FakeAiClient()
    val network = MutableNetworkMonitor(true)
    val chatVm = ChatViewModel(chatRepo, ai, network, initialConversationId = null, initialModeId = "coding")
    val chatJob = backgroundScope.launch { chatVm.uiState.collect {} }

    chatVm.syncMemoryAndModeContext(
      consentEnabled = true,
      approvedCount = memoryVm.uiState.value.approvedMemories.size,
      hasCustomModeInstruction = true,
      memoryProvider = { prompt, mId -> memoryVm.retrieveContextForChat(prompt, mId, consentEnabled = true) },
      modeProvider = { mId ->
        val custom = memoryVm.getModeCustomization(mId)
        custom?.customInstruction.orEmpty() to ResponseTone.fromKey(custom?.responseTone)
      },
    )

    chatVm.sendOrEditPrompt("Remember that I prefer sealed interfaces for state")
    advanceUntilIdle()

    assertEquals("Always add complexity notes", ai.lastCustomInstruction)
    assertEquals(ResponseTone.CONCISE, ai.lastResponseTone)
    assertTrue(ai.lastMemoryContext.any { it.contains("Jetpack Compose M3") })
    assertEquals("I prefer sealed interfaces for state", chatVm.uiState.value.pendingMemoryCandidate?.content)

    // Turning memory consent OFF omits memory context while keeping custom mode routing
    chatVm.syncMemoryAndModeContext(
      consentEnabled = false,
      approvedCount = memoryVm.uiState.value.approvedMemories.size,
      hasCustomModeInstruction = true,
      memoryProvider = { prompt, mId -> memoryVm.retrieveContextForChat(prompt, mId, consentEnabled = false) },
      modeProvider = { mId ->
        val custom = memoryVm.getModeCustomization(mId)
        custom?.customInstruction.orEmpty() to ResponseTone.fromKey(custom?.responseTone)
      },
    )
    chatVm.sendOrEditPrompt("Explain StateFlow")
    advanceUntilIdle()
    assertTrue(ai.lastMemoryContext.isEmpty())
    assertEquals("Always add complexity notes", ai.lastCustomInstruction)

    chatJob.cancel()
    memJob.cancel()
  }

  private class FakeDocumentClient : DocumentClient {
    override suspend fun streamAnalyzeDocument(
      document: ParsedDocument,
      task: DocumentTask,
      customQuestion: String,
      language: AppLanguage,
      onFirstToken: (String) -> Unit,
      onChunk: (String, String) -> Unit,
    ): DocumentStreamResult {
      val text = "Payment due in 30 days [${document.fileName}]"
      onFirstToken("gemini-4-hydrogen")
      onChunk(text, "gemini-4-hydrogen")
      return DocumentStreamResult(text, "gemini-4-hydrogen")
    }
  }

  private class FakeResearchClient : ResearchClient {
    override suspend fun streamResearch(
      query: String,
      mode: ResearchMode,
      filter: ResearchFilter,
      language: AppLanguage,
      onFirstToken: (String) -> Unit,
      onChunk: (String, String, List<String>, List<ResearchSource>) -> Unit,
    ): ResearchStreamResult {
      val queries = listOf("kotlin multiplatform docs")
      val sources = listOf(
        ResearchSource(1, "Kotlin Multiplatform Docs", "https://kotlinlang.org/docs/multiplatform.html", "kotlinlang.org"),
        ResearchSource(2, "Android KMP Guide", "https://developer.android.com/kotlin/multiplatform", "developer.android.com"),
      )
      val reply = "## Sourced Facts\nSupported officially [1][2]."
      onFirstToken("gemini-4-hydrogen")
      onChunk(reply, "gemini-4-hydrogen", queries, sources)
      return ResearchStreamResult(reply, "gemini-4-hydrogen", queries, sources)
    }
  }

  private class FakeVoiceController : VoiceController {
    override val isListening = MutableStateFlow(false)
    override val isSpeaking = MutableStateFlow(false)
    override val ttsReady = MutableStateFlow(true)
    override val partialTranscript = MutableStateFlow("")
    override val rmsLevel = MutableStateFlow(0f)
    override val speechAvailable: Boolean = true

    var lastConfiguredVoice: String = ""
    var lastConfiguredRate: Float = 1f
    val spokenTexts = mutableListOf<String>()

    override fun configureVoice(voiceName: String, speechRate: Float, language: AppLanguage) {
      lastConfiguredVoice = voiceName
      lastConfiguredRate = speechRate
    }

    override fun startListening(language: AppLanguage, onResult: (String) -> Unit, onError: (String) -> Unit) {
      isListening.value = true
    }

    override fun stopListening() {
      isListening.value = false
    }

    override fun speak(text: String, onDone: () -> Unit) {
      spokenTexts += text
      isSpeaking.value = true
    }

    override fun stopSpeaking() {
      isSpeaking.value = false
    }

    override fun release() {
      stopListening()
      stopSpeaking()
    }
  }

  private class FakeVisionClient : VisionClient {
    override suspend fun streamAnalyzeImages(
      images: List<Bitmap>,
      task: VisionTask,
      customPrompt: String,
      language: AppLanguage,
      onFirstToken: (String) -> Unit,
      onChunk: (String, String) -> Unit,
    ): VisionStreamResult {
      onFirstToken("gemini-4-hydrogen")
      onChunk("Extracted OCR result", "gemini-4-hydrogen")
      return VisionStreamResult("Extracted OCR result", "gemini-4-hydrogen")
    }
  }

  private class MutableNetworkMonitor(initial: Boolean) : NetworkMonitor {
    override val isOnline = MutableStateFlow(initial)
  }

  private class FakeAiClient(private val streamDelayMs: Long = 0L) : AiChatClient {
    var callCount = 0
    var nextReply = "Mocked test stream reply"
    var lastCustomInstruction: String = ""
    var lastResponseTone: ResponseTone = ResponseTone.BALANCED
    var lastMemoryContext: List<String> = emptyList()

    override suspend fun streamChatReply(
      mode: AiMode,
      language: AppLanguage,
      autoDetectLanguage: Boolean,
      history: List<ChatMessageEntity>,
      prompt: String,
      customModeInstruction: String,
      responseTone: ResponseTone,
      memoryContext: List<String>,
      onFirstToken: (String) -> Unit,
      onChunk: (String, String) -> Unit,
    ): GeminiStreamResult {
      callCount++
      lastCustomInstruction = customModeInstruction
      lastResponseTone = responseTone
      lastMemoryContext = memoryContext
      onFirstToken("gemini-4-hydrogen")
      onChunk(nextReply.take(8), "gemini-4-hydrogen")
      if (streamDelayMs > 0) delay(streamDelayMs)
      onChunk(nextReply, "gemini-4-hydrogen")
      return GeminiStreamResult(nextReply, "gemini-4-hydrogen")
    }
  }

  private class InMemoryCloudSyncRepo : CloudSyncRepository {
    private val memories = MutableStateFlow<List<CloudMemory>>(emptyList())
    private val modeInstructions = MutableStateFlow<List<CloudModeInstruction>>(emptyList())

    override fun observeUserProfile(userId: String): Flow<CloudUserProfile?> = flowOf(null)
    override fun observeUsageLogs(userId: String): Flow<List<CloudUsageLog>> = flowOf(emptyList())
    override fun observeConversations(userId: String): Flow<List<CloudConversation>> = flowOf(emptyList())
    override fun observeMessages(userId: String, conversationId: String): Flow<List<CloudMessage>> = flowOf(emptyList())
    override suspend fun upsertUserProfileOnLogin(user: AuthUser, preferredLanguage: String, preferredTheme: String) = Result.success(Unit)
    override suspend fun syncUserPreferences(userId: String, preferredLanguage: String, preferredTheme: String) = Result.success(Unit)
    override suspend fun createConversation(userId: String, conversation: ConversationEntity) = Result.success(Unit)
    override suspend fun updateConversationPartial(userId: String, conversationId: String, title: String?, modeId: String?, pinned: Boolean?, lastMessagePreview: String?, clientUpdatedAtMs: Long) = Result.success(Unit)
    override suspend fun deleteConversation(userId: String, conversationId: String) = Result.success(Unit)
    override suspend fun createMessage(userId: String, message: ChatMessageEntity) = Result.success(Unit)
    override suspend fun updateMessagePartial(userId: String, conversationId: String, messageId: String, text: String?, status: String?, feedback: String?, modelUsed: String?, errorMessage: String?) = Result.success(Unit)
    override suspend fun deleteMessage(userId: String, conversationId: String, messageId: String) = Result.success(Unit)
    override suspend fun logAiUsage(userId: String, modeId: String, modelUsed: String, promptChars: Int, responseChars: Int) = Result.success(Unit)

    override fun observeMemories(userId: String): Flow<List<CloudMemory>> = memories
    override suspend fun saveMemory(
      userId: String,
      memoryId: String?,
      content: String,
      category: MemoryCategory,
      sourceModeId: String,
      pinned: Boolean,
      approved: Boolean,
    ): Result<String> {
      val id = memoryId ?: UUID.randomUUID().toString()
      val item = CloudMemory(
        id = id,
        userId = userId,
        content = content,
        category = category.name,
        sourceModeId = sourceModeId,
        pinned = pinned,
        approved = approved,
        clientUpdatedAtMs = System.currentTimeMillis(),
      )
      memories.value = memories.value.filterNot { it.id == id } + item
      return Result.success(id)
    }

    override suspend fun updateMemory(
      userId: String,
      memoryId: String,
      content: String?,
      category: MemoryCategory?,
      pinned: Boolean?,
      approved: Boolean?,
    ): Result<Unit> {
      memories.value = memories.value.map { mem ->
        if (mem.id == memoryId) mem.copy(
          content = content ?: mem.content,
          category = category?.name ?: mem.category,
          pinned = pinned ?: mem.pinned,
          approved = approved ?: mem.approved,
        ) else mem
      }
      return Result.success(Unit)
    }

    override suspend fun deleteMemory(userId: String, memoryId: String): Result<Unit> {
      memories.value = memories.value.filterNot { it.id == memoryId }
      return Result.success(Unit)
    }

    override fun observeModeInstructions(userId: String): Flow<List<CloudModeInstruction>> = modeInstructions
    override suspend fun upsertModeInstruction(
      userId: String,
      modeId: String,
      customInstruction: String,
      responseTone: ResponseTone,
    ): Result<Unit> {
      val entry = CloudModeInstruction(
        id = modeId,
        userId = userId,
        modeId = modeId,
        customInstruction = customInstruction,
        responseTone = responseTone.name,
        clientUpdatedAtMs = System.currentTimeMillis(),
      )
      modeInstructions.value = modeInstructions.value.filterNot { it.modeId == modeId } + entry
      return Result.success(Unit)
    }

    override suspend fun deleteModeInstruction(userId: String, modeId: String): Result<Unit> {
      modeInstructions.value = modeInstructions.value.filterNot { it.modeId == modeId }
      return Result.success(Unit)
    }
  }

  private class InMemoryChatRepository : ChatRepository {
    private val conversations = MutableStateFlow<List<ConversationEntity>>(emptyList())
    private val messages = MutableStateFlow<List<ChatMessageEntity>>(emptyList())
    private var clock = 1000L

    override fun observeConversations(): Flow<List<ConversationEntity>> = conversations
    override fun observeConversation(conversationId: String): Flow<ConversationEntity?> =
      conversations.map { list -> list.firstOrNull { it.id == conversationId } }
    override fun observeMessages(conversationId: String): Flow<List<ChatMessageEntity>> =
      messages.map { list -> list.filter { it.conversationId == conversationId }.sortedBy { it.createdAt } }
    override suspend fun getConversation(conversationId: String): ConversationEntity? =
      conversations.value.firstOrNull { it.id == conversationId }
    override suspend fun getMessagesOnce(conversationId: String): List<ChatMessageEntity> =
      messages.value.filter { it.conversationId == conversationId }.sortedBy { it.createdAt }
    override suspend fun getQueuedMessages(conversationId: String): List<ChatMessageEntity> =
      messages.value.filter { it.conversationId == conversationId && it.statusEnum == MessageStatus.QUEUED_OFFLINE }

    override suspend fun createConversation(title: String, modeId: String): ConversationEntity {
      val conv = ConversationEntity(id = UUID.randomUUID().toString(), title = title, modeId = modeId)
      conversations.value = listOf(conv) + conversations.value
      return conv
    }

    override suspend fun renameConversation(conversationId: String, title: String) {
      conversations.value = conversations.value.map {
        if (it.id == conversationId) it.copy(title = title) else it
      }
    }

    override suspend fun setPinned(conversationId: String, pinned: Boolean) {
      conversations.value = conversations.value.map {
        if (it.id == conversationId) it.copy(isPinned = pinned) else it
      }
    }

    override suspend fun updateConversationMode(conversationId: String, modeId: String) {
      conversations.value = conversations.value.map {
        if (it.id == conversationId) it.copy(modeId = modeId) else it
      }
    }

    override suspend fun deleteConversation(conversationId: String) {
      conversations.value = conversations.value.filterNot { it.id == conversationId }
      messages.value = messages.value.filterNot { it.conversationId == conversationId }
    }

    override suspend fun addMessage(
      conversationId: String,
      role: MessageRole,
      text: String,
      status: MessageStatus,
      modelUsed: String,
      errorMessage: String?,
      createdAt: Long,
    ): ChatMessageEntity {
      val ts = ++clock
      val msg = ChatMessageEntity(
        id = UUID.randomUUID().toString(),
        conversationId = conversationId,
        role = role.name,
        text = text,
        status = status.name,
        modelUsed = modelUsed,
        errorMessage = errorMessage,
        createdAt = ts,
      )
      messages.value = messages.value + msg
      return msg
    }

    override suspend fun updateMessageStatus(messageId: String, status: MessageStatus, errorMessage: String?) {
      messages.value = messages.value.map {
        if (it.id == messageId) it.copy(status = status.name, errorMessage = errorMessage) else it
      }
    }

    override suspend fun updateMessageTextAndStatus(messageId: String, text: String, status: MessageStatus) {
      messages.value = messages.value.map {
        if (it.id == messageId) it.copy(text = text, status = status.name, errorMessage = null) else it
      }
    }

    override suspend fun updateMessageFeedback(messageId: String, feedback: MessageFeedback) {
      messages.value = messages.value.map {
        if (it.id == messageId) it.copy(feedback = feedback.name) else it
      }
    }

    override suspend fun deleteMessagesFrom(conversationId: String, fromTimestamp: Long) {
      messages.value = messages.value.filterNot { it.conversationId == conversationId && it.createdAt >= fromTimestamp }
    }

    val recordedUsage = mutableListOf<Triple<String, String, Int>>()

    override suspend fun deleteMessage(messageId: String) {
      messages.value = messages.value.filterNot { it.id == messageId }
    }

    override suspend fun recordAiUsage(modeId: String, modelUsed: String, promptChars: Int, responseChars: Int) {
      recordedUsage += Triple(modeId, modelUsed, promptChars + responseChars)
    }
  }

  private class InMemoryChatDao : ChatDao {
    private val convs = MutableStateFlow<List<ConversationEntity>>(emptyList())
    private val msgs = MutableStateFlow<List<ChatMessageEntity>>(emptyList())

    override fun observeConversationsForUser(ownerUid: String): Flow<List<ConversationEntity>> =
      convs.map { list -> list.filter { it.ownerUid == ownerUid }.sortedWith(compareByDescending<ConversationEntity> { it.isPinned }.thenByDescending { it.updatedAt }) }

    override suspend fun getConversationsOnceForUser(ownerUid: String): List<ConversationEntity> =
      convs.value.filter { it.ownerUid == ownerUid }

    override suspend fun claimLegacyConversations(ownerUid: String) {
      convs.value = convs.value.map { if (it.ownerUid.isEmpty()) it.copy(ownerUid = ownerUid) else it }
    }

    override fun observeConversation(conversationId: String): Flow<ConversationEntity?> =
      convs.map { list -> list.firstOrNull { it.id == conversationId } }

    override suspend fun getConversationById(conversationId: String): ConversationEntity? =
      convs.value.firstOrNull { it.id == conversationId }

    override fun observeMessages(conversationId: String): Flow<List<ChatMessageEntity>> =
      msgs.map { list -> list.filter { it.conversationId == conversationId }.sortedBy { it.createdAt } }

    override suspend fun getMessagesOnce(conversationId: String): List<ChatMessageEntity> =
      msgs.value.filter { it.conversationId == conversationId }.sortedBy { it.createdAt }

    override suspend fun getQueuedMessages(conversationId: String): List<ChatMessageEntity> =
      msgs.value.filter { it.conversationId == conversationId && it.status == MessageStatus.QUEUED_OFFLINE.name }

    override suspend fun upsertConversation(conversation: ConversationEntity) {
      convs.value = convs.value.filterNot { it.id == conversation.id } + conversation
    }

    override suspend fun upsertConversations(conversations: List<ConversationEntity>) {
      val incomingIds = conversations.map { it.id }.toSet()
      convs.value = convs.value.filterNot { it.id in incomingIds } + conversations
    }

    override suspend fun upsertMessage(message: ChatMessageEntity) {
      msgs.value = msgs.value.filterNot { it.id == message.id } + message
    }

    override suspend fun upsertMessages(messages: List<ChatMessageEntity>) {
      val incomingIds = messages.map { it.id }.toSet()
      msgs.value = msgs.value.filterNot { it.id in incomingIds } + messages
    }

    override suspend fun renameConversation(conversationId: String, title: String, updatedAt: Long) {
      convs.value = convs.value.map { if (it.id == conversationId) it.copy(title = title, updatedAt = updatedAt) else it }
    }

    override suspend fun setPinned(conversationId: String, pinned: Boolean) {
      convs.value = convs.value.map { if (it.id == conversationId) it.copy(isPinned = pinned) else it }
    }

    override suspend fun updateMode(conversationId: String, modeId: String) {
      convs.value = convs.value.map { if (it.id == conversationId) it.copy(modeId = modeId) else it }
    }

    override suspend fun updatePreview(conversationId: String, preview: String, updatedAt: Long) {
      convs.value = convs.value.map { if (it.id == conversationId) it.copy(lastMessagePreview = preview, updatedAt = updatedAt) else it }
    }

    override suspend fun updateFeedback(messageId: String, feedback: String) {
      msgs.value = msgs.value.map { if (it.id == messageId) it.copy(feedback = feedback) else it }
    }

    override suspend fun updateMessageStatus(messageId: String, status: String, errorMessage: String?) {
      msgs.value = msgs.value.map { if (it.id == messageId) it.copy(status = status, errorMessage = errorMessage) else it }
    }

    override suspend fun updateMessageTextAndStatus(messageId: String, text: String, status: String) {
      msgs.value = msgs.value.map { if (it.id == messageId) it.copy(text = text, status = status, errorMessage = null) else it }
    }

    override suspend fun deleteMessagesFrom(conversationId: String, fromTimestamp: Long) {
      msgs.value = msgs.value.filterNot { it.conversationId == conversationId && it.createdAt >= fromTimestamp }
    }

    override suspend fun deleteMessageById(messageId: String) {
      msgs.value = msgs.value.filterNot { it.id == messageId }
    }

    override suspend fun deleteConversation(conversationId: String) {
      convs.value = convs.value.filterNot { it.id == conversationId }
      msgs.value = msgs.value.filterNot { it.conversationId == conversationId }
    }
  }

  private class FakePreferencesStore : PreferencesStore {
    private val state = MutableStateFlow(UserPreferences())
    override val preferencesFlow: Flow<UserPreferences> = state
    override suspend fun setThemeMode(mode: ThemeMode) { state.value = state.value.copy(themeMode = mode) }
    override suspend fun setLanguageCode(code: String) { state.value = state.value.copy(languageCode = code) }
    override suspend fun setAutoDetectLanguage(enabled: Boolean) { state.value = state.value.copy(autoDetectLanguage = enabled) }
    override suspend fun setOnboardingCompleted(completed: Boolean) { state.value = state.value.copy(hasCompletedOnboarding = completed) }
    override suspend fun setSelectedVoice(voice: String) { state.value = state.value.copy(selectedVoice = voice) }
    override suspend fun setVoiceSpeed(speed: Float) { state.value = state.value.copy(voiceSpeed = speed.coerceIn(0.5f, 2.0f)) }
    override suspend fun setMemoryConsentEnabled(enabled: Boolean) { state.value = state.value.copy(memoryConsentEnabled = enabled) }
  }
}
