package com.example.core.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

enum class ThemeMode(val storageKey: String) {
  DARK("dark"),
  LIGHT("light"),
  SYSTEM("system");

  companion object {
    fun fromKey(key: String?): ThemeMode =
      entries.firstOrNull { it.storageKey == key } ?: DARK
  }
}

data class UserPreferences(
  val themeMode: ThemeMode = ThemeMode.DARK,
  val languageCode: String = "en",
  val autoDetectLanguage: Boolean = true,
  val hasCompletedOnboarding: Boolean = false,
  val selectedVoice: String = "Aurora",
  val voiceSpeed: Float = 1.0f,
  val memoryConsentEnabled: Boolean = true,
)

private val Context.tasleemDataStore: DataStore<Preferences> by preferencesDataStore(
  name = "tasleem_ai_preferences"
)

interface PreferencesStore {
  val preferencesFlow: Flow<UserPreferences>
  suspend fun setThemeMode(mode: ThemeMode)
  suspend fun setLanguageCode(code: String)
  suspend fun setAutoDetectLanguage(enabled: Boolean)
  suspend fun setOnboardingCompleted(completed: Boolean)
  suspend fun setSelectedVoice(voice: String)
  suspend fun setVoiceSpeed(speed: Float)
  suspend fun setMemoryConsentEnabled(enabled: Boolean)
}

class DataStorePreferencesRepository(private val context: Context) : PreferencesStore {
  private object Keys {
    val THEME_MODE = stringPreferencesKey("theme_mode")
    val LANGUAGE_CODE = stringPreferencesKey("language_code")
    val AUTO_DETECT_LANGUAGE = booleanPreferencesKey("auto_detect_language")
    val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
    val SELECTED_VOICE = stringPreferencesKey("selected_voice")
    val VOICE_SPEED = floatPreferencesKey("voice_speed")
    val MEMORY_CONSENT = booleanPreferencesKey("memory_consent_enabled")
  }

  override val preferencesFlow: Flow<UserPreferences> =
    context.tasleemDataStore.data.map { prefs ->
      UserPreferences(
        themeMode = ThemeMode.fromKey(prefs[Keys.THEME_MODE]),
        languageCode = prefs[Keys.LANGUAGE_CODE] ?: "en",
        autoDetectLanguage = prefs[Keys.AUTO_DETECT_LANGUAGE] ?: true,
        hasCompletedOnboarding = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
        selectedVoice = prefs[Keys.SELECTED_VOICE] ?: "Aurora",
        voiceSpeed = (prefs[Keys.VOICE_SPEED] ?: 1.0f).coerceIn(0.5f, 2.0f),
        memoryConsentEnabled = prefs[Keys.MEMORY_CONSENT] ?: true,
      )
    }

  override suspend fun setThemeMode(mode: ThemeMode) {
    context.tasleemDataStore.edit { it[Keys.THEME_MODE] = mode.storageKey }
  }

  override suspend fun setLanguageCode(code: String) {
    context.tasleemDataStore.edit { it[Keys.LANGUAGE_CODE] = code }
  }

  override suspend fun setAutoDetectLanguage(enabled: Boolean) {
    context.tasleemDataStore.edit { it[Keys.AUTO_DETECT_LANGUAGE] = enabled }
  }

  override suspend fun setOnboardingCompleted(completed: Boolean) {
    context.tasleemDataStore.edit { it[Keys.ONBOARDING_COMPLETED] = completed }
  }

  override suspend fun setSelectedVoice(voice: String) {
    context.tasleemDataStore.edit { it[Keys.SELECTED_VOICE] = voice }
  }

  override suspend fun setVoiceSpeed(speed: Float) {
    context.tasleemDataStore.edit { it[Keys.VOICE_SPEED] = speed.coerceIn(0.5f, 2.0f) }
  }

  override suspend fun setMemoryConsentEnabled(enabled: Boolean) {
    context.tasleemDataStore.edit { it[Keys.MEMORY_CONSENT] = enabled }
  }
}
