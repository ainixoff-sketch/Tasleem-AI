package com.example.core.state

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.AppStrings
import com.example.core.i18n.LocalizationProvider
import com.example.core.i18n.SupportedLanguages
import com.example.core.preferences.PreferencesStore
import com.example.core.preferences.ThemeMode
import com.example.core.preferences.UserPreferences
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class AppUiState(
  val isLoaded: Boolean = false,
  val preferences: UserPreferences = UserPreferences(),
  val currentLanguage: AppLanguage = SupportedLanguages.findByCode("en"),
  val strings: AppStrings = LocalizationProvider.forCode("en"),
)

class MainViewModel(
  private val preferencesStore: PreferencesStore,
) : ViewModel() {

  val uiState: StateFlow<AppUiState> =
    preferencesStore.preferencesFlow
      .map { prefs ->
        val language = SupportedLanguages.findByCode(prefs.languageCode)
        AppUiState(
          isLoaded = true,
          preferences = prefs,
          currentLanguage = language,
          strings = LocalizationProvider.forCode(language.code),
        )
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AppUiState(),
      )

  fun setThemeMode(mode: ThemeMode) {
    viewModelScope.launch { preferencesStore.setThemeMode(mode) }
  }

  fun toggleDarkLightTheme(currentlyDark: Boolean) {
    val target = if (currentlyDark) ThemeMode.LIGHT else ThemeMode.DARK
    setThemeMode(target)
  }

  fun setLanguageCode(code: String) {
    viewModelScope.launch { preferencesStore.setLanguageCode(code) }
  }

  fun setAutoDetectLanguage(enabled: Boolean) {
    viewModelScope.launch { preferencesStore.setAutoDetectLanguage(enabled) }
  }

  fun completeOnboarding() {
    viewModelScope.launch { preferencesStore.setOnboardingCompleted(true) }
  }

  fun resetOnboarding() {
    viewModelScope.launch { preferencesStore.setOnboardingCompleted(false) }
  }

  fun setSelectedVoice(voice: String) {
    viewModelScope.launch { preferencesStore.setSelectedVoice(voice) }
  }

  fun setVoiceSpeed(speed: Float) {
    viewModelScope.launch { preferencesStore.setVoiceSpeed(speed) }
  }

  fun setMemoryConsentEnabled(enabled: Boolean) {
    viewModelScope.launch { preferencesStore.setMemoryConsentEnabled(enabled) }
  }

  class Factory(private val preferencesStore: PreferencesStore) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
      if (modelClass.isAssignableFrom(MainViewModel::class.java)) {
        return MainViewModel(preferencesStore) as T
      }
      throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
  }
}
