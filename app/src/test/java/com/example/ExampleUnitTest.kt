package com.example

import com.example.core.i18n.LocalizationProvider
import com.example.core.i18n.SupportedLanguages
import com.example.core.model.DevelopmentRoadmap
import com.example.core.model.PhaseStatus
import com.example.core.model.SpecializedModes
import com.example.core.model.SupportedDocumentFormats
import com.example.core.preferences.PreferencesStore
import com.example.core.preferences.ThemeMode
import com.example.core.preferences.UserPreferences
import com.example.core.state.MainViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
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
    assertEquals(PhaseStatus.COMPLETE, DevelopmentRoadmap.first().status)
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
    vm.setVoiceSpeed(2.5f) // clamped to 2.0f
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
