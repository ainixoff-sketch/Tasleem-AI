package com.example.ui.screens.studios

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.automirrored.rounded.FactCheck
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.ImageSearch
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.i18n.LocalAppStrings
import com.example.core.model.SupportedDocumentFormats
import com.example.ui.components.AmbientGlowBackdrop
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.PhaseIntegrationBanner
import com.example.ui.components.SectionHeader
import com.example.ui.components.TasleemSurfaceCard
import com.example.ui.components.TasleemTopBar
import com.example.ui.theme.TasleemThemeTokens
import kotlin.math.abs
import kotlin.math.sin

@Composable
fun VoiceAssistantScreen(
  selectedVoice: String,
  voiceSpeed: Float,
  onSelectVoice: (String) -> Unit,
  onChangeVoiceSpeed: (Float) -> Unit,
  onBack: () -> Unit,
) {
  val strings = LocalAppStrings.current
  val voices = remember { listOf("Aurora", "Atlas", "Lyra", "Orion", "Sora") }
  val transition = rememberInfiniteTransition(label = "voice_ambient")
  val phase by transition.animateFloat(
    initialValue = 0f,
    targetValue = 6.28318f,
    animationSpec = infiniteRepeatable(
      animation = tween(2200, easing = FastOutSlowInEasing),
      repeatMode = RepeatMode.Restart,
    ),
    label = "wave_phase",
  )
  val orbScale by transition.animateFloat(
    initialValue = 0.96f,
    targetValue = 1.04f,
    animationSpec = infiniteRepeatable(
      animation = tween(1600, easing = FastOutSlowInEasing),
      repeatMode = RepeatMode.Reverse,
    ),
    label = "orb_scale",
  )
  val primary = MaterialTheme.colorScheme.primary
  val secondary = MaterialTheme.colorScheme.secondary

  AmbientGlowBackdrop {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .statusBarsPadding()
        .navigationBarsPadding(),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      TasleemTopBar(
        title = strings.voiceStudio,
        subtitle = "RECORD_AUDIO required in Phase 4",
        onBack = onBack,
      )
      LazyColumn(
        modifier = Modifier
          .fillMaxSize()
          .widthIn(max = 720.dp),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp),
      ) {
        item {
          Spacer(Modifier.height(6.dp))
          Box(
            modifier = Modifier
              .size(196.dp)
              .scale(orbScale)
              .clip(CircleShape)
              .background(
                Brush.radialGradient(
                  listOf(primary.copy(alpha = 0.35f), Color.Transparent)
                )
              )
              .padding(16.dp),
            contentAlignment = Alignment.Center,
          ) {
            Image(
              painter = painterResource(R.drawable.img_tasleem_orb_1796530469186),
              contentDescription = stringResource(R.string.cd_neural_orb),
              contentScale = ContentScale.Crop,
              modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape),
            )
          }
        }

        item {
          Canvas(
            modifier = Modifier
              .fillMaxWidth(0.75f)
              .height(44.dp)
          ) {
            val barCount = 19
            val gap = size.width / (barCount * 1.8f)
            val barWidth = (size.width - gap * (barCount - 1)) / barCount
            val mid = barCount / 2f
            for (i in 0 until barCount) {
              val distanceWeight = 1f - (abs(i - mid) / (mid + 1f))
              val wave = (sin(phase + i * 0.55f) + 1f) * 0.5f
              val barHeight = (size.height * (0.22f + 0.72f * wave * distanceWeight)).coerceAtLeast(6f)
              val x = i * (barWidth + gap)
              val y = (size.height - barHeight) / 2f
              drawRoundRect(
                color = if (i % 2 == 0) primary else secondary,
                topLeft = Offset(x, y),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
              )
            }
          }
        }

        item {
          Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
              text = "Voice Profile: $selectedVoice • ${String.format("%.2fx", voiceSpeed)}",
              style = MaterialTheme.typography.titleMedium,
            )
            Text(
              text = "Microphone permission will be requested when live Speech-to-Text & Text-to-Speech activate in Phase 4.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              textAlign = TextAlign.Center,
            )
          }
        }

        item {
          TasleemSurfaceCard(modifier = Modifier.fillMaxWidth()) {
            Text("Voice selection (persisted)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(10.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              items(voices) { voice ->
                FilterChip(
                  selected = selectedVoice == voice,
                  onClick = { onSelectVoice(voice) },
                  label = { Text(voice) },
                  modifier = Modifier.testTag("voice_chip_${voice.lowercase()}"),
                )
              }
            }
            Spacer(Modifier.height(14.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
              Text("Speech speed", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
              Text(String.format("%.2fx", voiceSpeed), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            }
            Slider(
              value = voiceSpeed,
              onValueChange = onChangeVoiceSpeed,
              valueRange = 0.5f..2.0f,
              steps = 5,
              modifier = Modifier.testTag("voice_speed_slider"),
            )
          }
        }

        item {
          Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer,
            border = BorderStroke(1.dp, TasleemThemeTokens.extended.cardBorderHighlight),
            modifier = Modifier
              .size(68.dp)
              .testTag("voice_mic_indicator"),
          ) {
            Box(contentAlignment = Alignment.Center) {
              Icon(
                imageVector = Icons.Rounded.Mic,
                contentDescription = "Microphone control (activates in Phase 4)",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(30.dp),
              )
            }
          }
        }

        item {
          PhaseIntegrationBanner(
            phaseLabel = "Phase 4 • Voice Engine",
            title = "Real-Time Speech Engine Pending",
            description = "Android SpeechRecognizer, TextToSpeech, interrupt controls, and runtime microphone permissions will be wired in Phase 4.",
          )
        }
      }
    }
  }
}

@Composable
fun ImageAnalysisStudioScreen(onBack: () -> Unit) {
  val strings = LocalAppStrings.current
  var selectedTask by rememberSaveable { mutableStateOf("Understand") }
  val tasks = remember { listOf("Understand", "OCR Text", "Diagram", "Compare") }

  AmbientGlowBackdrop {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .statusBarsPadding()
        .navigationBarsPadding(),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      TasleemTopBar(title = strings.imageStudio, subtitle = "Multimodal Vision • Phase 4", onBack = onBack)
      LazyColumn(
        modifier = Modifier
          .fillMaxSize()
          .widthIn(max = 840.dp),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        item {
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            TasleemSurfaceCard(
              modifier = Modifier.weight(1f),
              highlighted = true,
            ) {
              Icon(Icons.Rounded.CameraAlt, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
              Spacer(Modifier.height(10.dp))
              Text("Camera Capture", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
              Text("Take a fresh photo", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            TasleemSurfaceCard(modifier = Modifier.weight(1f)) {
              Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(28.dp))
              Spacer(Modifier.height(10.dp))
              Text("Photo Picker", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
              Text("Zero-permission gallery", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
          }
        }

        item {
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionHeader("Analysis focus")
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              items(tasks) { task ->
                FilterChip(
                  selected = selectedTask == task,
                  onClick = { selectedTask = task },
                  label = { Text(task) },
                )
              }
            }
          }
        }

        item {
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            TasleemSurfaceCard(modifier = Modifier.weight(1f), contentPadding = PaddingValues(12.dp)) {
              Icon(Icons.Rounded.DocumentScanner, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(20.dp))
              Spacer(Modifier.height(6.dp))
              Text("OCR Extract", style = MaterialTheme.typography.labelLarge)
              Text("Printed & handwritten", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            TasleemSurfaceCard(modifier = Modifier.weight(1f), contentPadding = PaddingValues(12.dp)) {
              Icon(Icons.Rounded.Hub, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
              Spacer(Modifier.height(6.dp))
              Text("Diagrams", style = MaterialTheme.typography.labelLarge)
              Text("Charts & architecture", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
          }
        }

        item {
          EmptyStateCard(
            icon = Icons.Rounded.ImageSearch,
            title = "No images selected",
            description = "Multi-image preview tray, Android Photo Picker, CameraX capture, and Gemini Vision analysis activate in Phase 4.",
          )
        }

        item {
          PhaseIntegrationBanner(
            phaseLabel = "Phase 4 • Vision Engine",
            title = "Privacy-First Media Picker",
            description = "Uses Android's zero-permission PickVisualMedia contract (Play-policy compliant) and Firebase AI Logic multimodal calls.",
          )
        }
      }
    }
  }
}

@Composable
fun DocumentAnalysisStudioScreen(onBack: () -> Unit) {
  val strings = LocalAppStrings.current
  AmbientGlowBackdrop {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .statusBarsPadding()
        .navigationBarsPadding(),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      TasleemTopBar(title = strings.documentStudio, subtitle = "Safe File Parsing • Phase 5", onBack = onBack)
      LazyColumn(
        modifier = Modifier
          .fillMaxSize()
          .widthIn(max = 840.dp),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        item {
          EmptyStateCard(
            icon = Icons.Rounded.UploadFile,
            title = "Select a document to analyze",
            description = "Validated up to 20 MB per file. Summarize reports, extract tables, or ask grounded questions across your files.",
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

        item {
          PhaseIntegrationBanner(
            phaseLabel = "Phase 5 • Document Engine",
            title = "MIME Validation & AI Parsing",
            description = "Storage Access Framework picker, strict MIME/size checks, and Gemini document analysis will be wired in Phase 5.",
          )
        }
      }
    }
  }
}

@Composable
fun ResearchWorkspaceScreen(onBack: () -> Unit) {
  val strings = LocalAppStrings.current
  var query by rememberSaveable { mutableStateOf("") }
  var selectedFilter by rememberSaveable { mutableStateOf("All Web") }
  val filters = remember { listOf("All Web", "Academic", "News", "Docs", "Recent") }

  AmbientGlowBackdrop {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .statusBarsPadding()
        .navigationBarsPadding(),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      TasleemTopBar(title = strings.researchWorkspace, subtitle = "Grounded Citations • Phase 5", onBack = onBack)
      LazyColumn(
        modifier = Modifier
          .fillMaxSize()
          .widthIn(max = 840.dp),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        item {
          OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text(strings.searchWebPlaceholder) },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            shape = RoundedCornerShape(16.dp),
            singleLine = true,
            modifier = Modifier
              .fillMaxWidth()
              .testTag("research_query_input"),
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

        item {
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            TasleemSurfaceCard(modifier = Modifier.weight(1f), highlighted = true) {
              Icon(Icons.AutoMirrored.Rounded.FactCheck, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(22.dp))
              Spacer(Modifier.height(8.dp))
              Text("Sourced Facts", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
              Text(
                "Direct links & verified snippets separated from commentary.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            TasleemSurfaceCard(modifier = Modifier.weight(1f)) {
              Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
              Spacer(Modifier.height(8.dp))
              Text("AI Synthesis", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
              Text(
                "Multi-source comparison clearly labeled as AI explanation.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }

        item {
          EmptyStateCard(
            icon = Icons.Rounded.Public,
            title = "Start a grounded research query",
            description = "Tasleem AI never fabricates search results or citations. Live Google Search grounding activates in Phase 5.",
          )
        }

        item {
          PhaseIntegrationBanner(
            phaseLabel = "Phase 5 • Web Research",
            title = "Zero-Fabrication Search Grounding",
            description = "Connects real web grounding so every cited claim links back to its live source domain.",
          )
        }
      }
    }
  }
}
