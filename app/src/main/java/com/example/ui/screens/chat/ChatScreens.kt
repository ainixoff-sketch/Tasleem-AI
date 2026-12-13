package com.example.ui.screens.chat

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.ImageSearch
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.ThumbDown
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.data.local.ChatMessageEntity
import com.example.core.data.local.ConversationEntity
import com.example.core.data.local.MessageFeedback
import com.example.core.data.local.MessageRole
import com.example.core.data.local.MessageStatus
import com.example.core.data.remote.CloudModeInstruction
import com.example.core.i18n.LocalAppStrings
import com.example.core.memory.MemoryCandidate
import com.example.core.memory.ResponseTone
import com.example.core.model.SpecializedModes
import com.example.core.state.ChatScreenUiState
import com.example.core.state.StreamUiState
import com.example.ui.components.AmbientGlowBackdrop
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MarkdownMessageContent
import com.example.ui.components.ShimmerSkeletonCard
import com.example.ui.components.TasleemSurfaceCard
import com.example.ui.components.TasleemTopBar
import com.example.ui.components.accentPairForIndex
import com.example.ui.screens.explore.ModeCustomizationDialog
import com.example.ui.theme.TasleemThemeTokens
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

@Composable
fun ChatHistoryScreen(
  conversations: List<ConversationEntity>,
  isOnline: Boolean,
  onSearchQueryChanged: (String) -> Unit,
  onFilterChanged: (String) -> Unit,
  onOpenConversation: (conversationId: String, modeId: String) -> Unit,
  onRenameConversation: (conversationId: String, newTitle: String) -> Unit,
  onTogglePin: (ConversationEntity) -> Unit,
  onDeleteConversation: (conversationId: String) -> Unit,
  onNewChat: (modeId: String) -> Unit,
) {
  val strings = LocalAppStrings.current
  var query by rememberSaveable { mutableStateOf("") }
  var selectedFilter by rememberSaveable { mutableStateOf("All") }
  var renameTarget by remember { mutableStateOf<ConversationEntity?>(null) }
  var deleteTarget by remember { mutableStateOf<ConversationEntity?>(null) }
  val filters = remember { listOf("All", "Pinned", "General", "Coding", "Research", "Math", "Voice") }

  Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      modifier = Modifier
        .fillMaxSize()
        .widthIn(max = 840.dp),
      contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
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
          ConnectivityBadge(isOnline = isOnline)
        }
      }

      item {
        OutlinedTextField(
          value = query,
          onValueChange = {
            query = it
            onSearchQueryChanged(it)
          },
          placeholder = { Text(strings.searchChats) },
          leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = stringResource(R.string.cd_search)) },
          trailingIcon = {
            if (query.isNotEmpty()) {
              IconButton(
                onClick = {
                  query = ""
                  onSearchQueryChanged("")
                }
              ) {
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
              onClick = {
                selectedFilter = filter
                onFilterChanged(filter)
              },
              label = { Text(filter) },
            )
          }
        }
      }

      if (conversations.isEmpty()) {
        item {
          EmptyStateCard(
            icon = Icons.Rounded.History,
            title = if (query.isBlank()) strings.noRecentChatsTitle else "No matches for \"$query\"",
            description = if (isOnline) {
              "Start a live Gemini conversation. Every message is also saved locally on your device for offline access."
            } else {
              "You are currently offline. Saved conversations stay readable here, and new prompts queue until internet returns."
            },
            actionLabel = strings.startNewChat,
            actionTestTag = "chats_empty_new_button",
            onAction = { onNewChat("general") },
          )
        }
      } else {
        items(conversations, key = { it.id }) { conversation ->
          ConversationHistoryCard(
            conversation = conversation,
            onClick = { onOpenConversation(conversation.id, conversation.modeId) },
            onPin = { onTogglePin(conversation) },
            onRename = { renameTarget = conversation },
            onDelete = { deleteTarget = conversation },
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

  renameTarget?.let { target ->
    RenameConversationDialog(
      currentTitle = target.title,
      onDismiss = { renameTarget = null },
      onConfirm = { newTitle ->
        onRenameConversation(target.id, newTitle)
        renameTarget = null
      },
    )
  }

  deleteTarget?.let { target ->
    AlertDialog(
      onDismissRequest = { deleteTarget = null },
      title = { Text("Delete conversation?") },
      text = { Text("\"${target.title}\" and its local messages will be removed from this device.") },
      confirmButton = {
        TextButton(
          onClick = {
            onDeleteConversation(target.id)
            deleteTarget = null
          }
        ) {
          Text("Delete", color = MaterialTheme.colorScheme.error)
        }
      },
      dismissButton = {
        TextButton(onClick = { deleteTarget = null }) { Text("Cancel") }
      },
    )
  }
}

@Composable
private fun ConversationHistoryCard(
  conversation: ConversationEntity,
  onClick: () -> Unit,
  onPin: () -> Unit,
  onRename: () -> Unit,
  onDelete: () -> Unit,
) {
  val mode = remember(conversation.modeId) { SpecializedModes.findById(conversation.modeId) }
  val (accent, accentContainer) = accentPairForIndex(mode.accentIndex)
  var menuExpanded by remember { mutableStateOf(false) }

  TasleemSurfaceCard(
    onClick = onClick,
    highlighted = conversation.isPinned,
    cornerRadius = 18.dp,
    contentPadding = PaddingValues(14.dp),
    modifier = Modifier
      .fillMaxWidth()
      .testTag("conversation_card_${conversation.id}"),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.Top,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Box(
        modifier = Modifier
          .size(40.dp)
          .clip(RoundedCornerShape(12.dp))
          .background(accentContainer.copy(alpha = 0.8f)),
        contentAlignment = Alignment.Center,
      ) {
        Icon(mode.icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
      }

      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          if (conversation.isPinned) {
            Icon(
              imageVector = Icons.Rounded.PushPin,
              contentDescription = "Pinned",
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(14.dp),
            )
          }
          Text(
            text = conversation.title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
          )
        }
        if (conversation.lastMessagePreview.isNotBlank()) {
          Text(
            text = conversation.lastMessagePreview,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )
        }
        Row(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = mode.shortTitle,
            style = MaterialTheme.typography.labelSmall,
            color = accent,
          )
          Text(
            text = "•",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Text(
            text = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT)
              .format(Date(conversation.updatedAt)),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      Box {
        IconButton(
          onClick = { menuExpanded = true },
          modifier = Modifier.size(36.dp),
        ) {
          Icon(Icons.Rounded.MoreVert, contentDescription = "Conversation actions")
        }
        DropdownMenu(
          expanded = menuExpanded,
          onDismissRequest = { menuExpanded = false },
        ) {
          DropdownMenuItem(
            text = { Text(if (conversation.isPinned) "Unpin" else "Pin to top") },
            leadingIcon = { Icon(Icons.Rounded.PushPin, contentDescription = null) },
            onClick = { menuExpanded = false; onPin() },
          )
          DropdownMenuItem(
            text = { Text("Rename") },
            leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
            onClick = { menuExpanded = false; onRename() },
          )
          DropdownMenuItem(
            text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
            leadingIcon = { Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            onClick = { menuExpanded = false; onDelete() },
          )
        }
      }
    }
  }
}

@Composable
fun AiChatScreen(
  uiState: ChatScreenUiState,
  initialPrompt: String,
  memoryEnabled: Boolean = true,
  modeCustomInstruction: CloudModeInstruction? = null,
  guardrailWarning: String? = null,
  onSelectMode: (String) -> Unit,
  onSendPrompt: (String) -> Unit,
  onStopGeneration: () -> Unit,
  onRegenerateLast: () -> Unit,
  onBeginEditPrompt: (ChatMessageEntity) -> Unit,
  onCancelEditPrompt: () -> Unit,
  onRetryMessage: (String) -> Unit,
  onFlushQueued: () -> Unit,
  onFeedback: (messageId: String, feedback: MessageFeedback) -> Unit,
  onRenameConversation: (String) -> Unit,
  onNewChat: () -> Unit,
  onDismissError: () -> Unit,
  onApproveMemoryCandidate: (MemoryCandidate) -> Unit = {},
  onDismissMemoryCandidate: () -> Unit = {},
  onSaveModeCustomization: (String, String, ResponseTone) -> Boolean = { _, _, _ -> true },
  onResetModeCustomization: (String) -> Unit = {},
  onClearGuardrailWarning: () -> Unit = {},
  onOpenMemoryManager: () -> Unit = {},
  onBack: () -> Unit,
  onOpenVoice: () -> Unit,
  onOpenImageStudio: () -> Unit,
  onOpenDocumentStudio: () -> Unit,
) {
  val strings = LocalAppStrings.current
  val ext = TasleemThemeTokens.extended
  var composerText by rememberSaveable { mutableStateOf(initialPrompt) }
  var showRenameDialog by remember { mutableStateOf(false) }
  var showModeCustomizeDialog by remember { mutableStateOf(false) }
  var showAttachMenu by remember { mutableStateOf(false) }
  val listState = rememberLazyListState()

  val mode = remember(uiState.modeId) { SpecializedModes.findById(uiState.modeId) }
  val (accent, accentContainer) = accentPairForIndex(mode.accentIndex)
  val isGenerating = uiState.streamState is StreamUiState.Loading || uiState.streamState is StreamUiState.Streaming
  val queuedCount = remember(uiState.messages) {
    uiState.messages.count { it.statusEnum == MessageStatus.QUEUED_OFFLINE }
  }

  // Populate composer when entering edit mode
  LaunchedEffect(uiState.editingMessageId) {
    val editId = uiState.editingMessageId
    if (editId != null) {
      val msg = uiState.messages.firstOrNull { it.id == editId }
      if (msg != null) {
        composerText = msg.text
      }
    }
  }

  // Auto-scroll to latest message or streaming delta
  LaunchedEffect(uiState.messages.size, (uiState.streamState as? StreamUiState.Streaming)?.text?.length) {
    val totalItems = uiState.messages.size + if (isGenerating) 1 else 0
    if (totalItems > 0) {
      listState.animateScrollToItem(totalItems - 1)
    }
  }

  AmbientGlowBackdrop {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .statusBarsPadding()
        .navigationBarsPadding()
        .imePadding(),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      val activeTone = modeCustomInstruction?.let { ResponseTone.fromKey(it.responseTone) }
      val modeBadgeLabel = if (uiState.hasCustomModeInstruction || (activeTone != null && activeTone != ResponseTone.BALANCED)) {
        "${mode.shortTitle} (${activeTone?.label ?: "Custom"})"
      } else {
        mode.shortTitle
      }

      TasleemTopBar(
        title = uiState.conversationTitle.ifBlank { mode.title },
        subtitle = if (uiState.isOnline) "Gemini Live • $modeBadgeLabel" else "Offline • Local History & Queue",
        onBack = onBack,
        actions = {
          IconButton(
            onClick = {
              onClearGuardrailWarning()
              showModeCustomizeDialog = true
            },
            modifier = Modifier.testTag("chat_customize_mode_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.Tune,
              contentDescription = "Customize mode instructions",
              tint = if (uiState.hasCustomModeInstruction) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            )
          }
          if (uiState.conversationId != null) {
            IconButton(onClick = { showRenameDialog = true }) {
              Icon(Icons.Rounded.Edit, contentDescription = "Rename conversation")
            }
          }
          IconButton(
            onClick = {
              composerText = ""
              onNewChat()
            },
            modifier = Modifier.testTag("chat_new_action"),
          ) {
            Icon(Icons.Rounded.Add, contentDescription = stringResource(R.string.cd_new_chat))
          }
          IconButton(
            onClick = onOpenVoice,
            modifier = Modifier.testTag("chat_voice_action"),
          ) {
            Icon(Icons.Rounded.GraphicEq, contentDescription = stringResource(R.string.cd_voice_input))
          }
        },
      )

      // Online / Offline, Memory Consent & Mode bar
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .widthIn(max = 840.dp)
          .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        ConnectivityBadge(isOnline = uiState.isOnline)
        Surface(
          onClick = onOpenMemoryManager,
          shape = RoundedCornerShape(99.dp),
          color = if (memoryEnabled) MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.8f) else MaterialTheme.colorScheme.surfaceContainerHigh,
          border = BorderStroke(1.dp, ext.cardBorder),
          modifier = Modifier.testTag("chat_memory_badge"),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.Psychology,
              contentDescription = "Manage personal memory",
              tint = if (memoryEnabled) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(14.dp),
            )
            Text(
              text = if (memoryEnabled) "${uiState.activeMemoryCount}" else "Off",
              style = MaterialTheme.typography.labelSmall,
              color = if (memoryEnabled) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
        LazyRow(
          modifier = Modifier.weight(1f),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          items(SpecializedModes.all, key = { it.id }) { item ->
            FilterChip(
              selected = item.id == mode.id,
              onClick = { onSelectMode(item.id) },
              leadingIcon = {
                Icon(item.icon, contentDescription = null, modifier = Modifier.size(16.dp))
              },
              label = { Text(item.shortTitle) },
              modifier = Modifier.testTag("chat_mode_chip_${item.id}"),
            )
          }
        }
      }

      // Offline / Queued status banners
      AnimatedVisibility(visible = !uiState.isOnline || (uiState.isOnline && queuedCount > 0)) {
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 840.dp)
            .padding(horizontal = 16.dp, vertical = 6.dp),
        ) {
          if (!uiState.isOnline) {
            Surface(
              shape = RoundedCornerShape(14.dp),
              color = ext.warningContainer,
              border = BorderStroke(1.dp, ext.warning.copy(alpha = 0.4f)),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Icon(Icons.Rounded.CloudOff, contentDescription = null, tint = ext.warning, modifier = Modifier.size(18.dp))
                Text(
                  text = "Offline mode: Read saved chats anytime. New messages save locally and auto-send to Gemini when online.",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurface,
                  modifier = Modifier.weight(1f),
                )
              }
            }
          } else if (queuedCount > 0) {
            Surface(
              onClick = onFlushQueued,
              shape = RoundedCornerShape(14.dp),
              color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
              border = BorderStroke(1.dp, ext.cardBorderHighlight),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                  modifier = Modifier.weight(1f),
                ) {
                  Icon(Icons.Rounded.Schedule, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                  Text(
                    text = "$queuedCount queued offline message(s) ready to send",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                  )
                }
                Text(
                  text = "Send now",
                  style = MaterialTheme.typography.labelLarge,
                  color = MaterialTheme.colorScheme.primary,
                )
              }
            }
          }
        }
      }

      // Main conversation or empty starter view
      LazyColumn(
        state = listState,
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth()
          .widthIn(max = 840.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        if (uiState.messages.isEmpty() && !isGenerating) {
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
            Text(
              text = "Try a starter prompt",
              style = MaterialTheme.typography.labelLarge,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }

          items(mode.starterPrompts) { suggestion ->
            TasleemSurfaceCard(
              onClick = { composerText = suggestion },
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
        } else {
          val lastModelId = uiState.messages.lastOrNull { it.roleEnum == MessageRole.MODEL }?.id
          items(uiState.messages, key = { it.id }) { message ->
            if (message.roleEnum == MessageRole.USER) {
              UserMessageBubble(
                message = message,
                isEditing = uiState.editingMessageId == message.id,
                onEdit = { onBeginEditPrompt(message) },
                onRetry = { onRetryMessage(message.id) },
              )
            } else {
              ModelMessageBubble(
                message = message,
                isLastModelMessage = message.id == lastModelId && !isGenerating,
                onRegenerate = onRegenerateLast,
                onFeedback = { fb -> onFeedback(message.id, fb) },
              )
            }
          }
        }

        // Loading / Streaming bubble
        when (val stream = uiState.streamState) {
          is StreamUiState.Loading -> {
            item(key = "streaming_loading") {
              ShimmerSkeletonCard()
            }
          }
          is StreamUiState.Streaming -> {
            item(key = "streaming_active") {
              StreamingModelBubble(text = stream.text, modelUsed = stream.modelUsed)
            }
          }
          is StreamUiState.Error -> {
            item(key = "stream_error") {
              Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.85f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Row(
                  modifier = Modifier.padding(14.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  Icon(
                    imageVector = Icons.Rounded.ErrorOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                  )
                  Text(
                    text = stream.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.weight(1f),
                  )
                  TextButton(onClick = onDismissError) {
                    Text("Dismiss")
                  }
                }
              }
            }
          }
          StreamUiState.Idle -> Unit
        }
      }

      // Opt-in Personal Memory approval card
      AnimatedVisibility(visible = uiState.pendingMemoryCandidate != null) {
        uiState.pendingMemoryCandidate?.let { candidate ->
          Surface(
            modifier = Modifier
              .fillMaxWidth()
              .widthIn(max = 840.dp)
              .padding(horizontal = 16.dp, vertical = 4.dp)
              .testTag("chat_memory_approval_card"),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.82f),
            border = BorderStroke(1.dp, ext.cardBorderHighlight),
          ) {
            Column(
              modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Icon(
                  imageVector = Icons.Rounded.Psychology,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(18.dp),
                )
                Text(
                  text = "Save to Personal Memory? (${candidate.category.label})",
                  style = MaterialTheme.typography.labelLarge,
                  fontWeight = FontWeight.SemiBold,
                  modifier = Modifier.weight(1f),
                )
              }
              Text(
                text = candidate.content,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
              )
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                TextButton(
                  onClick = onDismissMemoryCandidate,
                  modifier = Modifier.testTag("chat_memory_dismiss_button"),
                ) {
                  Text("Dismiss")
                }
                Spacer(Modifier.width(6.dp))
                Button(
                  onClick = { onApproveMemoryCandidate(candidate) },
                  contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                  modifier = Modifier.testTag("chat_memory_approve_button"),
                ) {
                  Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                  Spacer(Modifier.width(4.dp))
                  Text("Approve")
                }
              }
            }
          }
        }
      }

      // Edit banner above composer
      AnimatedVisibility(visible = uiState.editingMessageId != null) {
        Surface(
          modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 840.dp)
            .padding(horizontal = 16.dp),
          shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
          color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(
              text = "Editing prompt — will regenerate reply from here",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.primary,
            )
            IconButton(
              onClick = {
                composerText = ""
                onCancelEditPrompt()
              },
              modifier = Modifier.size(28.dp),
            ) {
              Icon(Icons.Rounded.Close, contentDescription = "Cancel edit", modifier = Modifier.size(16.dp))
            }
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
          Box {
            IconButton(
              onClick = { showAttachMenu = true },
              modifier = Modifier.testTag("chat_attach_button"),
            ) {
              Icon(
                imageVector = Icons.Rounded.AttachFile,
                contentDescription = stringResource(R.string.cd_attach_file),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            DropdownMenu(
              expanded = showAttachMenu,
              onDismissRequest = { showAttachMenu = false },
            ) {
              DropdownMenuItem(
                text = { Text("Image Studio (Camera & OCR)") },
                leadingIcon = { Icon(Icons.Rounded.ImageSearch, contentDescription = null) },
                onClick = { showAttachMenu = false; onOpenImageStudio() },
              )
              DropdownMenuItem(
                text = { Text("Document Studio") },
                leadingIcon = { Icon(Icons.Rounded.Description, contentDescription = null) },
                onClick = { showAttachMenu = false; onOpenDocumentStudio() },
              )
            }
          }
          OutlinedTextField(
            value = composerText,
            onValueChange = { composerText = it },
            placeholder = {
              Text(
                text = if (uiState.isOnline) strings.askPlaceholder else "Offline: message will queue...",
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            },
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

          if (isGenerating) {
            IconButton(
              onClick = onStopGeneration,
              modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.errorContainer)
                .testTag("chat_stop_button"),
            ) {
              Icon(
                imageVector = Icons.Rounded.Stop,
                contentDescription = "Stop generation",
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(20.dp),
              )
            }
          } else {
            val canSend = composerText.isNotBlank()
            IconButton(
              onClick = {
                val payload = composerText
                composerText = ""
                onSendPrompt(payload)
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

    if (showModeCustomizeDialog) {
      ModeCustomizationDialog(
        mode = mode,
        currentCustomization = modeCustomInstruction,
        externalWarning = guardrailWarning,
        onDismiss = { showModeCustomizeDialog = false },
        onSave = { instruction, tone ->
          val ok = onSaveModeCustomization(mode.id, instruction, tone)
          if (ok) {
            showModeCustomizeDialog = false
          }
          ok
        },
        onReset = {
          onResetModeCustomization(mode.id)
          showModeCustomizeDialog = false
        },
      )
    }
  }

  if (showRenameDialog) {
    RenameConversationDialog(
      currentTitle = uiState.conversationTitle.ifBlank { mode.title },
      onDismiss = { showRenameDialog = false },
      onConfirm = { newTitle ->
        onRenameConversation(newTitle)
        showRenameDialog = false
      },
    )
  }
}

@Composable
private fun UserMessageBubble(
  message: ChatMessageEntity,
  isEditing: Boolean,
  onEdit: () -> Unit,
  onRetry: () -> Unit,
) {
  val ext = TasleemThemeTokens.extended
  val status = message.statusEnum
  Column(
    modifier = Modifier.fillMaxWidth(),
    horizontalAlignment = Alignment.End,
  ) {
    Surface(
      shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 20.dp, bottomEnd = 6.dp),
      color = MaterialTheme.colorScheme.primaryContainer,
      border = BorderStroke(
        width = if (isEditing) 1.5.dp else 1.dp,
        color = if (isEditing) MaterialTheme.colorScheme.primary else ext.cardBorderHighlight,
      ),
      modifier = Modifier.widthIn(max = 600.dp),
    ) {
      Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
        Text(
          text = message.text,
          style = MaterialTheme.typography.bodyLarge,
          color = MaterialTheme.colorScheme.onPrimaryContainer,
        )
        if (status == MessageStatus.QUEUED_OFFLINE || status == MessageStatus.FAILED) {
          Spacer(Modifier.height(6.dp))
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector = if (status == MessageStatus.QUEUED_OFFLINE) Icons.Rounded.Schedule else Icons.Rounded.ErrorOutline,
              contentDescription = null,
              tint = if (status == MessageStatus.QUEUED_OFFLINE) ext.warning else MaterialTheme.colorScheme.error,
              modifier = Modifier.size(14.dp),
            )
            Text(
              text = if (status == MessageStatus.QUEUED_OFFLINE) "Queued offline" else (message.errorMessage ?: "Failed"),
              style = MaterialTheme.typography.labelSmall,
              color = if (status == MessageStatus.QUEUED_OFFLINE) ext.warning else MaterialTheme.colorScheme.error,
              modifier = Modifier.weight(1f, fill = false),
            )
            TextButton(
              onClick = onRetry,
              contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
              modifier = Modifier.height(28.dp),
            ) {
              Text("Retry", style = MaterialTheme.typography.labelSmall)
            }
          }
        }
      }
    }
    Row(horizontalArrangement = Arrangement.End) {
      IconButton(onClick = onEdit, modifier = Modifier.size(32.dp)) {
        Icon(
          imageVector = Icons.Rounded.Edit,
          contentDescription = "Edit prompt",
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.size(15.dp),
        )
      }
    }
  }
}

@Composable
private fun ModelMessageBubble(
  message: ChatMessageEntity,
  isLastModelMessage: Boolean,
  onRegenerate: () -> Unit,
  onFeedback: (MessageFeedback) -> Unit,
) {
  val clipboard = LocalClipboardManager.current
  val scope = rememberCoroutineScope()
  var copied by remember { mutableStateOf(false) }
  val feedback = message.feedbackEnum

  TasleemSurfaceCard(
    modifier = Modifier.fillMaxWidth(),
    cornerRadius = 20.dp,
    contentPadding = PaddingValues(14.dp),
  ) {
    MarkdownMessageContent(text = message.text)

    Spacer(Modifier.height(10.dp))
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      val badgeText = buildString {
        append(message.modelUsed.ifBlank { "Gemini" })
        if (message.statusEnum == MessageStatus.STOPPED_PARTIAL) {
          append(" • Stopped")
        }
      }
      Text(
        text = badgeText,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(
          onClick = {
            clipboard.setText(AnnotatedString(message.text))
            copied = true
            scope.launch {
              delay(1500)
              copied = false
            }
          },
          modifier = Modifier.size(34.dp),
        ) {
          Icon(
            imageVector = if (copied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
            contentDescription = "Copy response",
            tint = if (copied) TasleemThemeTokens.extended.success else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(16.dp),
          )
        }
        if (isLastModelMessage) {
          IconButton(onClick = onRegenerate, modifier = Modifier.size(34.dp)) {
            Icon(
              imageVector = Icons.Rounded.Refresh,
              contentDescription = "Regenerate response",
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(16.dp),
            )
          }
        }
        IconButton(
          onClick = {
            onFeedback(if (feedback == MessageFeedback.UP) MessageFeedback.NONE else MessageFeedback.UP)
          },
          modifier = Modifier.size(34.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.ThumbUp,
            contentDescription = "Helpful",
            tint = if (feedback == MessageFeedback.UP) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(16.dp),
          )
        }
        IconButton(
          onClick = {
            onFeedback(if (feedback == MessageFeedback.DOWN) MessageFeedback.NONE else MessageFeedback.DOWN)
          },
          modifier = Modifier.size(34.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.ThumbDown,
            contentDescription = "Needs improvement",
            tint = if (feedback == MessageFeedback.DOWN) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(16.dp),
          )
        }
      }
    }
  }
}

@Composable
private fun StreamingModelBubble(
  text: String,
  modelUsed: String,
) {
  TasleemSurfaceCard(
    highlighted = true,
    cornerRadius = 20.dp,
    contentPadding = PaddingValues(14.dp),
    modifier = Modifier.fillMaxWidth(),
  ) {
    MarkdownMessageContent(text = text)
    Spacer(Modifier.height(8.dp))
    Text(
      text = "Streaming • $modelUsed",
      style = MaterialTheme.typography.labelSmall,
      color = MaterialTheme.colorScheme.primary,
    )
  }
}

@Composable
fun ConnectivityBadge(isOnline: Boolean) {
  val ext = TasleemThemeTokens.extended
  Surface(
    shape = RoundedCornerShape(99.dp),
    color = if (isOnline) ext.successContainer else ext.warningContainer,
    border = BorderStroke(
      1.dp,
      if (isOnline) ext.success.copy(alpha = 0.4f) else ext.warning.copy(alpha = 0.45f),
    ),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
      Icon(
        imageVector = if (isOnline) Icons.Rounded.CloudDone else Icons.Rounded.CloudOff,
        contentDescription = null,
        tint = if (isOnline) ext.success else ext.warning,
        modifier = Modifier.size(14.dp),
      )
      Text(
        text = if (isOnline) "ONLINE" else "OFFLINE",
        style = MaterialTheme.typography.labelSmall,
        color = if (isOnline) ext.success else ext.warning,
      )
    }
  }
}

@Composable
private fun RenameConversationDialog(
  currentTitle: String,
  onDismiss: () -> Unit,
  onConfirm: (String) -> Unit,
) {
  var title by rememberSaveable(currentTitle) { mutableStateOf(currentTitle) }
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Rename conversation") },
    text = {
      OutlinedTextField(
        value = title,
        onValueChange = { title = it },
        singleLine = true,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth(),
      )
    },
    confirmButton = {
      TextButton(
        onClick = { onConfirm(title) },
        enabled = title.isNotBlank(),
      ) { Text("Save") }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancel") }
    },
  )
}
