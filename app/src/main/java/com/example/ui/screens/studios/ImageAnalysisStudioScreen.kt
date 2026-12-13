package com.example.ui.screens.studios

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.ImageSearch
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Stop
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.core.i18n.LocalAppStrings
import com.example.core.state.ImageStudioUiState
import com.example.core.state.StreamUiState
import com.example.core.vision.ImageDecoderHelper
import com.example.core.vision.SelectedVisionImage
import com.example.core.vision.VisionTask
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
fun ImageAnalysisStudioScreen(
  uiState: ImageStudioUiState,
  onAddPickedUris: (List<Uri>) -> Unit,
  onAddCapturedUri: (Uri) -> Unit,
  onRemoveImage: (String) -> Unit,
  onClearImages: () -> Unit,
  onSelectTask: (VisionTask) -> Unit,
  onChangePrompt: (String) -> Unit,
  onAnalyze: () -> Unit,
  onStopAnalysis: () -> Unit,
  onDismissError: () -> Unit,
  onBack: () -> Unit,
) {
  val context = LocalContext.current
  val clipboard = LocalClipboardManager.current
  val scope = rememberCoroutineScope()
  val strings = LocalAppStrings.current

  var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
  var cameraPermissionDenied by rememberSaveable { mutableStateOf(false) }
  var copied by remember { mutableStateOf(false) }

  // Zero-permission Android Photo Picker (Play-Policy Compliant)
  val photoPickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 4),
  ) { uris ->
    if (uris.isNotEmpty()) {
      onAddPickedUris(uris)
    }
  }

  val cameraLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.TakePicture(),
  ) { success ->
    val uri = pendingCameraUri
    pendingCameraUri = null
    if (success && uri != null) {
      onAddCapturedUri(uri)
    }
  }

  fun launchCameraCapture() {
    val uri = ImageDecoderHelper.createTempCameraUri(context)
    pendingCameraUri = uri
    cameraLauncher.launch(uri)
  }

  val cameraPermissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestPermission(),
  ) { granted ->
    cameraPermissionDenied = !granted
    if (granted) {
      launchCameraCapture()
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
        title = strings.imageStudio,
        subtitle = "Gemini Vision • OCR & Diagrams",
        onBack = onBack,
        actions = {
          ConnectivityBadge(isOnline = uiState.isOnline)
          if (uiState.selectedImages.isNotEmpty()) {
            IconButton(
              onClick = onClearImages,
              modifier = Modifier.testTag("vision_clear_button"),
            ) {
              Icon(Icons.Rounded.DeleteSweep, contentDescription = "Clear selected images")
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
        // Camera & Zero-Permission Photo Picker Cards
        item {
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            TasleemSurfaceCard(
              onClick = {
                val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                  PackageManager.PERMISSION_GRANTED
                if (granted) {
                  cameraPermissionDenied = false
                  launchCameraCapture()
                } else {
                  cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                }
              },
              highlighted = true,
              modifier = Modifier
                .weight(1f)
                .testTag("image_camera_button"),
            ) {
              Icon(Icons.Rounded.CameraAlt, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
              Spacer(Modifier.height(10.dp))
              Text("Camera Capture", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
              Text("Take a fresh photo", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            TasleemSurfaceCard(
              onClick = {
                photoPickerLauncher.launch(
                  PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
              },
              modifier = Modifier
                .weight(1f)
                .testTag("image_gallery_button"),
            ) {
              Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(28.dp))
              Spacer(Modifier.height(10.dp))
              Text("Photo Picker", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
              Text("Select up to 4 images", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
          }
        }

        if (cameraPermissionDenied) {
          item {
            Surface(
              shape = RoundedCornerShape(14.dp),
              color = TasleemThemeTokens.extended.warningContainer,
              border = BorderStroke(1.dp, TasleemThemeTokens.extended.warning.copy(alpha = 0.4f)),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text(
                text = "Camera permission denied. You can still upload up to 4 photos securely via the zero-permission Photo Picker.",
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(12.dp),
              )
            }
          }
        }

        if (uiState.isDecodingImages) {
          item {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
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
                .testTag("vision_error_banner"),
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

        // Task Selector Chips
        item {
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionHeader("Analysis focus")
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              items(VisionTask.entries) { task ->
                FilterChip(
                  selected = uiState.selectedTask == task,
                  onClick = { onSelectTask(task) },
                  label = { Text(task.title) },
                  modifier = Modifier.testTag("vision_task_${task.name.lowercase()}"),
                )
              }
            }
          }
        }

        // Quick OCR / Diagram highlight cards
        item {
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            TasleemSurfaceCard(
              onClick = { onSelectTask(VisionTask.OCR) },
              highlighted = uiState.selectedTask == VisionTask.OCR,
              modifier = Modifier.weight(1f),
              contentPadding = PaddingValues(12.dp),
            ) {
              Icon(Icons.Rounded.DocumentScanner, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(20.dp))
              Spacer(Modifier.height(6.dp))
              Text("OCR Extract", style = MaterialTheme.typography.labelLarge)
              Text("Printed & handwritten", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            TasleemSurfaceCard(
              onClick = { onSelectTask(VisionTask.DIAGRAM) },
              highlighted = uiState.selectedTask == VisionTask.DIAGRAM,
              modifier = Modifier.weight(1f),
              contentPadding = PaddingValues(12.dp),
            ) {
              Icon(Icons.Rounded.Hub, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
              Spacer(Modifier.height(6.dp))
              Text("Diagrams", style = MaterialTheme.typography.labelLarge)
              Text("Charts & architecture", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
          }
        }

        // Multi-Image Preview Tray or Empty State
        if (uiState.selectedImages.isEmpty()) {
          item {
            EmptyStateCard(
              icon = Icons.Rounded.ImageSearch,
              title = "No images selected yet",
              description = "Capture with Camera or choose up to 4 images via the Android Photo Picker for Gemini Vision analysis.",
            )
          }
        } else {
          item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
              SectionHeader("Selected images (${uiState.selectedImages.size}/4)")
              LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                items(uiState.selectedImages, key = { it.id }) { img ->
                  VisionThumbnailCard(
                    image = img,
                    onRemove = { onRemoveImage(img.id) },
                  )
                }
              }
            }
          }

          // Custom Question + Analyze Action
          item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
              OutlinedTextField(
                value = uiState.customPrompt,
                onValueChange = onChangePrompt,
                label = { Text("Ask a question (optional)") },
                placeholder = { Text("e.g. Extract the invoice table or explain this diagram") },
                maxLines = 3,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                  .fillMaxWidth()
                  .testTag("vision_prompt_input"),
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
                    .testTag("vision_stop_button"),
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
                    .testTag("vision_analyze_button"),
                ) {
                  Icon(Icons.Rounded.AutoAwesome, contentDescription = null)
                  Spacer(Modifier.width(8.dp))
                  Text("Analyze with Gemini (${uiState.selectedTask.title})")
                }
              }
            }
          }
        }

        // Streaming or Completed Analysis Result
        val streaming = uiState.streamState as? StreamUiState.Streaming
        if (uiState.streamState is StreamUiState.Loading) {
          item { ShimmerSkeletonCard() }
        } else if (streaming != null) {
          item {
            TasleemSurfaceCard(
              highlighted = true,
              modifier = Modifier
                .fillMaxWidth()
                .testTag("vision_result_card"),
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
                .testTag("vision_result_card"),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = "Gemini Vision • ${uiState.modelUsed.ifBlank { "gemini" }}",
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
                    contentDescription = "Copy vision result",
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

@Composable
private fun VisionThumbnailCard(
  image: SelectedVisionImage,
  onRemove: () -> Unit,
) {
  Surface(
    shape = RoundedCornerShape(16.dp),
    border = BorderStroke(1.dp, TasleemThemeTokens.extended.cardBorderHighlight),
    color = MaterialTheme.colorScheme.surfaceContainer,
    modifier = Modifier.size(width = 136.dp, height = 160.dp),
  ) {
    Box(modifier = Modifier.fillMaxSize()) {
      Image(
        bitmap = image.bitmap.asImageBitmap(),
        contentDescription = stringResource(R.string.cd_selected_image),
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize(),
      )
      IconButton(
        onClick = onRemove,
        modifier = Modifier
          .align(Alignment.TopEnd)
          .padding(6.dp)
          .size(30.dp)
          .clip(CircleShape)
          .background(Color.Black.copy(alpha = 0.65f)),
      ) {
        Icon(
          imageVector = Icons.Rounded.Close,
          contentDescription = stringResource(R.string.cd_remove_image),
          tint = Color.White,
          modifier = Modifier.size(16.dp),
        )
      }
      Box(
        modifier = Modifier
          .align(Alignment.BottomStart)
          .fillMaxWidth()
          .background(Color.Black.copy(alpha = 0.58f))
          .padding(horizontal = 8.dp, vertical = 5.dp),
      ) {
        val kb = (image.encodedSizeBytes / 1024).coerceAtLeast(1)
        Text(
          text = "${image.displayName} • ${kb}KB",
          style = MaterialTheme.typography.labelSmall,
          color = Color.White,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}
