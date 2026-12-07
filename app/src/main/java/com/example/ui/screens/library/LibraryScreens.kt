package com.example.ui.screens.library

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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.ImageSearch
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.i18n.LocalAppStrings
import com.example.ui.components.AmbientGlowBackdrop
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.PhaseIntegrationBanner
import com.example.ui.components.SectionHeader
import com.example.ui.components.SettingNavRow
import com.example.ui.components.TasleemSurfaceCard
import com.example.ui.components.TasleemTopBar

@Composable
fun LibraryHubScreen(
  memoryEnabled: Boolean,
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
              trailingText = if (memoryEnabled) "On" else "Paused",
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
  memoryEnabled: Boolean,
  onToggleMemory: (Boolean) -> Unit,
  onBack: () -> Unit,
) {
  val strings = LocalAppStrings.current
  var query by rememberSaveable { mutableStateOf("") }

  AmbientGlowBackdrop {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .statusBarsPadding()
        .navigationBarsPadding(),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      TasleemTopBar(title = strings.personalMemory, subtitle = "Opt-In • User Controlled", onBack = onBack)
      LazyColumn(
        modifier = Modifier
          .fillMaxSize()
          .widthIn(max = 840.dp),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        item {
          TasleemSurfaceCard(highlighted = memoryEnabled) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                Text("Personal memory consent", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(
                  text = "Allow Tasleem AI to remember facts you explicitly approve. Preference is saved locally.",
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
              Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Sensitive Data Guardrail", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(
                  text = "Passwords, bank cards, medical identifiers, and government IDs are never saved automatically. You can review, edit, or delete every memory entry.",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }

        item {
          OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text(strings.searchMemories) },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
              .fillMaxWidth()
              .testTag("memory_search_input"),
          )
        }

        item {
          EmptyStateCard(
            icon = Icons.Rounded.Psychology,
            title = "No approved memories yet",
            description = "Persistent memory CRUD, approval cards, and contextual retrieval activate in Phase 6 backed by private Firestore rules.",
          )
        }

        item {
          PhaseIntegrationBanner(
            phaseLabel = "Phase 6 • Memory Engine",
            title = "Cloud Memory Collection Pending",
            description = "Each approved memory will be stored strictly under your user ID in the `memories` Firestore collection.",
          )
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
