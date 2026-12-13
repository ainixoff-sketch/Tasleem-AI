package com.example.ui.screens.studios

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.FactCheck
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.i18n.LocalAppStrings
import com.example.core.research.ResearchFilter
import com.example.core.research.ResearchMode
import com.example.core.research.ResearchSource
import com.example.core.state.ResearchUiState
import com.example.core.state.StreamUiState
import com.example.ui.components.AmbientGlowBackdrop
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MarkdownMessageContent
import com.example.ui.components.SectionHeader
import com.example.ui.components.ShimmerSkeletonCard
import com.example.ui.components.TasleemSurfaceCard
import com.example.ui.components.TasleemTopBar
import com.example.ui.screens.chat.ConnectivityBadge
import com.example.ui.theme.TasleemThemeTokens
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ResearchWorkspaceScreen(
  uiState: ResearchUiState,
  onQueryChange: (String) -> Unit,
  onSelectMode: (ResearchMode) -> Unit,
  onSelectFilter: (ResearchFilter) -> Unit,
  onSourceDomainFilterChange: (String) -> Unit,
  onRunResearch: (String?) -> Unit,
  onStopResearch: () -> Unit,
  onDismissError: () -> Unit,
  onBack: () -> Unit,
) {
  val strings = LocalAppStrings.current
  val clipboard = LocalClipboardManager.current
  val uriHandler = LocalUriHandler.current
  val scope = rememberCoroutineScope()
  var copied by remember { mutableStateOf(false) }

  val isSearching = uiState.streamState is StreamUiState.Loading || uiState.streamState is StreamUiState.Streaming
  val sampleTopics = remember {
    listOf(
      "Latest solid-state EV battery breakthroughs",
      "Compare Kotlin Multiplatform vs Flutter in 2026",
      "Summarize https://developer.android.com/ai/overview",
    )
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
      TasleemTopBar(
        title = strings.researchWorkspace,
        subtitle = "Live Google Search Grounding",
        onBack = onBack,
        actions = {
          ConnectivityBadge(isOnline = uiState.isOnline)
        },
      )

      LazyColumn(
        modifier = Modifier
          .fillMaxSize()
          .widthIn(max = 840.dp),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        // Query Bar + Search CTA
        item {
          Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
              value = uiState.query,
              onValueChange = onQueryChange,
              placeholder = { Text(strings.searchWebPlaceholder) },
              leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
              shape = RoundedCornerShape(16.dp),
              singleLine = true,
              keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
              keyboardActions = KeyboardActions(onSearch = { onRunResearch(null) }),
              modifier = Modifier
                .fillMaxWidth()
                .testTag("research_query_input"),
            )

            if (isSearching) {
              Button(
                onClick = onStopResearch,
                colors = ButtonDefaults.buttonColors(
                  containerColor = MaterialTheme.colorScheme.errorContainer,
                  contentColor = MaterialTheme.colorScheme.error,
                ),
                modifier = Modifier
                  .fillMaxWidth()
                  .height(48.dp)
                  .testTag("research_stop_button"),
              ) {
                Icon(Icons.Rounded.Stop, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Stop Research")
              }
            } else {
              Button(
                onClick = { onRunResearch(null) },
                enabled = uiState.query.isNotBlank(),
                modifier = Modifier
                  .fillMaxWidth()
                  .height(48.dp)
                  .testTag("research_run_button"),
              ) {
                Icon(Icons.Rounded.Public, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Research with Live Web Sources")
              }
            }
          }
        }

        // Mode & Scope Filters
        item {
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              items(ResearchMode.entries) { mode ->
                FilterChip(
                  selected = uiState.selectedMode == mode,
                  onClick = { onSelectMode(mode) },
                  label = { Text(mode.title) },
                  modifier = Modifier.testTag("research_mode_${mode.name.lowercase()}"),
                )
              }
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              items(ResearchFilter.entries) { filter ->
                FilterChip(
                  selected = uiState.selectedFilter == filter,
                  onClick = { onSelectFilter(filter) },
                  label = { Text(filter.label) },
                  modifier = Modifier.testTag("research_filter_${filter.name.lowercase()}"),
                )
              }
            }
          }
        }

        // Error Banner
        val streamError = uiState.streamState as? StreamUiState.Error
        if (streamError != null) {
          item {
            Surface(
              shape = RoundedCornerShape(16.dp),
              color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.85f),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
              modifier = Modifier
                .fillMaxWidth()
                .testTag("research_error_banner"),
            ) {
              Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                Text(
                  text = streamError.message,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onErrorContainer,
                  modifier = Modifier.weight(1f),
                )
                TextButton(onClick = onDismissError) { Text("Dismiss") }
              }
            }
          }
        }

        // Empty State + Starter Prompts OR Live Grounded Output
        val activeStreaming = uiState.streamState as? StreamUiState.Streaming
        val hasAnyOutput = uiState.synthesisText.isNotBlank() || activeStreaming != null || isSearching

        if (!hasAnyOutput) {
          item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
              TasleemSurfaceCard(modifier = Modifier.weight(1f), highlighted = true) {
                Icon(Icons.AutoMirrored.Rounded.FactCheck, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(22.dp))
                Spacer(Modifier.height(8.dp))
                Text("Sourced Facts", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(
                  "Verified URLs & citations extracted directly from live Google Search metadata.",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              TasleemSurfaceCard(modifier = Modifier.weight(1f)) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
                Spacer(Modifier.height(8.dp))
                Text("AI Synthesis", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(
                  "Structured comparisons & summaries clearly separated from raw source links.",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }

          item {
            EmptyStateCard(
              icon = Icons.Rounded.Public,
              title = "Start grounded web research",
              description = "Every citation is extracted from real Google Search grounding — never fabricated.",
            )
          }

          item { SectionHeader("Try a live topic") }

          items(sampleTopics) { topic ->
            TasleemSurfaceCard(
              onClick = { onRunResearch(topic) },
              cornerRadius = 14.dp,
              contentPadding = PaddingValues(14.dp),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Icon(Icons.Rounded.Search, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                Text(topic, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
              }
            }
          }
        } else {
          // 1. Sourced Facts & Verified Citations Section
          if (uiState.searchQueries.isNotEmpty() || uiState.sources.isNotEmpty() || uiState.synthesisText.isNotBlank()) {
            item {
              TasleemSurfaceCard(
                modifier = Modifier
                  .fillMaxWidth()
                  .testTag("research_sources_card"),
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Icon(
                    imageVector = Icons.AutoMirrored.Rounded.FactCheck,
                    contentDescription = null,
                    tint = TasleemThemeTokens.extended.success,
                    modifier = Modifier.size(20.dp),
                  )
                  Text(
                    text = "VERIFIED WEB SOURCES (${uiState.sources.size})",
                    style = MaterialTheme.typography.labelLarge,
                    color = TasleemThemeTokens.extended.success,
                    fontWeight = FontWeight.Bold,
                  )
                }

                if (uiState.searchQueries.isNotEmpty()) {
                  Spacer(Modifier.height(10.dp))
                  FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                  ) {
                    uiState.searchQueries.forEach { q ->
                      Surface(
                        shape = RoundedCornerShape(99.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(1.dp, TasleemThemeTokens.extended.cardBorder),
                      ) {
                        Text(
                          text = "Query: $q",
                          style = MaterialTheme.typography.labelSmall,
                          color = MaterialTheme.colorScheme.onSurfaceVariant,
                          modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                      }
                    }
                  }
                }

                if (uiState.sources.isNotEmpty()) {
                  Spacer(Modifier.height(12.dp))
                  OutlinedTextField(
                    value = uiState.sourceDomainFilter,
                    onValueChange = onSourceDomainFilterChange,
                    placeholder = { Text("Filter sources by domain or title...") },
                    leadingIcon = { Icon(Icons.Rounded.FilterList, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                      .fillMaxWidth()
                      .testTag("research_source_filter_input"),
                  )
                  Spacer(Modifier.height(10.dp))

                  val shownSources = uiState.filteredSources
                  if (shownSources.isEmpty()) {
                    Text(
                      text = "No sources match \"${uiState.sourceDomainFilter}\".",
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                      shownSources.forEach { src ->
                        SourceCitationRow(
                          source = src,
                          onOpen = {
                            try {
                              uriHandler.openUri(src.url)
                            } catch (_: Exception) {
                            }
                          },
                        )
                      }
                    }
                  }
                } else if (!isSearching) {
                  Spacer(Modifier.height(8.dp))
                  Text(
                    text = "No external web links were returned by search grounding for this query. Verify claims independently.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
            }
          }

          // 2. Clearly Labeled AI Synthesis Section
          if (uiState.streamState is StreamUiState.Loading) {
            item { ShimmerSkeletonCard() }
          } else {
            val bodyText = activeStreaming?.text ?: uiState.synthesisText
            val activeModel = activeStreaming?.modelUsed ?: uiState.modelUsed
            if (bodyText.isNotBlank()) {
              item {
                TasleemSurfaceCard(
                  highlighted = true,
                  modifier = Modifier
                    .fillMaxWidth()
                    .testTag("research_synthesis_card"),
                ) {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Row(
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                      Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp),
                      )
                      Text(
                        text = "AI SYNTHESIS • ${activeModel.ifBlank { "Gemini" }}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                      )
                    }
                    if (activeStreaming == null) {
                      IconButton(
                        onClick = {
                          clipboard.setText(AnnotatedString(bodyText))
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
                          contentDescription = "Copy research synthesis",
                          tint = if (copied) TasleemThemeTokens.extended.success else MaterialTheme.colorScheme.onSurfaceVariant,
                          modifier = Modifier.size(18.dp),
                        )
                      }
                    }
                  }
                  Spacer(Modifier.height(8.dp))
                  MarkdownMessageContent(text = bodyText)
                }
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun SourceCitationRow(
  source: ResearchSource,
  onOpen: () -> Unit,
) {
  Surface(
    onClick = onOpen,
    shape = RoundedCornerShape(12.dp),
    color = MaterialTheme.colorScheme.surfaceContainerHigh,
    border = BorderStroke(1.dp, TasleemThemeTokens.extended.cardBorder),
    modifier = Modifier
      .fillMaxWidth()
      .testTag("research_source_${source.index}"),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Surface(
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
      ) {
        Text(
          text = "[${source.index}]",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.primary,
          fontWeight = FontWeight.Bold,
          modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
        )
      }
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = source.title,
          style = MaterialTheme.typography.bodyMedium,
          fontWeight = FontWeight.Medium,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = source.domain,
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.primary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      Icon(
        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
        contentDescription = "Open source link",
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(16.dp),
      )
    }
  }
}
