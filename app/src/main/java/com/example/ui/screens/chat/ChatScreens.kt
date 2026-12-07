package com.example.ui.screens.chat

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Functions
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.i18n.LocalAppStrings
import com.example.core.model.SpecializedModes
import com.example.ui.components.AmbientGlowBackdrop
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.PhaseIntegrationBanner
import com.example.ui.components.ShimmerSkeletonCard
import com.example.ui.components.TasleemSurfaceCard
import com.example.ui.components.TasleemTopBar
import com.example.ui.components.accentPairForIndex
import com.example.ui.theme.TasleemThemeTokens

@Composable
fun ChatHistoryScreen(
  onNewChat: (modeId: String) -> Unit,
) {
  val strings = LocalAppStrings.current
  var query by rememberSaveable { mutableStateOf("") }
  var selectedFilter by rememberSaveable { mutableStateOf("All") }
  var previewSkeleton by rememberSaveable { mutableStateOf(false) }
  val filters = remember { listOf("All", "Pinned", "Coding", "Research", "Voice") }

  Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      modifier = Modifier
        .fillMaxSize()
        .widthIn(max = 840.dp),
      contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = strings.navChats,
            style = MaterialTheme.typography.headlineLarge,
          )
          TextButton(
            onClick = { previewSkeleton = !previewSkeleton },
            modifier = Modifier.testTag("chats_skeleton_toggle"),
          ) {
            Text(if (previewSkeleton) "Show empty" else "Preview skeleton")
          }
        }
      }

      item {
        OutlinedTextField(
          value = query,
          onValueChange = { query = it },
          placeholder = { Text(strings.searchChats) },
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
            .testTag("chats_search_input"),
        )
      }

      item {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          items(filters) { filter ->
            FilterChip(
              selected = selectedFilter == filter,
              onClick = { selectedFilter = filter },
              label = { Text(filter) },
            )
          }
        }
      }

      if (previewSkeleton) {
        items(4) { ShimmerSkeletonCard() }
      } else {
        item {
          EmptyStateCard(
            icon = Icons.Rounded.History,
            title = if (query.isBlank()) strings.noRecentChatsTitle else "No matches for \"$query\"",
            description = "Saved conversations with rename, delete, search, and pagination sync per user via Cloud Firestore in Phase 3.",
            actionLabel = strings.startNewChat,
            actionTestTag = "chats_empty_new_button",
            onAction = { onNewChat("general") },
          )
        }
        item {
          PhaseIntegrationBanner(
            phaseLabel = "Phase 2 & 3 • History Sync",
            title = "Per-User Conversation Isolation",
            description = "Conversations and message threads will be stored in Firestore under authenticated user ownership rules.",
          )
        }
      }

      item { Spacer(Modifier.height(80.dp)) }
    }

    FloatingActionButton(
      onClick = { onNewChat("general") },
      containerColor = MaterialTheme.colorScheme.primary,
      contentColor = MaterialTheme.colorScheme.onPrimary,
      modifier = Modifier
        .align(Alignment.BottomEnd)
        .padding(20.dp)
        .testTag("chats_fab_new"),
    ) {
      Icon(Icons.Rounded.Add, contentDescription = stringResource(R.string.cd_new_chat))
    }
  }
}

@Composable
fun AiChatScreen(
  initialModeId: String,
  initialPrompt: String,
  onBack: () -> Unit,
  onOpenVoice: () -> Unit,
  onOpenDocumentStudio: () -> Unit,
) {
  val strings = LocalAppStrings.current
  val ext = TasleemThemeTokens.extended
  var selectedModeId by rememberSaveable { mutableStateOf(initialModeId.ifBlank { "general" }) }
  var promptText by rememberSaveable { mutableStateOf(initialPrompt) }
  var pendingNotice by rememberSaveable { mutableStateOf<String?>(null) }

  val mode = remember(selectedModeId) { SpecializedModes.findById(selectedModeId) }
  val (accent, accentContainer) = accentPairForIndex(mode.accentIndex)

  AmbientGlowBackdrop {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .statusBarsPadding()
        .navigationBarsPadding()
        .imePadding(),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      TasleemTopBar(
        title = mode.title,
        subtitle = "Gemini Streaming • Phase 2",
        onBack = onBack,
        actions = {
          IconButton(
            onClick = onOpenVoice,
            modifier = Modifier.testTag("chat_voice_action"),
          ) {
            Icon(Icons.Rounded.GraphicEq, contentDescription = stringResource(R.string.cd_voice_input))
          }
        },
      )

      // Mode quick-switcher bar
      LazyRow(
        modifier = Modifier
          .fillMaxWidth()
          .widthIn(max = 840.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        items(SpecializedModes.all, key = { it.id }) { item ->
          FilterChip(
            selected = item.id == mode.id,
            onClick = { selectedModeId = item.id; pendingNotice = null },
            leadingIcon = {
              Icon(item.icon, contentDescription = null, modifier = Modifier.size(16.dp))
            },
            label = { Text(item.shortTitle) },
            modifier = Modifier.testTag("chat_mode_chip_${item.id}"),
          )
        }
      }

      // Main scrollable area
      LazyColumn(
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth()
          .widthIn(max = 840.dp),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        item {
          TasleemSurfaceCard(highlighted = true) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Box(
                modifier = Modifier
                  .size(44.dp)
                  .clip(RoundedCornerShape(14.dp))
                  .background(accentContainer.copy(alpha = 0.85f)),
                contentAlignment = Alignment.Center,
              ) {
                Icon(mode.icon, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
              }
              Column(modifier = Modifier.weight(1f)) {
                Text(mode.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(
                  text = mode.systemInstructionSummary,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }

        item {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            CapabilityPill(icon = Icons.Rounded.Code, label = "Code blocks", modifier = Modifier.weight(1f))
            CapabilityPill(icon = Icons.Rounded.TableChart, label = "Tables", modifier = Modifier.weight(1f))
            CapabilityPill(icon = Icons.Rounded.Functions, label = "Math", modifier = Modifier.weight(1f))
          }
        }

        item {
          Text(
            text = "Starter prompts",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }

        items(mode.starterPrompts) { suggestion ->
          TasleemSurfaceCard(
            onClick = { promptText = suggestion; pendingNotice = null },
            cornerRadius = 16.dp,
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.ChatBubbleOutline,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(18.dp),
              )
              Text(
                text = suggestion,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }

        if (pendingNotice != null) {
          item {
            PhaseIntegrationBanner(
              phaseLabel = "Phase 2 • Real Gemini API",
              title = "Draft Captured — Streaming Connects Next",
              description = pendingNotice!!,
            )
          }
        } else {
          item {
            PhaseIntegrationBanner(
              phaseLabel = "Phase 2 • Firebase AI Logic",
              title = "Live Streaming Chat Ready to Connect",
              description = "No simulated bot replies are used. Real Gemini streaming, stop/regenerate, edit prompt, copy, and feedback controls activate in Phase 2.",
            )
          }
        }
      }

      // Composer dock
      Surface(
        modifier = Modifier
          .fillMaxWidth()
          .widthIn(max = 840.dp)
          .padding(horizontal = 16.dp, vertical = 10.dp),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, ext.cardBorder),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          IconButton(
            onClick = onOpenDocumentStudio,
            modifier = Modifier.testTag("chat_attach_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.AttachFile,
              contentDescription = stringResource(R.string.cd_attach_file),
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          OutlinedTextField(
            value = promptText,
            onValueChange = { promptText = it },
            placeholder = { Text(strings.askPlaceholder, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            maxLines = 4,
            colors = OutlinedTextFieldDefaults.colors(
              focusedBorderColor = Color.Transparent,
              unfocusedBorderColor = Color.Transparent,
              focusedContainerColor = Color.Transparent,
              unfocusedContainerColor = Color.Transparent,
            ),
            modifier = Modifier
              .weight(1f)
              .testTag("chat_composer_input"),
          )
          val canSend = promptText.isNotBlank()
          IconButton(
            onClick = {
              if (canSend) {
                pendingNotice = "Your prompt for ${mode.title} (\"${promptText.trim().take(80)}\") is ready. Enable Phase 2 to connect real Gemini streaming responses."
              }
            },
            enabled = canSend,
            modifier = Modifier
              .size(44.dp)
              .clip(CircleShape)
              .background(
                if (canSend) Brush.horizontalGradient(listOf(ext.gradientStart, ext.gradientEnd))
                else Brush.horizontalGradient(listOf(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.surfaceVariant))
              )
              .testTag("chat_send_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.Send,
              contentDescription = stringResource(R.string.cd_send_message),
              tint = if (canSend) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(18.dp),
            )
          }
        }
      }
    }
  }
}

@Composable
private fun CapabilityPill(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  label: String,
  modifier: Modifier = Modifier,
) {
  Surface(
    modifier = modifier,
    shape = RoundedCornerShape(12.dp),
    color = MaterialTheme.colorScheme.surfaceContainer,
    border = BorderStroke(1.dp, TasleemThemeTokens.extended.cardBorder),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.Center,
    ) {
      Icon(icon, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
      Spacer(Modifier.size(6.dp))
      Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
  }
}
