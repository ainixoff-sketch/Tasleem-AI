package com.example.ui.screens.library

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ImageSearch
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.data.remote.CloudMemory
import com.example.core.i18n.LocalAppStrings
import com.example.core.memory.MemoryCategory
import com.example.core.memory.MemoryGuardrail
import com.example.core.memory.MemoryGuardrailResult
import com.example.core.state.MemoryAndModesUiState
import com.example.ui.components.AmbientGlowBackdrop
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.SettingNavRow
import com.example.ui.components.TasleemSurfaceCard
import com.example.ui.components.TasleemTopBar
import com.example.ui.theme.TasleemThemeTokens

@Composable
fun LibraryHubScreen(
  memoryEnabled: Boolean,
  approvedMemoryCount: Int = 0,
  onOpenMemory: () -> Unit,
  onOpenSavedItems: () -> Unit,
  onOpenDocuments: () -> Unit,
  onOpenImages: () -> Unit,
  onOpenResearch: () -> Unit,
) {
  val strings = LocalAppStrings.current
  Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      modifier = Modifier
        .fillMaxSize()
        .widthIn(max = 840.dp),
      contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
      verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
      item {
        Text(
          text = strings.libraryTitle,
          style = MaterialTheme.typography.headlineLarge,
        )
      }

      item {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          SectionHeader("Knowledge & Memory")
          TasleemSurfaceCard(contentPadding = PaddingValues(0.dp)) {
            SettingNavRow(
              icon = Icons.Rounded.Psychology,
              title = strings.personalMemory,
              subtitle = "User-approved context & preferences",
              trailingText = if (memoryEnabled) "$approvedMemoryCount active" else "Paused",
              testTag = "library_memory_row",
              onClick = onOpenMemory,
            )
            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
            SettingNavRow(
              icon = Icons.Rounded.Bookmarks,
              title = strings.savedItems,
              subtitle = "Bookmarked responses, code & summaries",
              trailingText = "0",
              testTag = "library_saved_row",
              onClick = onOpenSavedItems,
            )
          }
        }
      }

      item {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          SectionHeader("Analysis Workspaces")
          TasleemSurfaceCard(contentPadding = PaddingValues(0.dp)) {
            SettingNavRow(
              icon = Icons.Rounded.Description,
              title = strings.documentStudio,
              subtitle = "PDF, DOCX, TXT, CSV, XLSX, PPTX",
              testTag = "library_docs_row",
              onClick = onOpenDocuments,
            )
            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
            SettingNavRow(
              icon = Icons.Rounded.ImageSearch,
              title = strings.imageStudio,
              subtitle = "OCR, diagrams & visual understanding",
              testTag = "library_images_row",
              onClick = onOpenImages,
            )
            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
            SettingNavRow(
              icon = Icons.Rounded.Public,
              title = strings.researchWorkspace,
              subtitle = "Cited web searches & comparisons",
              testTag = "library_research_row",
              onClick = onOpenResearch,
            )
          }
        }
      }

      item { Spacer(Modifier.height(16.dp)) }
    }
  }
}

@Composable
fun PersonalMemoryScreen(
  uiState: MemoryAndModesUiState,
  memoryEnabled: Boolean,
  onToggleMemory: (Boolean) -> Unit,
  onSearchQueryChange: (String) -> Unit,
  onSelectCategory: (MemoryCategory?) -> Unit,
  onSaveMemory: (content: String, category: MemoryCategory, editingId: String?) -> Boolean,
  onApproveMemory: (String) -> Unit,
  onTogglePin: (CloudMemory) -> Unit,
  onDeleteMemory: (String) -> Unit,
  onDismissMessages: () -> Unit,
  onBack: () -> Unit,
) {
  val strings = LocalAppStrings.current
  val ext = TasleemThemeTokens.extended
  var showEditorDialog by remember { mutableStateOf(false) }
  var editingTarget by remember { mutableStateOf<CloudMemory?>(null) }
  var deleteTarget by remember { mutableStateOf<CloudMemory?>(null) }

  val pendingMemories = uiState.pendingMemories
  val approvedMemories = uiState.filteredApprovedMemories
  val alertText = uiState.guardrailWarning ?: uiState.errorMessage

  AmbientGlowBackdrop {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .statusBarsPadding()
        .navigationBarsPadding(),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      TasleemTopBar(
        title = strings.personalMemory,
        subtitle = if (memoryEnabled) "${uiState.approvedMemories.size} active • Opt-In" else "Paused • Consent Off",
        onBack = onBack,
        actions = {
          IconButton(
            onClick = {
              onDismissMessages()
              editingTarget = null
              showEditorDialog = true
            },
            modifier = Modifier.testTag("memory_add_icon_button"),
          ) {
            Icon(Icons.Rounded.Add, contentDescription = "Add personal memory")
          }
        },
      )

      LazyColumn(
        modifier = Modifier
          .fillMaxSize()
          .widthIn(max = 840.dp),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        item {
          TasleemSurfaceCard(highlighted = memoryEnabled) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                Text(
                  text = "Personal memory consent",
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = FontWeight.SemiBold,
                )
                Text(
                  text = if (memoryEnabled) {
                    "Tasleem AI only recalls approved facts matching your prompt and mode."
                  } else {
                    "Memory injection is paused. Existing memories remain safe and unused until re-enabled."
                  },
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              Switch(
                checked = memoryEnabled,
                onCheckedChange = onToggleMemory,
                modifier = Modifier.testTag("memory_consent_switch"),
              )
            }
          }
        }

        item {
          TasleemSurfaceCard {
            Row(
              verticalAlignment = Alignment.Top,
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Icon(Icons.Rounded.Shield, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
              Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Sensitive Data Guardrail", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(
                  text = "Passwords, API keys, bank cards, medical records, and government IDs are blocked from saving automatically or manually.",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Button(
                  onClick = {
                    onDismissMessages()
                    editingTarget = null
                    showEditorDialog = true
                  },
                  modifier = Modifier
                    .padding(top = 4.dp)
                    .testTag("memory_add_button"),
                ) {
                  Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                  Spacer(Modifier.size(6.dp))
                  Text("Add Memory")
                }
              }
            }
          }
        }

        if (alertText != null) {
          item(key = "memory_alert_banner") {
            Surface(
              shape = RoundedCornerShape(16.dp),
              color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.85f),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
              modifier = Modifier
                .fillMaxWidth()
                .testTag("memory_guardrail_banner"),
            ) {
              Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                Text(
                  text = alertText,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onErrorContainer,
                  modifier = Modifier.weight(1f),
                )
                TextButton(onClick = onDismissMessages) { Text("Dismiss") }
              }
            }
          }
        } else if (uiState.statusMessage != null) {
          item(key = "memory_status_banner") {
            Surface(
              shape = RoundedCornerShape(16.dp),
              color = ext.successContainer,
              border = BorderStroke(1.dp, ext.success.copy(alpha = 0.4f)),
              modifier = Modifier
                .fillMaxWidth()
                .testTag("memory_status_banner"),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Icon(Icons.Rounded.Check, contentDescription = null, tint = ext.success, modifier = Modifier.size(18.dp))
                Text(
                  text = uiState.statusMessage,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurface,
                  modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onDismissMessages, modifier = Modifier.size(32.dp)) {
                  Icon(Icons.Rounded.Close, contentDescription = "Dismiss notice", modifier = Modifier.size(16.dp))
                }
              }
            }
          }
        }

        item {
          OutlinedTextField(
            value = uiState.searchQuery,
            onValueChange = onSearchQueryChange,
            placeholder = { Text(strings.searchMemories) },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            trailingIcon = {
              if (uiState.searchQuery.isNotEmpty()) {
                IconButton(onClick = { onSearchQueryChange("") }) {
                  Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                }
              }
            },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
              .fillMaxWidth()
              .testTag("memory_search_input"),
          )
        }

        item {
          LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item(key = "cat_all") {
              FilterChip(
                selected = uiState.selectedCategory == null,
                onClick = { onSelectCategory(null) },
                label = { Text("All") },
                modifier = Modifier.testTag("memory_cat_all"),
              )
            }
            items(MemoryCategory.entries, key = { it.name }) { category ->
              FilterChip(
                selected = uiState.selectedCategory == category,
                onClick = { onSelectCategory(category) },
                label = { Text(category.label) },
                modifier = Modifier.testTag("memory_cat_${category.name.lowercase()}"),
              )
            }
          }
        }

        if (pendingMemories.isNotEmpty()) {
          item { SectionHeader("Pending Your Approval (${pendingMemories.size})") }
          items(pendingMemories, key = { "pending_${it.id}" }) { pending ->
            TasleemSurfaceCard(
              highlighted = true,
              modifier = Modifier
                .fillMaxWidth()
                .testTag("memory_pending_card_${pending.id}"),
            ) {
              Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                  text = pending.content,
                  style = MaterialTheme.typography.bodyMedium,
                  fontWeight = FontWeight.Medium,
                )
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  MemoryCategoryPill(MemoryCategory.fromKey(pending.category).label)
                  Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { onDeleteMemory(pending.id) }) {
                      Text("Discard")
                    }
                    Button(onClick = { onApproveMemory(pending.id) }) {
                      Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                      Spacer(Modifier.size(4.dp))
                      Text("Approve")
                    }
                  }
                }
              }
            }
          }
        }

        item { SectionHeader("Approved Memories (${approvedMemories.size})") }

        if (approvedMemories.isEmpty()) {
          item {
            EmptyStateCard(
              icon = Icons.Rounded.Psychology,
              title = if (uiState.searchQuery.isBlank() && uiState.selectedCategory == null) {
                "No approved memories yet"
              } else {
                "No matching memories"
              },
              description = "Add preferences or goals above, or approve suggestions when you ask Tasleem AI to remember something in chat.",
            )
          }
        } else {
          items(approvedMemories, key = { it.id }) { item ->
            TasleemSurfaceCard(
              highlighted = item.pinned,
              modifier = Modifier
                .fillMaxWidth()
                .testTag("memory_item_${item.id}"),
            ) {
              Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                  Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    MemoryCategoryPill(MemoryCategory.fromKey(item.category).label)
                    if (item.pinned) {
                      Text(
                        text = "Pinned",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold,
                      )
                    }
                  }
                  Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                      onClick = { onTogglePin(item) },
                      modifier = Modifier.size(40.dp).testTag("memory_pin_${item.id}"),
                    ) {
                      Icon(
                        imageVector = Icons.Rounded.PushPin,
                        contentDescription = if (item.pinned) "Unpin memory" else "Pin memory",
                        tint = if (item.pinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                      )
                    }
                    IconButton(
                      onClick = {
                        onDismissMessages()
                        editingTarget = item
                        showEditorDialog = true
                      },
                      modifier = Modifier.size(40.dp).testTag("memory_edit_${item.id}"),
                    ) {
                      Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = "Edit memory",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                      )
                    }
                    IconButton(
                      onClick = { deleteTarget = item },
                      modifier = Modifier.size(40.dp).testTag("memory_delete_${item.id}"),
                    ) {
                      Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Delete memory",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp),
                      )
                    }
                  }
                }
                Text(
                  text = item.content,
                  style = MaterialTheme.typography.bodyLarge,
                )
              }
            }
          }
        }

        item { Spacer(Modifier.height(24.dp)) }
      }
    }

    if (showEditorDialog) {
      MemoryEditorDialog(
        initialMemory = editingTarget,
        onDismiss = {
          showEditorDialog = false
          editingTarget = null
        },
        onSave = { content, category ->
          val accepted = onSaveMemory(content, category, editingTarget?.id)
          if (accepted) {
            showEditorDialog = false
            editingTarget = null
          }
          accepted
        },
      )
    }
  }

  deleteTarget?.let { target ->
    AlertDialog(
      onDismissRequest = { deleteTarget = null },
      title = { Text("Delete personal memory?") },
      text = {
        Text(
          text = "\"${target.content.take(120)}\" will be removed from your personal context.",
          maxLines = 3,
          overflow = TextOverflow.Ellipsis,
        )
      },
      confirmButton = {
        TextButton(
          onClick = {
            onDeleteMemory(target.id)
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
private fun MemoryCategoryPill(label: String) {
  Box(
    modifier = Modifier
      .clip(RoundedCornerShape(99.dp))
      .background(MaterialTheme.colorScheme.secondaryContainer)
      .padding(horizontal = 10.dp, vertical = 4.dp),
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      color = MaterialTheme.colorScheme.onSecondaryContainer,
      fontWeight = FontWeight.Medium,
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MemoryEditorDialog(
  initialMemory: CloudMemory?,
  onDismiss: () -> Unit,
  onSave: (content: String, category: MemoryCategory) -> Boolean,
) {
  var content by rememberSaveable(initialMemory?.id) { mutableStateOf(initialMemory?.content.orEmpty()) }
  var selectedCategory by rememberSaveable(initialMemory?.id) {
    mutableStateOf(MemoryCategory.fromKey(initialMemory?.category))
  }
  var inlineError by remember(initialMemory?.id) { mutableStateOf<String?>(null) }

  BackHandler(onBack = onDismiss)

  Box(
    modifier = Modifier
      .fillMaxSize()
      .imePadding(),
    contentAlignment = Alignment.Center,
  ) {
    Box(
      modifier = Modifier
        .fillMaxSize()
        .background(Color.Black.copy(alpha = 0.62f))
        .clickable(
          interactionSource = remember { MutableInteractionSource() },
          indication = null,
          onClick = onDismiss,
        ),
    )
    Surface(
      shape = RoundedCornerShape(24.dp),
      color = MaterialTheme.colorScheme.surfaceContainerHigh,
      border = BorderStroke(1.dp, TasleemThemeTokens.extended.cardBorderHighlight),
      modifier = Modifier
        .padding(20.dp)
        .fillMaxWidth()
        .widthIn(max = 520.dp)
        .pointerInput(Unit) { detectTapGestures { } },
    ) {
      Column(
        modifier = Modifier
          .padding(20.dp)
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Text(
          text = if (initialMemory == null) "Add Personal Memory" else "Edit Personal Memory",
          style = MaterialTheme.typography.titleLarge,
          fontWeight = FontWeight.SemiBold,
        )
        OutlinedTextField(
          value = content,
          onValueChange = {
            content = it
            inlineError = null
          },
          label = { Text("Fact, preference, or goal") },
          placeholder = { Text("e.g. Answer in concise Kotlin examples") },
          minLines = 2,
          maxLines = 4,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("memory_dialog_input"),
        )
        Text(
          text = "Category",
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          MemoryCategory.entries.forEach { cat ->
            FilterChip(
              selected = selectedCategory == cat,
              onClick = { selectedCategory = cat },
              label = { Text(cat.label) },
              modifier = Modifier.testTag("memory_dialog_cat_${cat.name.lowercase()}"),
            )
          }
        }
        val activeError = inlineError
        if (activeError != null) {
          Text(
            text = activeError,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier
              .fillMaxWidth()
              .testTag("memory_dialog_error"),
          )
        }
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.End,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          TextButton(onClick = onDismiss) { Text("Cancel") }
          Spacer(Modifier.size(8.dp))
          Button(
            onClick = {
              when (val check = MemoryGuardrail.inspect(content)) {
                is MemoryGuardrailResult.Blocked -> {
                  inlineError = check.reason
                }
                MemoryGuardrailResult.Allowed -> {
                  onSave(content, selectedCategory)
                }
              }
            },
            modifier = Modifier.testTag("memory_dialog_save"),
          ) { Text("Save") }
        }
      }
    }
  }
}

@Composable
fun SavedItemsScreen(onBack: () -> Unit) {
  val strings = LocalAppStrings.current
  var selectedTab by rememberSaveable { mutableStateOf("All") }
  val tabs = remember { listOf("All", "Answers", "Code", "Research", "Docs") }

  AmbientGlowBackdrop {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .statusBarsPadding()
        .navigationBarsPadding(),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      TasleemTopBar(title = strings.savedItems, onBack = onBack)
      LazyColumn(
        modifier = Modifier
          .fillMaxSize()
          .widthIn(max = 840.dp),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        item {
          LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(tabs) { tab ->
              FilterChip(
                selected = selectedTab == tab,
                onClick = { selectedTab = tab },
                label = { Text(tab) },
              )
            }
          }
        }
        item {
          EmptyStateCard(
            icon = Icons.Rounded.BookmarkBorder,
            title = "No saved items yet",
            description = "Bookmark helpful AI responses, code snippets, and cited research cards once chat sync activates in Phase 3.",
          )
        }
      }
    }
  }
}
