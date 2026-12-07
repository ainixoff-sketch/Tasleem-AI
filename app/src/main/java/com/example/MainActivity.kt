package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.core.preferences.DataStorePreferencesRepository
import com.example.core.state.MainViewModel
import com.example.ui.navigation.TasleemApp
import com.example.ui.theme.TasleemTheme

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()

    val preferencesRepository = DataStorePreferencesRepository(applicationContext)

    setContent {
      val mainViewModel: MainViewModel = viewModel(
        factory = MainViewModel.Factory(preferencesRepository)
      )
      val uiState by mainViewModel.uiState.collectAsStateWithLifecycle()

      TasleemTheme(themeMode = uiState.preferences.themeMode) {
        TasleemApp(
          uiState = uiState,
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
