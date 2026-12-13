package com.example.ui.screens.profile

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.core.auth.AuthUser
import com.example.core.data.remote.CloudUserProfile
import com.example.core.data.remote.UiState
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.LocalAppStrings
import com.example.core.i18n.SupportedLanguages
import com.example.core.preferences.ThemeMode
import com.example.core.preferences.UserPreferences
import com.example.ui.components.AmbientGlowBackdrop
import com.example.ui.components.SectionHeader
import com.example.ui.components.SettingNavRow
import com.example.ui.components.TasleemSurfaceCard
import com.example.ui.components.TasleemTopBar
import com.example.ui.screens.chat.ConnectivityBadge
import com.example.ui.theme.TasleemThemeTokens

@Composable
fun ProfileScreen(
  authUser: AuthUser,
  cloudProfileState: UiState<CloudUserProfile?>,
  isOnline: Boolean,
  preferences: UserPreferences,
  currentLanguage: AppLanguage,
  onSignOut: () -> Unit,
  onOpenSettings: () -> Unit,
  onOpenLanguage: () -> Unit,
  onOpenUsage: () -> Unit,
  onOpenPrivacy: () -> Unit,
  onOpenHelp: () -> Unit,
) {
  val strings = LocalAppStrings.current
  val ext = TasleemThemeTokens.extended
  var showSignOutDialog by remember { mutableStateOf(false) }

  val cloudProfile = (cloudProfileState as? UiState.Success)?.data
  val displayName = cloudProfile?.displayName?.takeIf { it.isNotBlank() } ?: authUser.displayName
  val email = cloudProfile?.email?.takeIf { it.isNotBlank() } ?: authUser.email ?: "Signed in with Google"

  Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      modifier = Modifier
        .fillMaxSize()
        .widthIn(max = 840.dp),
      contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
      verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = strings.profileTitle,
            style = MaterialTheme.typography.headlineLarge,
          )
          ConnectivityBadge(isOnline = isOnline)
        }
      }

      // Authenticated user profile card
      item {
        TasleemSurfaceCard(highlighted = true) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
          ) {
            Box(
              modifier = Modifier
                .size(58.dp)
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(ext.gradientStart, ext.gradientEnd))),
              contentAlignment = Alignment.Center,
            ) {
              if (!authUser.photoUrl.isNullOrBlank()) {
                AsyncImage(
                  model = authUser.photoUrl,
                  contentDescription = "$displayName profile photo",
                  contentScale = ContentScale.Crop,
                  modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape),
                )
              } else {
                Icon(
                  imageVector = Icons.Rounded.Person,
                  contentDescription = null,
                  tint = Color.White,
                  modifier = Modifier.size(28.dp),
                )
              }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text(displayName, style = MaterialTheme.typography.titleLarge)
              Text(
                text = email,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              if (cloudProfile != null) {
                Text(
                  text = "Today: ${cloudProfile.dailyRequestCount} requests • ${cloudProfile.totalTokensEstimate} est. tokens",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.primary,
                )
              }
            }
          }
          Spacer(Modifier.height(14.dp))
          OutlinedButton(
            onClick = { showSignOutDialog = true },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
              .fillMaxWidth()
              .testTag("profile_sign_out_button"),
          ) {
            Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.size(8.dp))
            Text("Sign out")
          }
        }
      }

      item {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          SectionHeader("Preferences")
          TasleemSurfaceCard(contentPadding = PaddingValues(0.dp)) {
            SettingNavRow(
              icon = Icons.Rounded.Settings,
              title = strings.settingsTitle,
              subtitle = "Theme, voice & memory controls",
              trailingText = preferences.themeMode.name.lowercase().replaceFirstChar { it.uppercase() },
              testTag = "profile_settings_row",
              onClick = onOpenSettings,
            )
            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
            SettingNavRow(
              icon = Icons.Rounded.Translate,
              title = strings.languageSettingsTitle,
              subtitle = if (currentLanguage.isRtl) "${currentLanguage.englishName} • RTL active" else currentLanguage.englishName,
              trailingText = currentLanguage.nativeName,
              testTag = "profile_language_row",
              onClick = onOpenLanguage,
            )
          }
        }
      }

      item {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          SectionHeader("Account & Safety")
          TasleemSurfaceCard(contentPadding = PaddingValues(0.dp)) {
            SettingNavRow(
              icon = Icons.Rounded.BarChart,
              title = strings.usageDashboardTitle,
              subtitle = "Quota, token & upload monitoring",
              testTag = "profile_usage_row",
              onClick = onOpenUsage,
            )
            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
            SettingNavRow(
              icon = Icons.Rounded.Security,
              title = strings.privacySecurityTitle,
              subtitle = "Zero-trust rules & PII guardrails",
              testTag = "profile_privacy_row",
              onClick = onOpenPrivacy,
            )
            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
            SettingNavRow(
              icon = Icons.AutoMirrored.Rounded.HelpOutline,
              title = strings.helpSupportTitle,
              subtitle = "Phase 1–7 roadmap & FAQs",
              testTag = "profile_help_row",
              onClick = onOpenHelp,
            )
          }
        }
      }

      item { Spacer(Modifier.height(16.dp)) }
    }
  }

  if (showSignOutDialog) {
    AlertDialog(
      onDismissRequest = { showSignOutDialog = false },
      title = { Text("Sign out of Tasleem AI?") },
      text = { Text("Your cloud chats remain safely stored in Firestore under ${email}. Offline local chats for this account stay cached until you sign back in.") },
      confirmButton = {
        TextButton(
          onClick = {
            showSignOutDialog = false
            onSignOut()
          },
          modifier = Modifier.testTag("profile_confirm_sign_out"),
        ) {
          Text("Sign out", color = MaterialTheme.colorScheme.error)
        }
      },
      dismissButton = {
        TextButton(onClick = { showSignOutDialog = false }) {
          Text("Cancel")
        }
      },
    )
  }
}

@Composable
fun SettingsScreen(
  preferences: UserPreferences,
  currentLanguage: AppLanguage,
  onSelectTheme: (ThemeMode) -> Unit,
  onChangeVoiceSpeed: (Float) -> Unit,
  onToggleMemory: (Boolean) -> Unit,
  onOpenLanguage: () -> Unit,
  onOpenPrivacy: () -> Unit,
  onOpenUsage: () -> Unit,
  onReplayOnboarding: () -> Unit,
  onBack: () -> Unit,
) {
  val strings = LocalAppStrings.current
  AmbientGlowBackdrop {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .statusBarsPadding()
        .navigationBarsPadding(),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      TasleemTopBar(title = strings.settingsTitle, onBack = onBack)
      LazyColumn(
        modifier = Modifier
          .fillMaxSize()
          .widthIn(max = 840.dp),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
      ) {
        item {
          Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionHeader(strings.appearance)
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              ThemeOptionCard(
                label = strings.themeDark,
                icon = Icons.Rounded.DarkMode,
                selected = preferences.themeMode == ThemeMode.DARK,
                testTag = "settings_theme_dark",
                onClick = { onSelectTheme(ThemeMode.DARK) },
                modifier = Modifier.weight(1f),
              )
              ThemeOptionCard(
                label = strings.themeLight,
                icon = Icons.Rounded.LightMode,
                selected = preferences.themeMode == ThemeMode.LIGHT,
                testTag = "settings_theme_light",
                onClick = { onSelectTheme(ThemeMode.LIGHT) },
                modifier = Modifier.weight(1f),
              )
              ThemeOptionCard(
                label = strings.themeSystem,
                icon = Icons.Rounded.BrightnessAuto,
                selected = preferences.themeMode == ThemeMode.SYSTEM,
                testTag = "settings_theme_system",
                onClick = { onSelectTheme(ThemeMode.SYSTEM) },
                modifier = Modifier.weight(1f),
              )
            }
          }
        }

        item {
          Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionHeader("Voice & Memory")
            TasleemSurfaceCard {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text("Default speech speed", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(
                  text = String.format("%.2fx", preferences.voiceSpeed),
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.primary,
                )
              }
              Slider(
                value = preferences.voiceSpeed,
                onValueChange = onChangeVoiceSpeed,
                valueRange = 0.5f..2.0f,
                steps = 5,
              )
              HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                  modifier = Modifier.weight(1f),
                ) {
                  Icon(Icons.Rounded.Psychology, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                  Column {
                    Text(strings.personalMemory, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text("Require explicit approval", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                  }
                }
                Switch(
                  checked = preferences.memoryConsentEnabled,
                  onCheckedChange = onToggleMemory,
                  modifier = Modifier.testTag("settings_memory_switch"),
                )
              }
            }
          }
        }

        item {
          TasleemSurfaceCard(contentPadding = PaddingValues(0.dp)) {
            SettingNavRow(
              icon = Icons.Rounded.Translate,
              title = strings.languageSettingsTitle,
              trailingText = currentLanguage.nativeName,
              onClick = onOpenLanguage,
            )
            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
            SettingNavRow(
              icon = Icons.Rounded.BarChart,
              title = strings.usageDashboardTitle,
              onClick = onOpenUsage,
            )
            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
            SettingNavRow(
              icon = Icons.Rounded.Security,
              title = strings.privacySecurityTitle,
              onClick = onOpenPrivacy,
            )
            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
            SettingNavRow(
              icon = Icons.Rounded.RestartAlt,
              title = "Replay onboarding tour",
              subtitle = "Preview the welcome carousel again",
              testTag = "settings_replay_onboarding",
              onClick = onReplayOnboarding,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun ThemeOptionCard(
  label: String,
  icon: ImageVector,
  selected: Boolean,
  testTag: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    onClick = onClick,
    modifier = modifier.testTag(testTag),
    shape = RoundedCornerShape(18.dp),
    color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
    else MaterialTheme.colorScheme.surfaceContainer,
    border = BorderStroke(
      width = if (selected) 1.5.dp else 1.dp,
      color = if (selected) MaterialTheme.colorScheme.primary else TasleemThemeTokens.extended.cardBorder,
    ),
  ) {
    Column(
      modifier = Modifier.padding(vertical = 16.dp, horizontal = 8.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Text(
        text = label,
        style = MaterialTheme.typography.labelLarge,
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
      )
    }
  }
}

@Composable
fun LanguageSettingsScreen(
  selectedCode: String,
  autoDetectEnabled: Boolean,
  onSelectLanguage: (String) -> Unit,
  onToggleAutoDetect: (Boolean) -> Unit,
  onBack: () -> Unit,
) {
  val strings = LocalAppStrings.current
  var query by rememberSaveable { mutableStateOf("") }

  val filtered = remember(query) {
    if (query.isBlank()) SupportedLanguages.all
    else SupportedLanguages.all.filter {
      it.englishName.contains(query, ignoreCase = true) ||
        it.nativeName.contains(query, ignoreCase = true) ||
        it.code.contains(query, ignoreCase = true)
    }
  }

  AmbientGlowBackdrop {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .statusBarsPadding()
        .navigationBarsPadding(),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      TasleemTopBar(
        title = strings.languageSettingsTitle,
        subtitle = "Instant UI & RTL switching",
        onBack = onBack,
      )
      LazyColumn(
        modifier = Modifier
          .fillMaxSize()
          .widthIn(max = 840.dp),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        item {
          TasleemSurfaceCard {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                Text(strings.autoDetectLang, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(strings.autoDetectLangDesc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              }
              Switch(
                checked = autoDetectEnabled,
                onCheckedChange = onToggleAutoDetect,
                modifier = Modifier.testTag("lang_auto_detect_switch"),
              )
            }
          }
        }

        item {
          OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text(strings.searchLanguages) },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = stringResource(R.string.cd_search)) },
            trailingIcon = {
              if (query.isNotEmpty()) {
                IconButton(onClick = { query = "" }) {
                  Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.cd_clear_search))
                }
              }
            },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
              .fillMaxWidth()
              .testTag("lang_search_input"),
          )
        }

        items(filtered, key = { it.code }) { language ->
          val selected = language.code == selectedCode
          Surface(
            modifier = Modifier
              .fillMaxWidth()
              .testTag("lang_item_${language.code}")
              .minimumInteractiveComponentSize()
              .clickable { onSelectLanguage(language.code) },
            shape = RoundedCornerShape(16.dp),
            color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
            else MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(
              width = if (selected) 1.4.dp else 1.dp,
              color = if (selected) MaterialTheme.colorScheme.primary else TasleemThemeTokens.extended.cardBorder,
            ),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Text(language.nativeName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                  if (language.isRtl) {
                    Surface(
                      shape = RoundedCornerShape(6.dp),
                      color = MaterialTheme.colorScheme.tertiaryContainer,
                    ) {
                      Text(
                        text = "RTL",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                      )
                    }
                  }
                  if (language.hasFullUiTranslation) {
                    Surface(
                      shape = RoundedCornerShape(6.dp),
                      color = MaterialTheme.colorScheme.secondaryContainer,
                    ) {
                      Text(
                        text = "FULL UI",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                      )
                    }
                  }
                }
                Text(
                  text = "${language.englishName} • ${language.region}",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              if (selected) {
                Icon(
                  imageVector = Icons.Rounded.CheckCircle,
                  contentDescription = "Selected",
                  tint = MaterialTheme.colorScheme.primary,
                )
              }
            }
          }
        }

        item { Spacer(Modifier.height(16.dp)) }
      }
    }
  }
}
