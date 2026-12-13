package com.example.ui.screens.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.ImageSearch
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.data.local.ConversationEntity
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.LocalAppStrings
import com.example.core.model.AiMode
import com.example.core.model.SpecializedModes
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.TasleemSurfaceCard
import com.example.ui.components.accentPairForIndex
import com.example.ui.screens.chat.ConnectivityBadge
import com.example.ui.theme.TasleemThemeTokens

@Composable
fun HomeDashboardScreen(
  currentLanguage: AppLanguage,
  isDarkTheme: Boolean,
  isOnline: Boolean,
  recentConversations: List<ConversationEntity>,
  onToggleTheme: () -> Unit,
  onOpenLanguageSettings: () -> Unit,
  onOpenChat: (conversationId: String?, modeId: String, prompt: String) -> Unit,
  onOpenVoice: () -> Unit,
  onOpenImageStudio: () -> Unit,
  onOpenDocumentStudio: () -> Unit,
  onOpenResearch: () -> Unit,
  onOpenExplore: () -> Unit,
  onOpenChats: () -> Unit,
  onOpenRoadmap: () -> Unit,
) {
  val strings = LocalAppStrings.current
  val ext = TasleemThemeTokens.extended

  Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      modifier = Modifier
        .fillMaxSize()
        .widthIn(max = 840.dp),
      contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
      verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
      // Top header bar
      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Image(
              painter = painterResource(R.drawable.ic_tasleem_mark_1796530466972),
              contentDescription = stringResource(R.string.cd_app_emblem),
              contentScale = ContentScale.Crop,
              modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(12.dp)),
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text(
                text = strings.appName,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
              )
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Surface(
                  onClick = onOpenRoadmap,
                  shape = RoundedCornerShape(99.dp),
                  color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                  modifier = Modifier.testTag("home_phase_pill"),
                ) {
                  Text(
                    text = "CLOUD SYNC • GEMINI",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                  )
                }
                ConnectivityBadge(isOnline = isOnline)
              }
            }
          }

          Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(
              onClick = onOpenLanguageSettings,
              shape = RoundedCornerShape(12.dp),
              color = MaterialTheme.colorScheme.surfaceContainer,
              border = BorderStroke(1.dp, ext.cardBorder),
              modifier = Modifier.testTag("home_language_button"),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                Icon(
                  imageVector = Icons.Rounded.Translate,
                  contentDescription = strings.languageSettingsTitle,
                  modifier = Modifier.size(16.dp),
                  tint = MaterialTheme.colorScheme.primary,
                )
                Text(
                  text = currentLanguage.code.uppercase(),
                  style = MaterialTheme.typography.labelSmall,
                )
              }
            }

            IconButton(
              onClick = onToggleTheme,
              modifier = Modifier.testTag("home_theme_toggle"),
            ) {
              Icon(
                imageVector = if (isDarkTheme) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                contentDescription = stringResource(R.string.cd_theme_toggle),
              )
            }
          }
        }
      }

      // Hero Prompt Card
      item {
        Surface(
          onClick = { onOpenChat(null, "general", "") },
          shape = RoundedCornerShape(26.dp),
          border = BorderStroke(1.2.dp, ext.cardBorderHighlight),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("home_ask_card"),
        ) {
          Box(modifier = Modifier.fillMaxWidth()) {
            Image(
              painter = painterResource(R.drawable.img_explore_hero_1796530469986),
              contentDescription = stringResource(R.string.cd_hero_banner),
              contentScale = ContentScale.Crop,
              modifier = Modifier.matchParentSize(),
            )
            Box(
              modifier = Modifier
                .matchParentSize()
                .background(
                  Brush.verticalGradient(
                    listOf(
                      Color(0xCC060913),
                      Color(0xE8090E1E),
                    )
                  )
                )
            )
            Column(
              modifier = Modifier.padding(20.dp),
              verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
              Text(
                text = strings.greetingTitle,
                style = MaterialTheme.typography.headlineLarge,
                color = Color.White,
              )
              Text(
                text = if (isOnline) strings.greetingSubtitle else "Offline mode active — browse saved chats or queue a prompt for Gemini",
                style = MaterialTheme.typography.bodyMedium,
                color = Color(0xFFC8D2F0),
              )
              Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color(0xFF141C34).copy(alpha = 0.92f),
                border = BorderStroke(1.dp, Color(0x558B6CFF)),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f),
                  ) {
                    Icon(
                      imageVector = Icons.Rounded.AutoAwesome,
                      contentDescription = null,
                      tint = Color(0xFF947BFF),
                      modifier = Modifier.size(18.dp),
                    )
                    Text(
                      text = strings.askPlaceholder,
                      style = MaterialTheme.typography.bodyMedium,
                      color = Color(0xFFA8B3D1),
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                  Box(
                    modifier = Modifier
                      .size(32.dp)
                      .clip(CircleShape)
                      .background(Brush.horizontalGradient(listOf(ext.gradientStart, ext.gradientEnd))),
                    contentAlignment = Alignment.Center,
                  ) {
                    Icon(
                      imageVector = Icons.Rounded.GraphicEq,
                      contentDescription = stringResource(R.string.cd_voice_input),
                      tint = Color.White,
                      modifier = Modifier.size(16.dp),
                    )
                  }
                }
              }
            }
          }
        }
      }

      // Quick Studios 2x2 grid
      item {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
          SectionHeader(title = strings.quickStudios)
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            StudioQuickTile(
              title = strings.voiceStudio,
              subtitle = "Live STT & TTS",
              icon = Icons.Rounded.GraphicEq,
              accentIndex = 0,
              testTag = "home_studio_voice",
              onClick = onOpenVoice,
              modifier = Modifier.weight(1f),
            )
            StudioQuickTile(
              title = strings.imageStudio,
              subtitle = "Camera & Gemini Vision",
              icon = Icons.Rounded.ImageSearch,
              accentIndex = 1,
              testTag = "home_studio_image",
              onClick = onOpenImageStudio,
              modifier = Modifier.weight(1f),
            )
          }
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            StudioQuickTile(
              title = strings.documentStudio,
              subtitle = "Safe Parse & AI Q&A",
              icon = Icons.Rounded.Description,
              accentIndex = 2,
              testTag = "home_studio_docs",
              onClick = onOpenDocumentStudio,
              modifier = Modifier.weight(1f),
            )
            StudioQuickTile(
              title = strings.researchWorkspace,
              subtitle = "Live Search & Citations",
              icon = Icons.Rounded.Public,
              accentIndex = 1,
              testTag = "home_studio_research",
              onClick = onOpenResearch,
              modifier = Modifier.weight(1f),
            )
          }
        }
      }

      // Specialized Modes strip
      item {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          SectionHeader(
            title = strings.specializedModes,
            actionLabel = strings.seeAll,
            onAction = onOpenExplore,
          )
          LazyRow(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(vertical = 2.dp),
          ) {
            items(SpecializedModes.all.take(6), key = { it.id }) { mode ->
              CompactModeCard(
                mode = mode,
                onClick = { onOpenChat(null, mode.id, "") },
              )
            }
          }
        }
      }

      // Recent Activity
      item {
        SectionHeader(
          title = strings.recentActivity,
          actionLabel = if (recentConversations.isNotEmpty()) strings.seeAll else null,
          onAction = if (recentConversations.isNotEmpty()) onOpenChats else null,
        )
      }

      if (recentConversations.isEmpty()) {
        item {
          EmptyStateCard(
            icon = Icons.Rounded.ChatBubbleOutline,
            title = strings.noRecentChatsTitle,
            description = strings.noRecentChatsBody,
            actionLabel = strings.startNewChat,
            actionTestTag = "home_new_chat_button",
            onAction = { onOpenChat(null, "general", "") },
          )
        }
      } else {
        items(recentConversations.take(4), key = { it.id }) { conv ->
          val mode = remember(conv.modeId) { SpecializedModes.findById(conv.modeId) }
          val (accent, accentContainer) = accentPairForIndex(mode.accentIndex)
          TasleemSurfaceCard(
            onClick = { onOpenChat(conv.id, conv.modeId, "") },
            cornerRadius = 16.dp,
            contentPadding = PaddingValues(14.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Box(
                modifier = Modifier
                  .size(36.dp)
                  .clip(RoundedCornerShape(10.dp))
                  .background(accentContainer.copy(alpha = 0.8f)),
                contentAlignment = Alignment.Center,
              ) {
                Icon(mode.icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
              }
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = conv.title,
                  style = MaterialTheme.typography.titleSmall,
                  fontWeight = FontWeight.SemiBold,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                if (conv.lastMessagePreview.isNotBlank()) {
                  Text(
                    text = conv.lastMessagePreview,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
              }
              Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }

      item { Spacer(Modifier.height(16.dp)) }
    }
  }
}

@Composable
private fun StudioQuickTile(
  title: String,
  subtitle: String,
  icon: ImageVector,
  accentIndex: Int,
  testTag: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val (accent, accentContainer) = accentPairForIndex(accentIndex)
  TasleemSurfaceCard(
    onClick = onClick,
    modifier = modifier.testTag(testTag),
    cornerRadius = 20.dp,
    contentPadding = PaddingValues(16.dp),
  ) {
    Box(
      modifier = Modifier
        .size(42.dp)
        .clip(RoundedCornerShape(13.dp))
        .background(accentContainer.copy(alpha = 0.78f)),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = accent,
        modifier = Modifier.size(22.dp),
      )
    }
    Spacer(Modifier.height(14.dp))
    Text(
      text = title,
      style = MaterialTheme.typography.titleSmall,
      fontWeight = FontWeight.SemiBold,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
    Spacer(Modifier.height(2.dp))
    Text(
      text = subtitle,
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

@Composable
private fun CompactModeCard(
  mode: AiMode,
  onClick: () -> Unit,
) {
  val (accent, accentContainer) = accentPairForIndex(mode.accentIndex)
  TasleemSurfaceCard(
    onClick = onClick,
    modifier = Modifier
      .width(156.dp)
      .testTag("home_mode_${mode.id}"),
    cornerRadius = 18.dp,
    contentPadding = PaddingValues(14.dp),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Box(
        modifier = Modifier
          .size(34.dp)
          .clip(RoundedCornerShape(10.dp))
          .background(accentContainer.copy(alpha = 0.78f)),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = mode.icon,
          contentDescription = null,
          tint = accent,
          modifier = Modifier.size(18.dp),
        )
      }
      Text(
        text = mode.shortTitle,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
    Spacer(Modifier.height(10.dp))
    Text(
      text = mode.description,
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      maxLines = 2,
      overflow = TextOverflow.Ellipsis,
    )
  }
}
