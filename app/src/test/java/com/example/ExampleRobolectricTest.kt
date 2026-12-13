package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.core.i18n.LocalizationProvider
import com.example.core.i18n.SupportedLanguages
import com.example.core.model.DevelopmentRoadmap
import com.example.core.model.SpecializedModes
import com.example.core.preferences.PreferencesStore
import com.example.core.preferences.ThemeMode
import com.example.core.preferences.UserPreferences
import com.example.core.state.AppUiState
import com.example.ui.navigation.TasleemApp
import com.example.ui.navigation.TasleemRoutes
import com.example.ui.theme.TasleemTheme
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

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
    assertEquals(7, DevelopmentRoadmap.size)
    assertEquals("Coding Assistant", SpecializedModes.findById("coding").title)
    assertEquals("General Assistant", SpecializedModes.findById("unknown").title)
  }

  @Test
  fun bottomNavigationSwitchesBetweenCoreTabs() {
    val state = AppUiState(isLoaded = true, preferences = UserPreferences(hasCompletedOnboarding = true))
    composeTestRule.setContent {
      TasleemTheme(themeMode = ThemeMode.DARK) {
        TasleemApp(
          uiState = state,
          onSelectTheme = {},
          onToggleDarkLight = {},
          onSelectLanguage = {},
          onToggleAutoDetectLanguage = {},
          onCompleteOnboarding = {},
          onResetOnboarding = {},
          onSelectVoice = {},
          onChangeVoiceSpeed = {},
          onToggleMemoryConsent = {},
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

  private class FakePreferencesStore : PreferencesStore {
    private val state = MutableStateFlow(UserPreferences())
    override val preferencesFlow: Flow<UserPreferences> = state
    override suspend fun setThemeMode(mode: ThemeMode) { state.value = state.value.copy(themeMode = mode) }
    override suspend fun setLanguageCode(code: String) { state.value = state.value.copy(languageCode = code) }
    override suspend fun setAutoDetectLanguage(enabled: Boolean) { state.value = state.value.copy(autoDetectLanguage = enabled) }
    override suspend fun setOnboardingCompleted(completed: Boolean) { state.value = state.value.copy(hasCompletedOnboarding = completed) }
    override suspend fun setSelectedVoice(voice: String) { state.value = state.value.copy(selectedVoice = voice) }
    override suspend fun setVoiceSpeed(speed: Float) { state.value = state.value.copy(voiceSpeed = speed) }
    override suspend fun setMemoryConsentEnabled(enabled: Boolean) { state.value = state.value.copy(memoryConsentEnabled = enabled) }
  }
}
