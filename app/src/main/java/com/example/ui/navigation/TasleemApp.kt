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
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.core.i18n.LocalAppStrings
import com.example.core.preferences.ThemeMode
import com.example.core.state.AppUiState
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
  onSelectTheme: (ThemeMode) -> Unit,
  onToggleDarkLight: (currentlyDark: Boolean) -> Unit,
  onSelectLanguage: (String) -> Unit,
  onToggleAutoDetectLanguage: (Boolean) -> Unit,
  onCompleteOnboarding: () -> Unit,
  onResetOnboarding: () -> Unit,
  onSelectVoice: (String) -> Unit,
  onChangeVoiceSpeed: (Float) -> Unit,
  onToggleMemoryConsent: (Boolean) -> Unit,
  startDestination: String = TasleemRoutes.SPLASH,
) {
  val layoutDirection = if (uiState.currentLanguage.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
  val isDark = TasleemThemeTokens.extended.isDark

  CompositionLocalProvider(
    LocalAppStrings provides uiState.strings,
    LocalLayoutDirection provides layoutDirection,
  ) {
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
          composable(TasleemRoutes.SPLASH) {
            SplashScreen(
              isPreferencesLoaded = uiState.isLoaded,
              hasCompletedOnboarding = uiState.preferences.hasCompletedOnboarding,
              onNavigateToOnboarding = {
                navController.navigate(TasleemRoutes.ONBOARDING) {
                  popUpTo(TasleemRoutes.SPLASH) { inclusive = true }
                }
              },
              onNavigateToHome = {
                navController.navigate(TasleemRoutes.HOME) {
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
              onContinueToHome = {
                onCompleteOnboarding()
                navController.navigate(TasleemRoutes.HOME) {
                  popUpTo(TasleemRoutes.AUTH) { inclusive = true }
                }
              },
            )
          }

          composable(TasleemRoutes.HOME) {
            HomeDashboardScreen(
              currentLanguage = uiState.currentLanguage,
              isDarkTheme = isDark,
              onToggleTheme = { onToggleDarkLight(isDark) },
              onOpenLanguageSettings = { navController.navigate(TasleemRoutes.LANGUAGE_SETTINGS) },
              onOpenChat = { modeId, prompt -> navController.navigate(TasleemRoutes.chat(modeId, prompt)) },
              onOpenVoice = { navController.navigate(TasleemRoutes.VOICE) },
              onOpenImageStudio = { navController.navigate(TasleemRoutes.IMAGE_STUDIO) },
              onOpenDocumentStudio = { navController.navigate(TasleemRoutes.DOCUMENT_STUDIO) },
              onOpenResearch = { navController.navigate(TasleemRoutes.RESEARCH) },
              onOpenExplore = { navigateTopLevel(TasleemRoutes.EXPLORE) },
              onOpenRoadmap = { navController.navigate(TasleemRoutes.HELP_SUPPORT) },
            )
          }

          composable(TasleemRoutes.CHATS) {
            ChatHistoryScreen(
              onNewChat = { modeId -> navController.navigate(TasleemRoutes.chat(modeId)) },
            )
          }

          composable(TasleemRoutes.EXPLORE) {
            ExploreAiScreen(
              onSelectMode = { modeId -> navController.navigate(TasleemRoutes.chat(modeId)) },
            )
          }

          composable(TasleemRoutes.LIBRARY) {
            LibraryHubScreen(
              memoryEnabled = uiState.preferences.memoryConsentEnabled,
              onOpenMemory = { navController.navigate(TasleemRoutes.MEMORY) },
              onOpenSavedItems = { navController.navigate(TasleemRoutes.SAVED_ITEMS) },
              onOpenDocuments = { navController.navigate(TasleemRoutes.DOCUMENT_STUDIO) },
              onOpenImages = { navController.navigate(TasleemRoutes.IMAGE_STUDIO) },
              onOpenResearch = { navController.navigate(TasleemRoutes.RESEARCH) },
            )
          }

          composable(TasleemRoutes.PROFILE) {
            ProfileScreen(
              preferences = uiState.preferences,
              currentLanguage = uiState.currentLanguage,
              onOpenAuth = { navController.navigate(TasleemRoutes.AUTH) },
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
              navArgument("modeId") { type = NavType.StringType; defaultValue = "general" },
              navArgument("prompt") { type = NavType.StringType; defaultValue = "" },
            ),
          ) { entry ->
            val modeId = entry.arguments?.getString("modeId") ?: "general"
            val prompt = entry.arguments?.getString("prompt") ?: ""
            AiChatScreen(
              initialModeId = modeId,
              initialPrompt = prompt,
              onBack = { navController.popBackStack() },
              onOpenVoice = { navController.navigate(TasleemRoutes.VOICE) },
              onOpenDocumentStudio = { navController.navigate(TasleemRoutes.DOCUMENT_STUDIO) },
            )
          }

          composable(TasleemRoutes.VOICE) {
            VoiceAssistantScreen(
              selectedVoice = uiState.preferences.selectedVoice,
              voiceSpeed = uiState.preferences.voiceSpeed,
              onSelectVoice = onSelectVoice,
              onChangeVoiceSpeed = onChangeVoiceSpeed,
              onBack = { navController.popBackStack() },
            )
          }

          composable(TasleemRoutes.IMAGE_STUDIO) {
            ImageAnalysisStudioScreen(onBack = { navController.popBackStack() })
          }

          composable(TasleemRoutes.DOCUMENT_STUDIO) {
            DocumentAnalysisStudioScreen(onBack = { navController.popBackStack() })
          }

          composable(TasleemRoutes.RESEARCH) {
            ResearchWorkspaceScreen(onBack = { navController.popBackStack() })
          }

          composable(TasleemRoutes.MEMORY) {
            PersonalMemoryScreen(
              memoryEnabled = uiState.preferences.memoryConsentEnabled,
              onToggleMemory = onToggleMemoryConsent,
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
                navController.navigate(TasleemRoutes.ONBOARDING) {
                  popUpTo(TasleemRoutes.HOME) { inclusive = true }
                }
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
            UsageDashboardScreen(onBack = { navController.popBackStack() })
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
}
