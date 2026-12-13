package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.core.ai.FirebaseAiChatClient
import com.example.core.ai.configureAppCheck
import com.example.core.auth.FirebaseAuthController
import com.example.core.data.local.TasleemDatabase
import com.example.core.data.remote.FirestoreCloudSyncRepository
import com.example.core.network.AndroidNetworkMonitor
import com.example.core.preferences.DataStorePreferencesRepository
import com.example.core.state.MainViewModel
import com.example.ui.navigation.TasleemApp
import com.example.ui.theme.TasleemTheme
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)

    // Configure Firebase App Check with launch intent before any UI or ViewModels.
    configureAppCheck(this, intent)

    enableEdgeToEdge()

    val appContext = applicationContext
    val preferencesRepository = DataStorePreferencesRepository(appContext)
    val chatDao = TasleemDatabase.getInstance(appContext).chatDao()
    val firestoreDb = FirebaseFirestore.getInstance(appContext.getString(R.string.firestore_database_id))
    val cloudSyncRepository = FirestoreCloudSyncRepository(firestoreDb)
    val networkMonitor = AndroidNetworkMonitor(appContext)

    setContent {
      val aiChatClient = remember { FirebaseAiChatClient() }
      val authController = remember { FirebaseAuthController() }
      val mainViewModel: MainViewModel = viewModel(
        factory = MainViewModel.Factory(preferencesRepository)
      )
      val uiState by mainViewModel.uiState.collectAsStateWithLifecycle()

      TasleemTheme(themeMode = uiState.preferences.themeMode) {
        TasleemApp(
          uiState = uiState,
          authController = authController,
          chatDao = chatDao,
          cloudSyncRepository = cloudSyncRepository,
          aiChatClient = aiChatClient,
          networkMonitor = networkMonitor,
          onSelectTheme = mainViewModel::setThemeMode,
          onToggleDarkLight = mainViewModel::toggleDarkLightTheme,
          onSelectLanguage = mainViewModel::setLanguageCode,
          onToggleAutoDetectLanguage = mainViewModel::setAutoDetectLanguage,
          onCompleteOnboarding = mainViewModel::completeOnboarding,
          onResetOnboarding = mainViewModel::resetOnboarding,
          onSelectVoice = mainViewModel::setSelectedVoice,
          onChangeVoiceSpeed = mainViewModel::setVoiceSpeed,
          onToggleMemoryConsent = mainViewModel::setMemoryConsentEnabled,
        )
      }
    }
  }
}
