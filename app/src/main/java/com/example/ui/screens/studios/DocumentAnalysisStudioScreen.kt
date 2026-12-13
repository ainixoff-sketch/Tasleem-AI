package com.example.ui.screens.studios

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.docs.DocumentParserHelper
import com.example.core.docs.DocumentTask
import com.example.core.i18n.LocalAppStrings
import com.example.core.model.SupportedDocumentFormats
import com.example.core.state.DocumentStudioUiState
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

@Composable
fun DocumentAnalysisStudioScreen(
  uiState: DocumentStudioUiState,
  onPickDocumentUri: (Uri) -> Unit,
  onClearDocument: () -> Unit,
  onSelectTask: (DocumentTask) -> Unit,
  onChangeQuestion: (String) -> Unit,
  onAnalyze: () -> Unit,
  onStopAnalysis: () -> Unit,
  onDismissError: () -> Unit,
  onBack: () -> Unit,
) {
  val strings = LocalAppStrings.current
  val clipboard = LocalClipboardManager.current
  val scope = rememberCoroutineScope()
  var copied by remember { mutableStateOf(false) }

  // Zero-permission Storage Access Framework picker
  val docPickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.OpenDocument(),
  ) { uri ->
    if (uri != null) {
      onPickDocumentUri(uri)
    }
  }

  val isAnalyzing = uiState.streamState is StreamUiState.Loading || uiState.streamState is StreamUiState.Streaming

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
        title = strings.documentStudio,
        subtitle = "PDF, DOCX, TXT, CSV, XLSX, PPTX",
        onBack = onBack,
        actions = {
          ConnectivityBadge(isOnline = uiState.isOnline)
          if (uiState.selectedDocument != null) {
            IconButton(
              onClick = onClearDocument,
              modifier = Modifier.testTag("doc_clear_button"),
            ) {
              Icon(Icons.Rounded.DeleteSweep, contentDescription = "Clear selected document")
            }
          }
        },
      )

      LazyColumn(
        modifier = Modifier
          .fillMaxSize()
          .widthIn(max = 840.dp),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        // Primary Upload Card
        item {
          TasleemSurfaceCard(
            onClick = { docPickerLauncher.launch(DocumentParserHelper.supportedMimeTypes) },
            highlighted = true,
            modifier = Modifier
              .fillMaxWidth()
              .testTag("doc_pick_button"),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
              Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(48.dp),
              ) {
                Icon(
                  imageVector = Icons.Rounded.UploadFile,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.padding(12.dp),
                )
              }
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = if (uiState.selectedDocument == null) "Choose Document" else "Replace Document",
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = FontWeight.SemiBold,
                )
                Text(
                  text = "Validated safely up to 20 MB • On-device parsing + Gemini analysis",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }

        if (uiState.isParsingFile) {
          item { LinearProgressIndicator(modifier = Modifier.fillMaxWidth()) }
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
                .testTag("doc_error_banner"),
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

        // Selected Document Preview or Supported Formats Grid
        val doc = uiState.selectedDocument
        if (doc == null) {
          item {
            EmptyStateCard(
              icon = Icons.Rounded.Description,
              title = "No document selected yet",
              description = "Pick a PDF, Word (.docx), Excel (.xlsx), PowerPoint (.pptx), CSV, or plain text file to summarize, extract tables, or ask questions.",
            )
          }

          item { SectionHeader("Supported formats & size limits") }

          items(SupportedDocumentFormats.chunked(2)) { pair ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
              pair.forEach { format ->
                TasleemSurfaceCard(modifier = Modifier.weight(1f), contentPadding = PaddingValues(14.dp)) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                  ) {
                    Icon(Icons.Rounded.Description, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                    Surface(
                      shape = RoundedCornerShape(8.dp),
                      color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                    ) {
                      Text(
                        text = ".${format.extension}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                      )
                    }
                  }
                  Spacer(Modifier.height(10.dp))
                  Text(format.label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                  Text("Max ${format.maxSizeMb} MB", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
              }
            }
          }
        } else {
          item {
            TasleemSurfaceCard(
              highlighted = true,
              modifier = Modifier
                .fillMaxWidth()
                .testTag("doc_preview_card"),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = doc.fileName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  val kb = (doc.sizeBytes / 1024L).coerceAtLeast(1L)
                  Text(
                    text = ".${doc.extension} • $kb KB validated",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                  )
                }
                Surface(
                  shape = RoundedCornerShape(8.dp),
                  color = TasleemThemeTokens.extended.successContainer,
                ) {
                  Text(
                    text = "READY",
                    style = MaterialTheme.typography.labelSmall,
                    color = TasleemThemeTokens.extended.success,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                  )
                }
              }
              Spacer(Modifier.height(10.dp))
              Text(
                text = doc.previewSnippet,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 5,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }

          item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
              SectionHeader("Document task")
              LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(DocumentTask.entries) { task ->
                  FilterChip(
                    selected = uiState.selectedTask == task,
                    onClick = { onSelectTask(task) },
                    label = { Text(task.title) },
                    modifier = Modifier.testTag("doc_task_${task.name.lowercase()}"),
                  )
                }
              }
            }
          }

          item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
              OutlinedTextField(
                value = uiState.customQuestion,
                onValueChange = onChangeQuestion,
                label = { Text("Specific question (optional)") },
                placeholder = { Text("e.g. List deadlines, totals, or key risks in this file") },
                maxLines = 3,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                  .fillMaxWidth()
                  .testTag("doc_question_input"),
              )

              if (isAnalyzing) {
                Button(
                  onClick = onStopAnalysis,
                  colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.error,
                  ),
                  modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("doc_stop_button"),
                ) {
                  Icon(Icons.Rounded.Stop, contentDescription = null)
                  Spacer(Modifier.width(8.dp))
                  Text("Stop Analysis")
                }
              } else {
                Button(
                  onClick = onAnalyze,
                  modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("doc_analyze_button"),
                ) {
                  Icon(Icons.Rounded.AutoAwesome, contentDescription = null)
                  Spacer(Modifier.width(8.dp))
                  Text("Analyze ${doc.extension} (${uiState.selectedTask.title})")
                }
              }
            }
          }
        }

        // Streaming or Completed Result Card
        val streaming = uiState.streamState as? StreamUiState.Streaming
        if (uiState.streamState is StreamUiState.Loading) {
          item { ShimmerSkeletonCard() }
        } else if (streaming != null) {
          item {
            TasleemSurfaceCard(
              highlighted = true,
              modifier = Modifier
                .fillMaxWidth()
                .testTag("doc_result_card"),
            ) {
              MarkdownMessageContent(text = streaming.text)
              Spacer(Modifier.height(8.dp))
              Text(
                text = "Streaming • ${streaming.modelUsed}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
              )
            }
          }
        } else if (uiState.analysisResult.isNotBlank()) {
          item {
            TasleemSurfaceCard(
              highlighted = true,
              modifier = Modifier
                .fillMaxWidth()
                .testTag("doc_result_card"),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = "Document Analysis • ${uiState.modelUsed.ifBlank { "Gemini" }}",
                  style = MaterialTheme.typography.labelMedium,
                  color = MaterialTheme.colorScheme.primary,
                  fontWeight = FontWeight.SemiBold,
                )
                IconButton(
                  onClick = {
                    clipboard.setText(AnnotatedString(uiState.analysisResult))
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
                    contentDescription = "Copy document analysis",
                    tint = if (copied) TasleemThemeTokens.extended.success else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                  )
                }
              }
              Spacer(Modifier.height(8.dp))
              MarkdownMessageContent(text = uiState.analysisResult)
            }
          }
        }
      }
    }
  }
}
