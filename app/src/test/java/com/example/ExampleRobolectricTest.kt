package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.core.ai.AiChatClient
import com.example.core.ai.GeminiStreamResult
import com.example.core.auth.AuthController
import com.example.core.auth.AuthUser
import com.example.core.data.ChatRepository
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
import com.example.core.memory.MemoryCategory
import com.example.core.memory.ResponseTone
import com.example.core.model.AiMode
import com.example.core.model.DevelopmentRoadmap
import com.example.core.model.SpecializedModes
import com.example.core.network.NetworkMonitor
import com.example.core.preferences.ThemeMode
import com.example.core.preferences.UserPreferences
import com.example.core.research.ResearchClient
import com.example.core.research.ResearchFilter
import com.example.core.research.ResearchMode
import com.example.core.research.ResearchSource
import com.example.core.research.ResearchStreamResult
import com.example.core.research.extractDomainFromUrl
import com.example.core.state.AppUiState
import com.example.core.vision.VisionClient
import com.example.core.vision.VisionStreamResult
import com.example.core.vision.VisionTask
import com.example.core.voice.VoiceController
import com.example.ui.navigation.TasleemApp
import com.example.ui.navigation.TasleemRoutes
import com.example.ui.theme.TasleemTheme
import android.graphics.Bitmap
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xxhdpi")
class ExampleRobolectricTest {

  @get:Rule
  val composeTestRule = createComposeRule()

  @Test
  fun appNameResourceMatchesTasleemAi() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    assertEquals("Tasleem AI", context.getString(R.string.app_name))
  }

  @Test
  fun rtlLanguagesAreCorrectlyMarkedAndTranslated() {
    val urdu = SupportedLanguages.findByCode("ur")
    val arabic = SupportedLanguages.findByCode("ar")
    val hindi = SupportedLanguages.findByCode("hi")
    val english = SupportedLanguages.findByCode("en")

    assertTrue(urdu.isRtl)
    assertTrue(arabic.isRtl)
    assertFalse(hindi.isRtl)
    assertFalse(english.isRtl)

    assertEquals("تسلیم AI", LocalizationProvider.forCode("ur").appName)
    assertEquals("तसलीम AI", LocalizationProvider.forCode("hi").appName)
    assertEquals("Tasleem AI", LocalizationProvider.forCode("en").appName)
  }

  @Test
  fun specializedModesAndRoadmapCountsAreComplete() {
    assertEquals(10, SpecializedModes.all.size)
    assertEquals(10, SpecializedModes.all.map { it.id }.toSet().size)
    assertEquals(7, DevelopmentRoadmap.size)
    assertEquals("Coding Assistant", SpecializedModes.findById("coding").title)
    assertEquals("General Assistant", SpecializedModes.findById("unknown").title)
  }

  @Test
  fun unauthenticatedUserRoutesToGoogleSignInScreen() {
    val state = AppUiState(isLoaded = true, preferences = UserPreferences(hasCompletedOnboarding = true))
    composeTestRule.setContent {
      TasleemTheme(themeMode = ThemeMode.DARK) {
        TasleemApp(
          uiState = state,
          authController = FakeAuthController(null),
          chatDao = null,
          cloudSyncRepository = FakeCloudSyncRepository(),
          aiChatClient = FakeAiChatClient(),
          networkMonitor = FakeNetworkMonitor(true),
          onSelectTheme = {},
          onToggleDarkLight = {},
          onSelectLanguage = {},
          onToggleAutoDetectLanguage = {},
          onCompleteOnboarding = {},
          onResetOnboarding = {},
          onSelectVoice = {},
          onChangeVoiceSpeed = {},
          onToggleMemoryConsent = {},
          chatRepositoryOverride = FakeChatRepository(),
          visionClientOverride = FakeVisionClient(),
          voiceControllerOverride = FakeVoiceController(),
          documentClientOverride = FakeDocumentClient(),
          researchClientOverride = FakeResearchClient(),
          startDestination = TasleemRoutes.AUTH,
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("auth_google_button").assertIsDisplayed()
  }

  @Test
  fun bottomNavigationSwitchesBetweenCoreTabs() {
    val state = AppUiState(isLoaded = true, preferences = UserPreferences(hasCompletedOnboarding = true))
    val fakeUser = AuthUser(
      uid = "user_test_1",
      displayName = "Tasleem Tester",
      email = "tester@example.com",
      photoUrl = null,
    )
    composeTestRule.setContent {
      TasleemTheme(themeMode = ThemeMode.DARK) {
        TasleemApp(
          uiState = state,
          authController = FakeAuthController(fakeUser),
          chatDao = null,
          cloudSyncRepository = FakeCloudSyncRepository(),
          aiChatClient = FakeAiChatClient(),
          networkMonitor = FakeNetworkMonitor(true),
          onSelectTheme = {},
          onToggleDarkLight = {},
          onSelectLanguage = {},
          onToggleAutoDetectLanguage = {},
          onCompleteOnboarding = {},
          onResetOnboarding = {},
          onSelectVoice = {},
          onChangeVoiceSpeed = {},
          onToggleMemoryConsent = {},
          chatRepositoryOverride = FakeChatRepository(),
          visionClientOverride = FakeVisionClient(),
          voiceControllerOverride = FakeVoiceController(),
          documentClientOverride = FakeDocumentClient(),
          researchClientOverride = FakeResearchClient(),
          startDestination = TasleemRoutes.HOME,
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("home_ask_card").assertIsDisplayed()

    composeTestRule.onNodeWithTag("nav_tab_explore").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("10 SPECIALIZED MODES").assertIsDisplayed()

    composeTestRule.onNodeWithTag("nav_tab_library").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("library_memory_row").assertIsDisplayed()

    composeTestRule.onNodeWithTag("nav_tab_profile").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("profile_settings_row").assertIsDisplayed()
  }

  @Test
  fun homeNavigatesToVoiceStudioWithMicAndLiveControls() {
    val state = AppUiState(isLoaded = true, preferences = UserPreferences(hasCompletedOnboarding = true))
    val fakeUser = AuthUser("user_test_1", "Tasleem Tester", "tester@example.com", null)
    composeTestRule.setContent {
      TasleemTheme(themeMode = ThemeMode.DARK) {
        TasleemApp(
          uiState = state,
          authController = FakeAuthController(fakeUser),
          chatDao = null,
          cloudSyncRepository = FakeCloudSyncRepository(),
          aiChatClient = FakeAiChatClient(),
          networkMonitor = FakeNetworkMonitor(true),
          onSelectTheme = {},
          onToggleDarkLight = {},
          onSelectLanguage = {},
          onToggleAutoDetectLanguage = {},
          onCompleteOnboarding = {},
          onResetOnboarding = {},
          onSelectVoice = {},
          onChangeVoiceSpeed = {},
          onToggleMemoryConsent = {},
          chatRepositoryOverride = FakeChatRepository(),
          visionClientOverride = FakeVisionClient(),
          voiceControllerOverride = FakeVoiceController(),
          documentClientOverride = FakeDocumentClient(),
          researchClientOverride = FakeResearchClient(),
          startDestination = TasleemRoutes.HOME,
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("home_studio_voice").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("voice_mic_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("voice_live_mode_switch").assertIsDisplayed()
  }

  @Test
  fun homeNavigatesToImageStudioWithCameraAndPhotoPicker() {
    val state = AppUiState(isLoaded = true, preferences = UserPreferences(hasCompletedOnboarding = true))
    val fakeUser = AuthUser("user_test_1", "Tasleem Tester", "tester@example.com", null)
    composeTestRule.setContent {
      TasleemTheme(themeMode = ThemeMode.DARK) {
        TasleemApp(
          uiState = state,
          authController = FakeAuthController(fakeUser),
          chatDao = null,
          cloudSyncRepository = FakeCloudSyncRepository(),
          aiChatClient = FakeAiChatClient(),
          networkMonitor = FakeNetworkMonitor(true),
          onSelectTheme = {},
          onToggleDarkLight = {},
          onSelectLanguage = {},
          onToggleAutoDetectLanguage = {},
          onCompleteOnboarding = {},
          onResetOnboarding = {},
          onSelectVoice = {},
          onChangeVoiceSpeed = {},
          onToggleMemoryConsent = {},
          chatRepositoryOverride = FakeChatRepository(),
          visionClientOverride = FakeVisionClient(),
          voiceControllerOverride = FakeVoiceController(),
          documentClientOverride = FakeDocumentClient(),
          researchClientOverride = FakeResearchClient(),
          startDestination = TasleemRoutes.HOME,
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("home_studio_image").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("image_camera_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("image_gallery_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("vision_task_ocr").assertIsDisplayed()
  }

  @Test
  fun homeNavigatesToDocumentStudioWithSafPicker() {
    val state = AppUiState(isLoaded = true, preferences = UserPreferences(hasCompletedOnboarding = true))
    val fakeUser = AuthUser("user_test_1", "Tasleem Tester", "tester@example.com", null)
    composeTestRule.setContent {
      TasleemTheme(themeMode = ThemeMode.DARK) {
        TasleemApp(
          uiState = state,
          authController = FakeAuthController(fakeUser),
          chatDao = null,
          cloudSyncRepository = FakeCloudSyncRepository(),
          aiChatClient = FakeAiChatClient(),
          networkMonitor = FakeNetworkMonitor(true),
          onSelectTheme = {},
          onToggleDarkLight = {},
          onSelectLanguage = {},
          onToggleAutoDetectLanguage = {},
          onCompleteOnboarding = {},
          onResetOnboarding = {},
          onSelectVoice = {},
          onChangeVoiceSpeed = {},
          onToggleMemoryConsent = {},
          chatRepositoryOverride = FakeChatRepository(),
          visionClientOverride = FakeVisionClient(),
          voiceControllerOverride = FakeVoiceController(),
          documentClientOverride = FakeDocumentClient(),
          researchClientOverride = FakeResearchClient(),
          startDestination = TasleemRoutes.HOME,
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("home_studio_docs").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("doc_pick_button").assertIsDisplayed()
  }

  @Test
  fun homeNavigatesToResearchWorkspaceWithSearchAndFilters() {
    val state = AppUiState(isLoaded = true, preferences = UserPreferences(hasCompletedOnboarding = true))
    val fakeUser = AuthUser("user_test_1", "Tasleem Tester", "tester@example.com", null)
    composeTestRule.setContent {
      TasleemTheme(themeMode = ThemeMode.DARK) {
        TasleemApp(
          uiState = state,
          authController = FakeAuthController(fakeUser),
          chatDao = null,
          cloudSyncRepository = FakeCloudSyncRepository(),
          aiChatClient = FakeAiChatClient(),
          networkMonitor = FakeNetworkMonitor(true),
          onSelectTheme = {},
          onToggleDarkLight = {},
          onSelectLanguage = {},
          onToggleAutoDetectLanguage = {},
          onCompleteOnboarding = {},
          onResetOnboarding = {},
          onSelectVoice = {},
          onChangeVoiceSpeed = {},
          onToggleMemoryConsent = {},
          chatRepositoryOverride = FakeChatRepository(),
          visionClientOverride = FakeVisionClient(),
          voiceControllerOverride = FakeVoiceController(),
          documentClientOverride = FakeDocumentClient(),
          researchClientOverride = FakeResearchClient(),
          startDestination = TasleemRoutes.HOME,
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("home_studio_research").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("research_query_input").assertIsDisplayed()
    composeTestRule.onNodeWithTag("research_mode_compare_sources").assertIsDisplayed()
    composeTestRule.onNodeWithTag("research_filter_academic").assertIsDisplayed()
  }

  @Test
  fun libraryNavigatesToPersonalMemoryEnforcesGuardrailAndSavesValidMemory() {
    val state = AppUiState(isLoaded = true, preferences = UserPreferences(hasCompletedOnboarding = true))
    val fakeUser = AuthUser("user_test_1", "Tasleem Tester", "tester@example.com", null)
    composeTestRule.setContent {
      TasleemTheme(themeMode = ThemeMode.DARK) {
        TasleemApp(
          uiState = state,
          authController = FakeAuthController(fakeUser),
          chatDao = null,
          cloudSyncRepository = FakeCloudSyncRepository(),
          aiChatClient = FakeAiChatClient(),
          networkMonitor = FakeNetworkMonitor(true),
          onSelectTheme = {},
          onToggleDarkLight = {},
          onSelectLanguage = {},
          onToggleAutoDetectLanguage = {},
          onCompleteOnboarding = {},
          onResetOnboarding = {},
          onSelectVoice = {},
          onChangeVoiceSpeed = {},
          onToggleMemoryConsent = {},
          chatRepositoryOverride = FakeChatRepository(),
          visionClientOverride = FakeVisionClient(),
          voiceControllerOverride = FakeVoiceController(),
          documentClientOverride = FakeDocumentClient(),
          researchClientOverride = FakeResearchClient(),
          startDestination = TasleemRoutes.LIBRARY,
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("library_memory_row").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("memory_consent_switch").assertIsDisplayed()
    composeTestRule.onNodeWithTag("memory_add_button").performClick()
    composeTestRule.waitForIdle()

    // Attempt sensitive password entry -> guardrail blocks inline inside dialog
    composeTestRule.onNodeWithTag("memory_dialog_input").performTextInput("My password is secret123")
    composeTestRule.onNodeWithTag("memory_dialog_save").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("memory_dialog_error").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("Blocked by privacy guardrail", substring = true).assertIsDisplayed()

    // Replace via new dialog with valid learning preference
    composeTestRule.onNodeWithText("Cancel").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("memory_add_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("memory_dialog_input").performTextInput("Use Kotlin Coroutines in code samples")
    composeTestRule.onNodeWithTag("memory_dialog_save").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Use Kotlin Coroutines in code samples").assertIsDisplayed()
  }

  @Test
  fun exploreModeOpensCustomizationDialogAndSavesToneInstruction() {
    val state = AppUiState(isLoaded = true, preferences = UserPreferences(hasCompletedOnboarding = true))
    val fakeUser = AuthUser("user_test_1", "Tasleem Tester", "tester@example.com", null)
    composeTestRule.setContent {
      TasleemTheme(themeMode = ThemeMode.DARK) {
        TasleemApp(
          uiState = state,
          authController = FakeAuthController(fakeUser),
          chatDao = null,
          cloudSyncRepository = FakeCloudSyncRepository(),
          aiChatClient = FakeAiChatClient(),
          networkMonitor = FakeNetworkMonitor(true),
          onSelectTheme = {},
          onToggleDarkLight = {},
          onSelectLanguage = {},
          onToggleAutoDetectLanguage = {},
          onCompleteOnboarding = {},
          onResetOnboarding = {},
          onSelectVoice = {},
          onChangeVoiceSpeed = {},
          onToggleMemoryConsent = {},
          chatRepositoryOverride = FakeChatRepository(),
          visionClientOverride = FakeVisionClient(),
          voiceControllerOverride = FakeVoiceController(),
          documentClientOverride = FakeDocumentClient(),
          researchClientOverride = FakeResearchClient(),
          startDestination = TasleemRoutes.EXPLORE,
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("explore_customize_general").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("mode_tone_concise").performClick()
    composeTestRule.onNodeWithTag("mode_custom_instruction_input").performTextInput("Keep answers in 3 concise bullets")
    composeTestRule.onNodeWithTag("mode_custom_save_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Custom • Concise").assertIsDisplayed()
  }

  @Test
  fun documentParserParsesDocxXlsxPptxAndExtractsDomains() {
    val docxBytes = buildZipBytes(
      "word/document.xml" to """
        <w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
          <w:body><w:p><w:r><w:t>Tasleem Contract Clause</w:t></w:r></w:p></w:body>
        </w:document>
      """.trimIndent()
    )
    val docxResult = DocumentParserHelper.parseDocxBytes("content://doc.docx", "doc.docx", "", docxBytes)
    assertTrue(docxResult is DocumentValidationResult.Valid)
    assertTrue((docxResult as DocumentValidationResult.Valid).document.extractedText.contains("Tasleem Contract Clause"))

    val xlsxBytes = buildZipBytes(
      "xl/sharedStrings.xml" to "<sst xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\"><si><t>Revenue</t></si></sst>",
      "xl/worksheets/sheet1.xml" to "<worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\"><sheetData><row><c t=\"s\"><v>0</v></c><c><v>4200</v></c></row></sheetData></worksheet>",
    )
    val xlsxResult = DocumentParserHelper.parseXlsxBytes("content://sheet.xlsx", "sheet.xlsx", "", xlsxBytes)
    assertTrue(xlsxResult is DocumentValidationResult.Valid)
    val xlsxText = (xlsxResult as DocumentValidationResult.Valid).document.extractedText
    assertTrue(xlsxText.contains("Revenue | 4200"))

    val pptxBytes = buildZipBytes(
      "ppt/slides/slide1.xml" to "<p:sld xmlns:a=\"http://schemas.openxmlformats.org/drawingml/2006/main\" xmlns:p=\"http://schemas.openxmlformats.org/presentationml/2006/main\"><p:cSld><p:spTree><p:sp><p:txBody><a:p><a:r><a:t>Slide One Title</a:t></a:r></a:p></p:txBody></p:sp></p:spTree></p:cSld></p:sld>"
    )
    val pptxResult = DocumentParserHelper.parsePptxBytes("content://deck.pptx", "deck.pptx", "", pptxBytes)
    assertTrue(pptxResult is DocumentValidationResult.Valid)
    assertTrue((pptxResult as DocumentValidationResult.Valid).document.extractedText.contains("Slide One Title"))

    assertEquals("developer.android.com", extractDomainFromUrl("https://www.developer.android.com/ai"))
  }

  private fun buildZipBytes(vararg entries: Pair<String, String>): ByteArray {
    val bos = ByteArrayOutputStream()
    ZipOutputStream(bos).use { zos ->
      entries.forEach { (name, xml) ->
        zos.putNextEntry(ZipEntry(name))
        zos.write(xml.toByteArray(Charsets.UTF_8))
        zos.closeEntry()
      }
    }
    return bos.toByteArray()
  }

  private class FakeAuthController(initialUser: AuthUser?) : AuthController {
    private val userFlow = MutableStateFlow(initialUser)
    override val currentUserFlow: Flow<AuthUser?> = userFlow
    override val currentUser: AuthUser? get() = userFlow.value

    override fun attemptAutoSignIn(
      context: Context,
      scope: CoroutineScope,
      onAuthSuccess: () -> Unit,
      onUnauthenticated: () -> Unit,
    ) {
      if (userFlow.value != null) onAuthSuccess() else onUnauthenticated()
    }

    override fun signInWithGoogle(
      context: Context,
      scope: CoroutineScope,
      onAuthSuccess: () -> Unit,
      onAuthCancelled: () -> Unit,
      onAuthError: (String) -> Unit,
    ) {
      userFlow.value = AuthUser("user_test_1", "Tasleem Tester", "tester@example.com", null)
      onAuthSuccess()
    }

    override fun signOut(
      context: Context,
      scope: CoroutineScope,
      onBeforeSignOut: suspend () -> Unit,
      onSignOutComplete: () -> Unit,
    ) {
      userFlow.value = null
      onSignOutComplete()
    }
  }

  private class FakeCloudSyncRepository : CloudSyncRepository {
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
      val item = CloudModeInstruction(
        id = modeId,
        userId = userId,
        modeId = modeId,
        customInstruction = customInstruction,
        responseTone = responseTone.name,
        clientUpdatedAtMs = System.currentTimeMillis(),
      )
      modeInstructions.value = modeInstructions.value.filterNot { it.modeId == modeId } + item
      return Result.success(Unit)
    }
    override suspend fun deleteModeInstruction(userId: String, modeId: String): Result<Unit> {
      modeInstructions.value = modeInstructions.value.filterNot { it.modeId == modeId }
      return Result.success(Unit)
    }
  }

  private class FakeVoiceController : VoiceController {
    override val isListening = MutableStateFlow(false)
    override val isSpeaking = MutableStateFlow(false)
    override val ttsReady = MutableStateFlow(true)
    override val partialTranscript = MutableStateFlow("")
    override val rmsLevel = MutableStateFlow(0f)
    override val speechAvailable = true
    override fun configureVoice(voiceName: String, speechRate: Float, language: AppLanguage) {}
    override fun startListening(language: AppLanguage, onResult: (String) -> Unit, onError: (String) -> Unit) {}
    override fun stopListening() {}
    override fun speak(text: String, onDone: () -> Unit) {}
    override fun stopSpeaking() {}
    override fun release() {}
  }

  private class FakeVisionClient : VisionClient {
    override suspend fun streamAnalyzeImages(
      images: List<Bitmap>,
      task: VisionTask,
      customPrompt: String,
      language: AppLanguage,
      onFirstToken: (String) -> Unit,
      onChunk: (String, String) -> Unit,
    ): VisionStreamResult = VisionStreamResult("Vision test reply", "gemini-4-hydrogen")
  }

  private class FakeDocumentClient : DocumentClient {
    override suspend fun streamAnalyzeDocument(
      document: ParsedDocument,
      task: DocumentTask,
      customQuestion: String,
      language: AppLanguage,
      onFirstToken: (String) -> Unit,
      onChunk: (String, String) -> Unit,
    ): DocumentStreamResult = DocumentStreamResult("Doc test reply", "gemini-4-hydrogen")
  }

  private class FakeResearchClient : ResearchClient {
    override suspend fun streamResearch(
      query: String,
      mode: ResearchMode,
      filter: ResearchFilter,
      language: AppLanguage,
      onFirstToken: (String) -> Unit,
      onChunk: (String, String, List<String>, List<ResearchSource>) -> Unit,
    ): ResearchStreamResult = ResearchStreamResult(
      text = "## Sourced Facts\nVerified [1].",
      modelUsed = "gemini-4-hydrogen",
      searchQueries = listOf(query),
      sources = listOf(ResearchSource(1, "Android Docs", "https://developer.android.com", "developer.android.com")),
    )
  }

  private class FakeNetworkMonitor(initial: Boolean) : NetworkMonitor {
    override val isOnline: StateFlow<Boolean> = MutableStateFlow(initial)
  }

  private class FakeAiChatClient : AiChatClient {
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
    ): GeminiStreamResult = GeminiStreamResult("Test reply", "gemini-4-hydrogen")
  }

  private class FakeChatRepository : ChatRepository {
    private val conversations = MutableStateFlow<List<ConversationEntity>>(emptyList())
    private val messages = MutableStateFlow<List<ChatMessageEntity>>(emptyList())

    override fun observeConversations(): Flow<List<ConversationEntity>> = conversations
    override fun observeConversation(conversationId: String): Flow<ConversationEntity?> =
      conversations.map { list -> list.firstOrNull { it.id == conversationId } }
    override fun observeMessages(conversationId: String): Flow<List<ChatMessageEntity>> =
      messages.map { list -> list.filter { it.conversationId == conversationId } }
    override suspend fun getConversation(conversationId: String): ConversationEntity? =
      conversations.value.firstOrNull { it.id == conversationId }
    override suspend fun getMessagesOnce(conversationId: String): List<ChatMessageEntity> =
      messages.value.filter { it.conversationId == conversationId }
    override suspend fun getQueuedMessages(conversationId: String): List<ChatMessageEntity> =
      messages.value.filter { it.conversationId == conversationId && it.statusEnum == MessageStatus.QUEUED_OFFLINE }

    override suspend fun createConversation(title: String, modeId: String): ConversationEntity {
      val conv = ConversationEntity(id = UUID.randomUUID().toString(), title = title, modeId = modeId)
      conversations.value = listOf(conv) + conversations.value
      return conv
    }
    override suspend fun renameConversation(conversationId: String, title: String) {}
    override suspend fun setPinned(conversationId: String, pinned: Boolean) {}
    override suspend fun updateConversationMode(conversationId: String, modeId: String) {}
    override suspend fun deleteConversation(conversationId: String) {}
    override suspend fun addMessage(
      conversationId: String,
      role: MessageRole,
      text: String,
      status: MessageStatus,
      modelUsed: String,
      errorMessage: String?,
      createdAt: Long,
    ): ChatMessageEntity {
      val msg = ChatMessageEntity(
        id = UUID.randomUUID().toString(),
        conversationId = conversationId,
        role = role.name,
        text = text,
        status = status.name,
        modelUsed = modelUsed,
        errorMessage = errorMessage,
        createdAt = createdAt,
      )
      messages.value = messages.value + msg
      return msg
    }
    override suspend fun updateMessageStatus(messageId: String, status: MessageStatus, errorMessage: String?) {}
    override suspend fun updateMessageTextAndStatus(messageId: String, text: String, status: MessageStatus) {}
    override suspend fun updateMessageFeedback(messageId: String, feedback: MessageFeedback) {}
    override suspend fun deleteMessagesFrom(conversationId: String, fromTimestamp: Long) {}
    override suspend fun deleteMessage(messageId: String) {}
  }
}
