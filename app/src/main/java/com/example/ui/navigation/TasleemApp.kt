package com.example.ui.navigation

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import android.content.Context
import com.example.core.ai.AiChatClient
import com.example.core.auth.AuthController
import com.example.core.auth.AuthUser
import com.example.core.data.ChatRepository
import com.example.core.data.LocalChatRepository
import com.example.core.data.local.ChatDao
import com.example.core.data.remote.CloudSyncRepository
import com.example.core.docs.DocumentClient
import com.example.core.docs.FirebaseAiDocumentClient
import com.example.core.i18n.LocalAppStrings
import com.example.core.memory.ResponseTone
import com.example.core.network.NetworkMonitor
import com.example.core.preferences.ThemeMode
import com.example.core.research.FirebaseAiResearchClient
import com.example.core.research.ResearchClient
import com.example.core.state.AppUiState
import com.example.core.state.ChatHistoryViewModel
import com.example.core.state.ChatViewModel
import com.example.core.state.CloudProfileViewModel
import com.example.core.state.DocumentStudioViewModel
import com.example.core.state.ImageStudioViewModel
import com.example.core.state.MemoryAndModesViewModel
import com.example.core.state.ResearchViewModel
import com.example.core.state.VoiceViewModel
import com.example.core.vision.FirebaseAiVisionClient
import com.example.core.vision.VisionClient
import com.example.core.voice.AndroidVoiceController
import com.example.core.voice.VoiceController
import com.example.ui.components.AmbientGlowBackdrop
import com.example.ui.screens.chat.AiChatScreen
import com.example.ui.screens.chat.ChatHistoryScreen
import com.example.ui.screens.entry.AuthScreen
import com.example.ui.screens.entry.OnboardingScreen
import com.example.ui.screens.entry.SplashScreen
import com.example.ui.screens.explore.ExploreAiScreen
import com.example.ui.screens.home.HomeDashboardScreen
import com.example.ui.screens.library.LibraryHubScreen
import com.example.ui.screens.library.PersonalMemoryScreen
import com.example.ui.screens.library.SavedItemsScreen
import com.example.ui.screens.profile.HelpSupportScreen
import com.example.ui.screens.profile.LanguageSettingsScreen
import com.example.ui.screens.profile.PrivacySecurityScreen
import com.example.ui.screens.profile.ProfileScreen
import com.example.ui.screens.profile.SettingsScreen
import com.example.ui.screens.profile.UsageDashboardScreen
import com.example.ui.screens.studios.DocumentAnalysisStudioScreen
import com.example.ui.screens.studios.ImageAnalysisStudioScreen
import com.example.ui.screens.studios.ResearchWorkspaceScreen
import com.example.ui.screens.studios.VoiceAssistantScreen
import com.example.ui.theme.TasleemThemeTokens

@Composable
fun TasleemApp(
  uiState: AppUiState,
  authController: AuthController,
  chatDao: ChatDao?,
  cloudSyncRepository: CloudSyncRepository,
  aiChatClient: AiChatClient,
  networkMonitor: NetworkMonitor,
  onSelectTheme: (ThemeMode) -> Unit,
  onToggleDarkLight: (currentlyDark: Boolean) -> Unit,
  onSelectLanguage: (String) -> Unit,
  onToggleAutoDetectLanguage: (Boolean) -> Unit,
  onCompleteOnboarding: () -> Unit,
  onResetOnboarding: () -> Unit,
  onSelectVoice: (String) -> Unit,
  onChangeVoiceSpeed: (Float) -> Unit,
  onToggleMemoryConsent: (Boolean) -> Unit,
  chatRepositoryOverride: ChatRepository? = null,
  visionClientOverride: VisionClient? = null,
  voiceControllerOverride: VoiceController? = null,
  documentClientOverride: DocumentClient? = null,
  researchClientOverride: ResearchClient? = null,
  startDestination: String = TasleemRoutes.SPLASH,
) {
  val layoutDirection = if (uiState.currentLanguage.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
  val currentUser by authController.currentUserFlow.collectAsStateWithLifecycle(initialValue = authController.currentUser)
  val isOnline by networkMonitor.isOnline.collectAsStateWithLifecycle()

  CompositionLocalProvider(
    LocalAppStrings provides uiState.strings,
    LocalLayoutDirection provides layoutDirection,
  ) {
    val activeUser = currentUser
    if (activeUser == null) {
      UnauthenticatedTasleemContent(
        uiState = uiState,
        authController = authController,
        isOnline = isOnline,
        onSelectLanguage = onSelectLanguage,
        onToggleDarkLight = onToggleDarkLight,
        onCompleteOnboarding = onCompleteOnboarding,
        startDestination = if (startDestination in setOf(TasleemRoutes.SPLASH, TasleemRoutes.ONBOARDING, TasleemRoutes.AUTH)) {
          startDestination
        } else {
          TasleemRoutes.AUTH
        },
      )
    } else {
      // Strictly key authenticated UI and ViewModels by UID so account switch/sign-out resets all listeners cleanly.
      key(activeUser.uid) {
        AuthenticatedTasleemContent(
          user = activeUser,
          uiState = uiState,
          authController = authController,
          chatDao = chatDao,
          cloudSyncRepository = cloudSyncRepository,
          aiChatClient = aiChatClient,
          networkMonitor = networkMonitor,
          isOnline = isOnline,
          onSelectTheme = onSelectTheme,
          onToggleDarkLight = onToggleDarkLight,
          onSelectLanguage = onSelectLanguage,
          onToggleAutoDetectLanguage = onToggleAutoDetectLanguage,
          onResetOnboarding = onResetOnboarding,
          onSelectVoice = onSelectVoice,
          onChangeVoiceSpeed = onChangeVoiceSpeed,
          onToggleMemoryConsent = onToggleMemoryConsent,
          chatRepositoryOverride = chatRepositoryOverride,
          visionClientOverride = visionClientOverride,
          voiceControllerOverride = voiceControllerOverride,
          documentClientOverride = documentClientOverride,
          researchClientOverride = researchClientOverride,
          startDestination = if (startDestination in setOf(TasleemRoutes.SPLASH, TasleemRoutes.ONBOARDING, TasleemRoutes.AUTH)) {
            TasleemRoutes.HOME
          } else {
            startDestination
          },
        )
      }
    }
  }
}

@Composable
private fun UnauthenticatedTasleemContent(
  uiState: AppUiState,
  authController: AuthController,
  isOnline: Boolean,
  onSelectLanguage: (String) -> Unit,
  onToggleDarkLight: (Boolean) -> Unit,
  onCompleteOnboarding: () -> Unit,
  startDestination: String,
) {
  val isDark = TasleemThemeTokens.extended.isDark
  val navController = rememberNavController()

  NavHost(
    navController = navController,
    startDestination = startDestination,
    modifier = Modifier.fillMaxSize(),
    enterTransition = { fadeIn(animationSpec = tween(220)) },
    exitTransition = { fadeOut(animationSpec = tween(180)) },
  ) {
    composable(TasleemRoutes.SPLASH) {
      SplashScreen(
        isPreferencesLoaded = uiState.isLoaded,
        hasCompletedOnboarding = uiState.preferences.hasCompletedOnboarding,
        isSignedIn = false,
        onNavigateToOnboarding = {
          navController.navigate(TasleemRoutes.ONBOARDING) {
            popUpTo(TasleemRoutes.SPLASH) { inclusive = true }
          }
        },
        onNavigateToAuth = {
          navController.navigate(TasleemRoutes.AUTH) {
            popUpTo(TasleemRoutes.SPLASH) { inclusive = true }
          }
        },
        onNavigateToHome = {
          navController.navigate(TasleemRoutes.AUTH) {
            popUpTo(TasleemRoutes.SPLASH) { inclusive = true }
          }
        },
      )
    }

    composable(TasleemRoutes.ONBOARDING) {
      OnboardingScreen(
        currentLanguageCode = uiState.currentLanguage.code,
        isDarkTheme = isDark,
        onSelectLanguage = onSelectLanguage,
        onToggleTheme = { onToggleDarkLight(isDark) },
        onFinish = {
          onCompleteOnboarding()
          navController.navigate(TasleemRoutes.AUTH) {
            popUpTo(TasleemRoutes.ONBOARDING) { inclusive = true }
          }
        },
      )
    }

    composable(TasleemRoutes.AUTH) {
      AuthScreen(
        authController = authController,
        isOnline = isOnline,
        onAuthSuccess = { onCompleteOnboarding() },
      )
    }
  }
}

@Composable
private fun AuthenticatedTasleemContent(
  user: AuthUser,
  uiState: AppUiState,
  authController: AuthController,
  chatDao: ChatDao?,
  cloudSyncRepository: CloudSyncRepository,
  aiChatClient: AiChatClient,
  networkMonitor: NetworkMonitor,
  isOnline: Boolean,
  onSelectTheme: (ThemeMode) -> Unit,
  onToggleDarkLight: (Boolean) -> Unit,
  onSelectLanguage: (String) -> Unit,
  onToggleAutoDetectLanguage: (Boolean) -> Unit,
  onResetOnboarding: () -> Unit,
  onSelectVoice: (String) -> Unit,
  onChangeVoiceSpeed: (Float) -> Unit,
  onToggleMemoryConsent: (Boolean) -> Unit,
  chatRepositoryOverride: ChatRepository?,
  visionClientOverride: VisionClient?,
  voiceControllerOverride: VoiceController?,
  documentClientOverride: DocumentClient?,
  researchClientOverride: ResearchClient?,
  startDestination: String,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val isDark = TasleemThemeTokens.extended.isDark

  val userChatRepository: ChatRepository = remember(user.uid, chatDao, cloudSyncRepository, chatRepositoryOverride) {
    chatRepositoryOverride ?: LocalChatRepository(
      dao = requireNotNull(chatDao) { "ChatDao required when chatRepositoryOverride is not supplied" },
      ownerUid = user.uid,
      cloudSync = cloudSyncRepository,
    )
  }

  val cloudProfileViewModel: CloudProfileViewModel = viewModel(
    key = "cloud_${user.uid}",
    factory = CloudProfileViewModel.Factory(user, cloudSyncRepository, userChatRepository),
  )
  val historyViewModel: ChatHistoryViewModel = viewModel(
    key = "history_${user.uid}",
    factory = ChatHistoryViewModel.Factory(userChatRepository, networkMonitor),
  )
  val memoryViewModel: MemoryAndModesViewModel = viewModel(
    key = "memory_${user.uid}",
    factory = MemoryAndModesViewModel.Factory(user.uid, cloudSyncRepository),
  )

  val profileState by cloudProfileViewModel.profileState.collectAsStateWithLifecycle()
  val usageLogsState by cloudProfileViewModel.usageLogsState.collectAsStateWithLifecycle()
  val conversations by historyViewModel.conversations.collectAsStateWithLifecycle()
  val memoryState by memoryViewModel.uiState.collectAsStateWithLifecycle()

  // Sync user profile on login and whenever theme/language preference changes.
  LaunchedEffect(user.uid, uiState.isLoaded) {
    if (uiState.isLoaded) {
      cloudProfileViewModel.syncProfileOnLaunchOrPreferenceChange(
        preferredLanguage = uiState.currentLanguage.code,
        preferredTheme = uiState.preferences.themeMode.name,
      )
    }
  }

  LaunchedEffect(uiState.currentLanguage.code, uiState.preferences.themeMode) {
    if (uiState.isLoaded) {
      cloudProfileViewModel.syncPreferences(
        preferredLanguage = uiState.currentLanguage.code,
        preferredTheme = uiState.preferences.themeMode.name,
      )
    }
  }

  val navController = rememberNavController()
  val backStackEntry by navController.currentBackStackEntryAsState()
  val currentRoute = backStackEntry?.destination?.route
  val showTopLevelNav = currentRoute in TasleemRoutes.topLevelRoutes

  fun navigateTopLevel(route: String) {
    navController.navigate(route) {
      popUpTo(navController.graph.findStartDestination().id) {
        saveState = true
      }
      launchSingleTop = true
      restoreState = true
    }
  }

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val useNavRail = maxWidth >= 600.dp

    val navHostContent: @Composable (Modifier) -> Unit = { modifier ->
      NavHost(
        navController = navController,
        startDestination = startDestination,
        modifier = modifier,
        enterTransition = { fadeIn(animationSpec = tween(220)) },
        exitTransition = { fadeOut(animationSpec = tween(180)) },
        popEnterTransition = { EnterTransition.None + fadeIn(tween(180)) },
        popExitTransition = { ExitTransition.None + fadeOut(tween(150)) },
      ) {
        composable(TasleemRoutes.HOME) {
          HomeDashboardScreen(
            currentLanguage = uiState.currentLanguage,
            isDarkTheme = isDark,
            isOnline = isOnline,
            recentConversations = conversations,
            onToggleTheme = { onToggleDarkLight(isDark) },
            onOpenLanguageSettings = { navController.navigate(TasleemRoutes.LANGUAGE_SETTINGS) },
            onOpenChat = { convId, modeId, prompt ->
              navController.navigate(TasleemRoutes.chat(convId, modeId, prompt))
            },
            onOpenVoice = { navController.navigate(TasleemRoutes.VOICE) },
            onOpenImageStudio = { navController.navigate(TasleemRoutes.IMAGE_STUDIO) },
            onOpenDocumentStudio = { navController.navigate(TasleemRoutes.DOCUMENT_STUDIO) },
            onOpenResearch = { navController.navigate(TasleemRoutes.RESEARCH) },
            onOpenExplore = { navigateTopLevel(TasleemRoutes.EXPLORE) },
            onOpenChats = { navigateTopLevel(TasleemRoutes.CHATS) },
            onOpenRoadmap = { navController.navigate(TasleemRoutes.HELP_SUPPORT) },
          )
        }

        composable(TasleemRoutes.CHATS) {
          ChatHistoryScreen(
            conversations = conversations,
            isOnline = isOnline,
            onSearchQueryChanged = historyViewModel::setSearchQuery,
            onFilterChanged = historyViewModel::setFilter,
            onOpenConversation = { convId, modeId ->
              navController.navigate(TasleemRoutes.chat(conversationId = convId, modeId = modeId))
            },
            onRenameConversation = historyViewModel::renameConversation,
            onTogglePin = historyViewModel::togglePin,
            onDeleteConversation = historyViewModel::deleteConversation,
            onNewChat = { modeId ->
              navController.navigate(TasleemRoutes.chat(conversationId = null, modeId = modeId))
            },
          )
        }

        composable(TasleemRoutes.EXPLORE) {
          ExploreAiScreen(
            modeCustomizations = memoryState.modeInstructions,
            guardrailWarning = memoryState.guardrailWarning,
            onSelectMode = { modeId ->
              navController.navigate(TasleemRoutes.chat(conversationId = null, modeId = modeId))
            },
            onSaveModeCustomization = { mId, instruction, tone ->
              memoryViewModel.saveModeInstruction(mId, instruction, tone)
            },
            onResetModeCustomization = memoryViewModel::resetModeInstruction,
            onClearWarning = memoryViewModel::clearMessages,
          )
        }

        composable(TasleemRoutes.LIBRARY) {
          LibraryHubScreen(
            memoryEnabled = uiState.preferences.memoryConsentEnabled,
            approvedMemoryCount = memoryState.approvedMemories.size,
            onOpenMemory = { navController.navigate(TasleemRoutes.MEMORY) },
            onOpenSavedItems = { navController.navigate(TasleemRoutes.SAVED_ITEMS) },
            onOpenDocuments = { navController.navigate(TasleemRoutes.DOCUMENT_STUDIO) },
            onOpenImages = { navController.navigate(TasleemRoutes.IMAGE_STUDIO) },
            onOpenResearch = { navController.navigate(TasleemRoutes.RESEARCH) },
          )
        }

        composable(TasleemRoutes.PROFILE) {
          ProfileScreen(
            authUser = user,
            cloudProfileState = profileState,
            isOnline = isOnline,
            preferences = uiState.preferences,
            currentLanguage = uiState.currentLanguage,
            onSignOut = {
              authController.signOut(
                context = context,
                scope = scope,
              )
            },
            onOpenSettings = { navController.navigate(TasleemRoutes.SETTINGS) },
            onOpenLanguage = { navController.navigate(TasleemRoutes.LANGUAGE_SETTINGS) },
            onOpenUsage = { navController.navigate(TasleemRoutes.USAGE_DASHBOARD) },
            onOpenPrivacy = { navController.navigate(TasleemRoutes.PRIVACY_SECURITY) },
            onOpenHelp = { navController.navigate(TasleemRoutes.HELP_SUPPORT) },
          )
        }

        composable(
          route = TasleemRoutes.CHAT_PATTERN,
          arguments = listOf(
            navArgument("conversationId") { type = NavType.StringType; defaultValue = "" },
            navArgument("modeId") { type = NavType.StringType; defaultValue = "general" },
            navArgument("prompt") { type = NavType.StringType; defaultValue = "" },
          ),
        ) { entry ->
          val convId = entry.arguments?.getString("conversationId")?.takeIf { it.isNotBlank() }
          val modeId = entry.arguments?.getString("modeId") ?: "general"
          val prompt = entry.arguments?.getString("prompt") ?: ""

          val chatViewModel: ChatViewModel = viewModel(
            key = "chat_${user.uid}_${convId ?: "new"}_$modeId",
            factory = ChatViewModel.Factory(
              chatRepository = userChatRepository,
              aiChatClient = aiChatClient,
              networkMonitor = networkMonitor,
              initialConversationId = convId,
              initialModeId = modeId,
              cloudSync = cloudSyncRepository,
              currentUserId = user.uid,
            ),
          )

          LaunchedEffect(uiState.currentLanguage, uiState.preferences.autoDetectLanguage) {
            chatViewModel.syncLocalization(
              language = uiState.currentLanguage,
              autoDetect = uiState.preferences.autoDetectLanguage,
            )
          }

          val chatUiState by chatViewModel.uiState.collectAsStateWithLifecycle()

          LaunchedEffect(
            uiState.preferences.memoryConsentEnabled,
            memoryState.approvedMemories,
            memoryState.modeInstructions,
            chatUiState.modeId,
          ) {
            val activeCustom = memoryState.modeInstructions[chatUiState.modeId]
            val hasCustom = activeCustom != null && (
              activeCustom.customInstruction.isNotBlank() ||
                ResponseTone.fromKey(activeCustom.responseTone) != ResponseTone.BALANCED
              )
            chatViewModel.syncMemoryAndModeContext(
              consentEnabled = uiState.preferences.memoryConsentEnabled,
              approvedCount = memoryState.approvedMemories.size,
              hasCustomModeInstruction = hasCustom,
              memoryProvider = { promptText, mId ->
                memoryViewModel.retrieveContextForChat(
                  prompt = promptText,
                  modeId = mId,
                  consentEnabled = uiState.preferences.memoryConsentEnabled,
                )
              },
              modeProvider = { mId ->
                val custom = memoryViewModel.getModeCustomization(mId)
                (custom?.customInstruction.orEmpty()) to ResponseTone.fromKey(custom?.responseTone)
              },
            )
          }

          AiChatScreen(
            uiState = chatUiState,
            initialPrompt = prompt,
            memoryEnabled = uiState.preferences.memoryConsentEnabled,
            modeCustomInstruction = memoryState.modeInstructions[chatUiState.modeId],
            guardrailWarning = memoryState.guardrailWarning,
            onSelectMode = chatViewModel::selectMode,
            onSendPrompt = chatViewModel::sendOrEditPrompt,
            onStopGeneration = { chatViewModel.stopGeneration(savePartial = true) },
            onRegenerateLast = chatViewModel::regenerateLastResponse,
            onBeginEditPrompt = { msg -> chatViewModel.beginEditingPrompt(msg.id) },
            onCancelEditPrompt = chatViewModel::cancelEditingPrompt,
            onRetryMessage = chatViewModel::retryQueuedOrFailedMessage,
            onFlushQueued = chatViewModel::flushQueuedOfflineMessagesIfAny,
            onFeedback = chatViewModel::setFeedback,
            onRenameConversation = chatViewModel::renameActiveConversation,
            onNewChat = { chatViewModel.startNewConversation() },
            onDismissError = chatViewModel::clearError,
            onApproveMemoryCandidate = { candidate ->
              val saved = memoryViewModel.saveMemory(
                rawContent = candidate.content,
                category = candidate.category,
                sourceModeId = candidate.sourceModeId,
                pinned = false,
                approved = true,
              )
              if (saved) {
                chatViewModel.dismissMemoryCandidate()
              }
            },
            onDismissMemoryCandidate = chatViewModel::dismissMemoryCandidate,
            onSaveModeCustomization = { mId, instruction, tone ->
              memoryViewModel.saveModeInstruction(mId, instruction, tone)
            },
            onResetModeCustomization = memoryViewModel::resetModeInstruction,
            onClearGuardrailWarning = memoryViewModel::clearMessages,
            onOpenMemoryManager = { navController.navigate(TasleemRoutes.MEMORY) },
            onBack = { navController.popBackStack() },
            onOpenVoice = { navController.navigate(TasleemRoutes.VOICE) },
            onOpenImageStudio = { navController.navigate(TasleemRoutes.IMAGE_STUDIO) },
            onOpenDocumentStudio = { navController.navigate(TasleemRoutes.DOCUMENT_STUDIO) },
          )
        }

        composable(TasleemRoutes.VOICE) {
          val voiceController = remember(user.uid, voiceControllerOverride) {
            voiceControllerOverride ?: AndroidVoiceController(context)
          }
          val voiceViewModel: VoiceViewModel = viewModel(
            key = "voice_${user.uid}",
            factory = VoiceViewModel.Factory(
              voiceController = voiceController,
              aiChatClient = aiChatClient,
              networkMonitor = networkMonitor,
              cloudSync = cloudSyncRepository,
              currentUserId = user.uid,
            ),
          )
          LaunchedEffect(
            uiState.preferences.selectedVoice,
            uiState.preferences.voiceSpeed,
            uiState.currentLanguage,
            uiState.preferences.autoDetectLanguage,
          ) {
            voiceViewModel.syncVoiceSettings(
              voiceName = uiState.preferences.selectedVoice,
              speechRate = uiState.preferences.voiceSpeed,
              language = uiState.currentLanguage,
              autoDetect = uiState.preferences.autoDetectLanguage,
            )
          }
          val voiceState by voiceViewModel.uiState.collectAsStateWithLifecycle()

          VoiceAssistantScreen(
            uiState = voiceState,
            currentLanguage = uiState.currentLanguage,
            selectedVoice = uiState.preferences.selectedVoice,
            voiceSpeed = uiState.preferences.voiceSpeed,
            onSelectVoice = onSelectVoice,
            onChangeVoiceSpeed = onChangeVoiceSpeed,
            onStartListening = voiceViewModel::startListening,
            onStopListening = voiceViewModel::stopListening,
            onInterrupt = voiceViewModel::interruptSpeechAndGeneration,
            onSubmitPrompt = voiceViewModel::submitPrompt,
            onSpeakTurn = voiceViewModel::speakTurn,
            onToggleLiveMode = voiceViewModel::toggleLiveConversationMode,
            onToggleAutoSpeak = voiceViewModel::toggleAutoSpeak,
            onClearConversation = voiceViewModel::clearConversation,
            onDismissError = voiceViewModel::clearError,
            onBack = { navController.popBackStack() },
          )
        }

        composable(TasleemRoutes.IMAGE_STUDIO) {
          val activeVisionClient = remember(visionClientOverride) {
            visionClientOverride ?: FirebaseAiVisionClient()
          }
          val imageViewModel: ImageStudioViewModel = viewModel(
            key = "vision_${user.uid}",
            factory = ImageStudioViewModel.Factory(
              visionClient = activeVisionClient,
              networkMonitor = networkMonitor,
              cloudSync = cloudSyncRepository,
              currentUserId = user.uid,
            ),
          )
          LaunchedEffect(uiState.currentLanguage) {
            imageViewModel.syncLanguage(uiState.currentLanguage)
          }
          val imageState by imageViewModel.uiState.collectAsStateWithLifecycle()

          ImageAnalysisStudioScreen(
            uiState = imageState,
            onAddPickedUris = { uris -> imageViewModel.addPickedUris(context, uris) },
            onAddCapturedUri = { uri -> imageViewModel.addCapturedUri(context, uri) },
            onRemoveImage = imageViewModel::removeImage,
            onClearImages = imageViewModel::clearImages,
            onSelectTask = imageViewModel::selectTask,
            onChangePrompt = imageViewModel::updateCustomPrompt,
            onAnalyze = imageViewModel::analyzeImages,
            onStopAnalysis = imageViewModel::stopAnalysis,
            onDismissError = imageViewModel::clearError,
            onBack = { navController.popBackStack() },
          )
        }

        composable(TasleemRoutes.DOCUMENT_STUDIO) {
          val activeDocumentClient = remember(documentClientOverride) {
            documentClientOverride ?: FirebaseAiDocumentClient()
          }
          val documentViewModel: DocumentStudioViewModel = viewModel(
            key = "doc_${user.uid}",
            factory = DocumentStudioViewModel.Factory(
              documentClient = activeDocumentClient,
              networkMonitor = networkMonitor,
              cloudSync = cloudSyncRepository,
              currentUserId = user.uid,
            ),
          )
          LaunchedEffect(uiState.currentLanguage) {
            documentViewModel.syncLanguage(uiState.currentLanguage)
          }
          val docState by documentViewModel.uiState.collectAsStateWithLifecycle()

          DocumentAnalysisStudioScreen(
            uiState = docState,
            onPickDocumentUri = { uri -> documentViewModel.loadDocument(context, uri) },
            onClearDocument = documentViewModel::clearDocument,
            onSelectTask = documentViewModel::selectTask,
            onChangeQuestion = documentViewModel::updateCustomQuestion,
            onAnalyze = documentViewModel::analyzeDocument,
            onStopAnalysis = documentViewModel::stopAnalysis,
            onDismissError = documentViewModel::clearError,
            onBack = { navController.popBackStack() },
          )
        }

        composable(TasleemRoutes.RESEARCH) {
          val activeResearchClient = remember(researchClientOverride) {
            researchClientOverride ?: FirebaseAiResearchClient()
          }
          val researchViewModel: ResearchViewModel = viewModel(
            key = "research_${user.uid}",
            factory = ResearchViewModel.Factory(
              researchClient = activeResearchClient,
              networkMonitor = networkMonitor,
              cloudSync = cloudSyncRepository,
              currentUserId = user.uid,
            ),
          )
          LaunchedEffect(uiState.currentLanguage) {
            researchViewModel.syncLanguage(uiState.currentLanguage)
          }
          val researchState by researchViewModel.uiState.collectAsStateWithLifecycle()

          ResearchWorkspaceScreen(
            uiState = researchState,
            onQueryChange = researchViewModel::updateQuery,
            onSelectMode = researchViewModel::selectMode,
            onSelectFilter = researchViewModel::selectFilter,
            onSourceDomainFilterChange = researchViewModel::updateSourceDomainFilter,
            onRunResearch = researchViewModel::runResearch,
            onStopResearch = researchViewModel::stopResearch,
            onDismissError = researchViewModel::clearError,
            onBack = { navController.popBackStack() },
          )
        }

        composable(TasleemRoutes.MEMORY) {
          PersonalMemoryScreen(
            uiState = memoryState,
            memoryEnabled = uiState.preferences.memoryConsentEnabled,
            onToggleMemory = onToggleMemoryConsent,
            onSearchQueryChange = memoryViewModel::updateSearchQuery,
            onSelectCategory = memoryViewModel::selectCategory,
            onSaveMemory = { content, category, editingId ->
              memoryViewModel.saveMemory(
                rawContent = content,
                category = category,
                editingId = editingId,
              )
            },
            onApproveMemory = memoryViewModel::approveMemory,
            onTogglePin = memoryViewModel::togglePinMemory,
            onDeleteMemory = memoryViewModel::deleteMemory,
            onDismissMessages = memoryViewModel::clearMessages,
            onBack = { navController.popBackStack() },
          )
        }

        composable(TasleemRoutes.SAVED_ITEMS) {
          SavedItemsScreen(onBack = { navController.popBackStack() })
        }

        composable(TasleemRoutes.SETTINGS) {
          SettingsScreen(
            preferences = uiState.preferences,
            currentLanguage = uiState.currentLanguage,
            onSelectTheme = onSelectTheme,
            onChangeVoiceSpeed = onChangeVoiceSpeed,
            onToggleMemory = onToggleMemoryConsent,
            onOpenLanguage = { navController.navigate(TasleemRoutes.LANGUAGE_SETTINGS) },
            onOpenPrivacy = { navController.navigate(TasleemRoutes.PRIVACY_SECURITY) },
            onOpenUsage = { navController.navigate(TasleemRoutes.USAGE_DASHBOARD) },
            onReplayOnboarding = {
              onResetOnboarding()
              authController.signOut(context = context, scope = scope)
            },
            onBack = { navController.popBackStack() },
          )
        }

        composable(TasleemRoutes.LANGUAGE_SETTINGS) {
          LanguageSettingsScreen(
            selectedCode = uiState.currentLanguage.code,
            autoDetectEnabled = uiState.preferences.autoDetectLanguage,
            onSelectLanguage = onSelectLanguage,
            onToggleAutoDetect = onToggleAutoDetectLanguage,
            onBack = { navController.popBackStack() },
          )
        }

        composable(TasleemRoutes.USAGE_DASHBOARD) {
          UsageDashboardScreen(
            profileState = profileState,
            usageLogsState = usageLogsState,
            onBack = { navController.popBackStack() },
          )
        }

        composable(TasleemRoutes.PRIVACY_SECURITY) {
          PrivacySecurityScreen(onBack = { navController.popBackStack() })
        }

        composable(TasleemRoutes.HELP_SUPPORT) {
          HelpSupportScreen(onBack = { navController.popBackStack() })
        }
      }
    }

    if (!showTopLevelNav) {
      navHostContent(Modifier.fillMaxSize())
    } else if (useNavRail) {
      AmbientGlowBackdrop {
        Row(modifier = Modifier.fillMaxSize()) {
          NavigationRail(
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
            modifier = Modifier
              .fillMaxHeight()
              .statusBarsPadding(),
          ) {
            BottomNavTab.entries.forEach { tab ->
              val selected = currentRoute == tab.route
              val label = tab.labelSelector(uiState.strings)
              NavigationRailItem(
                selected = selected,
                onClick = { navigateTopLevel(tab.route) },
                icon = {
                  Icon(
                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                    contentDescription = label,
                  )
                },
                label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                colors = NavigationRailItemDefaults.colors(
                  indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                  selectedIconColor = MaterialTheme.colorScheme.primary,
                  selectedTextColor = MaterialTheme.colorScheme.primary,
                ),
                modifier = Modifier.testTag(tab.testTag),
              )
            }
          }
          VerticalDivider(color = TasleemThemeTokens.extended.cardBorder)
          Box(
            modifier = Modifier
              .weight(1f)
              .fillMaxHeight()
              .statusBarsPadding()
          ) {
            navHostContent(Modifier.fillMaxSize())
          }
        }
      }
    } else {
      AmbientGlowBackdrop {
        Scaffold(
          containerColor = Color.Transparent,
          contentWindowInsets = WindowInsets.safeDrawing,
          bottomBar = {
            Box {
              HorizontalDivider(color = TasleemThemeTokens.extended.cardBorder)
              NavigationBar(
                containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                tonalElevation = 0.dp,
              ) {
                BottomNavTab.entries.forEach { tab ->
                  val selected = currentRoute == tab.route
                  val label = tab.labelSelector(uiState.strings)
                  NavigationBarItem(
                    selected = selected,
                    onClick = { navigateTopLevel(tab.route) },
                    icon = {
                      Icon(
                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                        contentDescription = label,
                      )
                    },
                    label = {
                      Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                    },
                    colors = NavigationBarItemDefaults.colors(
                      indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                      selectedIconColor = MaterialTheme.colorScheme.primary,
                      selectedTextColor = MaterialTheme.colorScheme.primary,
                      unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                      unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    ),
                    modifier = Modifier.testTag(tab.testTag),
                  )
                }
              }
            }
          },
        ) { innerPadding ->
          navHostContent(
            Modifier
              .fillMaxSize()
              .padding(innerPadding)
          )
        }
      }
    }
  }
}
