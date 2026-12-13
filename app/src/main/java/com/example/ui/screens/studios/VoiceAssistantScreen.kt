package com.example.ui.screens.studios

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.core.data.local.MessageRole
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.LocalAppStrings
import com.example.core.state.VoiceTurn
import com.example.core.state.VoiceUiState
import com.example.ui.components.AmbientGlowBackdrop
import com.example.ui.components.MarkdownMessageContent
import com.example.ui.components.ShimmerSkeletonCard
import com.example.ui.components.TasleemSurfaceCard
import com.example.ui.components.TasleemTopBar
import com.example.ui.screens.chat.ConnectivityBadge
import com.example.ui.theme.TasleemThemeTokens
import kotlin.math.abs
import kotlin.math.sin

@Composable
fun VoiceAssistantScreen(
  uiState: VoiceUiState,
  currentLanguage: AppLanguage,
  selectedVoice: String,
  voiceSpeed: Float,
  onSelectVoice: (String) -> Unit,
  onChangeVoiceSpeed: (Float) -> Unit,
  onStartListening: () -> Unit,
  onStopListening: () -> Unit,
  onInterrupt: () -> Unit,
  onSubmitPrompt: (String) -> Unit,
  onSpeakTurn: (String) -> Unit,
  onToggleLiveMode: (Boolean) -> Unit,
  onToggleAutoSpeak: (Boolean) -> Unit,
  onClearConversation: () -> Unit,
  onDismissError: () -> Unit,
  onBack: () -> Unit,
) {
  val context = LocalContext.current
  val strings = LocalAppStrings.current
  val voices = remember { listOf("Aurora", "Atlas", "Lyra", "Orion", "Sora") }

  var hasMicPermission by remember {
    mutableStateOf(
      ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
        PackageManager.PERMISSION_GRANTED
    )
  }
  var permissionDeniedBanner by rememberSaveable { mutableStateOf(false) }
  var typedFallback by rememberSaveable { mutableStateOf("") }

  val permissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestPermission(),
  ) { granted ->
    hasMicPermission = granted
    permissionDeniedBanner = !granted
    if (granted) {
      onStartListening()
    }
  }

  val transition = rememberInfiniteTransition(label = "voice_ambient")
  val phase by transition.animateFloat(
    initialValue = 0f,
    targetValue = 6.28318f,
    animationSpec = infiniteRepeatable(
      animation = tween(if (uiState.isListening) 950 else 2200, easing = FastOutSlowInEasing),
      repeatMode = RepeatMode.Restart,
    ),
    label = "wave_phase",
  )
  val animatedRms by animateFloatAsState(
    targetValue = if (uiState.isListening) (0.35f + uiState.rmsLevel * 0.65f) else if (uiState.isSpeaking) 0.72f else 0.18f,
    animationSpec = tween(120),
    label = "rms_anim",
  )
  val orbScale by transition.animateFloat(
    initialValue = 0.96f,
    targetValue = if (uiState.isListening || uiState.isSpeaking) 1.08f else 1.03f,
    animationSpec = infiniteRepeatable(
      animation = tween(if (uiState.isListening) 800 else 1600, easing = FastOutSlowInEasing),
      repeatMode = RepeatMode.Reverse,
    ),
    label = "orb_scale",
  )

  val primary = MaterialTheme.colorScheme.primary
  val secondary = MaterialTheme.colorScheme.secondary
  val statusLabel = when {
    uiState.isListening -> "Listening in ${currentLanguage.nativeName}..."
    uiState.isThinking -> "Gemini is thinking..."
    uiState.isSpeaking -> "Speaking ($selectedVoice • ${String.format("%.2fx", voiceSpeed)})"
    !hasMicPermission -> "Microphone permission required for voice capture"
    !uiState.speechAvailable -> "On-device SpeechRecognizer unavailable; type below to hear AI voice"
    else -> "Tap the microphone to speak"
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
        title = strings.voiceStudio,
        subtitle = "Live STT & TTS • ${currentLanguage.englishName}",
        onBack = onBack,
        actions = {
          ConnectivityBadge(isOnline = uiState.isOnline)
          if (uiState.turns.isNotEmpty()) {
            IconButton(
              onClick = onClearConversation,
              modifier = Modifier.testTag("voice_clear_button"),
            ) {
              Icon(Icons.Rounded.DeleteSweep, contentDescription = "Clear voice session")
            }
          }
        },
      )

      LazyColumn(
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth()
          .widthIn(max = 760.dp),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        // Error banner
        if (uiState.errorMessage != null) {
          item(key = "voice_error") {
            Surface(
              shape = RoundedCornerShape(16.dp),
              color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.88f),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
              modifier = Modifier
                .fillMaxWidth()
                .testTag("voice_error_banner"),
            ) {
              Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                Text(
                  text = uiState.errorMessage,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onErrorContainer,
                  modifier = Modifier.weight(1f),
                )
                TextButton(onClick = onDismissError) { Text("Dismiss") }
              }
            }
          }
        }

        // Permission rationale card
        if (!hasMicPermission && permissionDeniedBanner) {
          item(key = "mic_permission_card") {
            TasleemSurfaceCard(highlighted = true, modifier = Modifier.fillMaxWidth()) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                Icon(Icons.Rounded.MicOff, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column(modifier = Modifier.weight(1f)) {
                  Text("Microphone permission needed", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                  Text(
                    "Grant RECORD_AUDIO to speak hands-free with Tasleem AI, or type a prompt below to hear spoken replies.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                OutlinedButton(onClick = { permissionLauncher.launch(Manifest.permission.RECORD_AUDIO) }) {
                  Text("Allow")
                }
              }
            }
          }
        }

        // Orbital visual + Live waveform
        item {
          Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(
              modifier = Modifier
                .size(164.dp)
                .scale(orbScale)
                .clip(CircleShape)
                .background(
                  Brush.radialGradient(
                    listOf(primary.copy(alpha = if (uiState.isListening) 0.48f else 0.30f), Color.Transparent)
                  )
                )
                .padding(14.dp),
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

            Canvas(
              modifier = Modifier
                .fillMaxWidth(0.78f)
                .height(40.dp)
            ) {
              val barCount = 21
              val gap = size.width / (barCount * 1.8f)
              val barWidth = (size.width - gap * (barCount - 1)) / barCount
              val mid = barCount / 2f
              for (i in 0 until barCount) {
                val distanceWeight = 1f - (abs(i - mid) / (mid + 1f))
                val wave = (sin(phase + i * 0.55f) + 1f) * 0.5f
                val barHeight = (size.height * (0.18f + 0.80f * wave * distanceWeight * animatedRms)).coerceAtLeast(6f)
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

            Text(
              text = statusLabel,
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.SemiBold,
              textAlign = TextAlign.Center,
              modifier = Modifier.testTag("voice_status_label"),
            )

            AnimatedVisibility(visible = uiState.partialTranscript.isNotBlank()) {
              Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Text(
                  text = "\"${uiState.partialTranscript}\"",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onPrimaryContainer,
                  textAlign = TextAlign.Center,
                  modifier = Modifier.padding(12.dp),
                )
              }
            }
          }
        }

        // Primary Mic + Interrupt Controls
        item {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
          ) {
            Surface(
              onClick = {
                if (uiState.isListening) {
                  onStopListening()
                } else if (hasMicPermission) {
                  onStartListening()
                } else {
                  permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                }
              },
              shape = CircleShape,
              color = if (uiState.isListening) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer,
              border = BorderStroke(
                1.5.dp,
                if (uiState.isListening) MaterialTheme.colorScheme.error else TasleemThemeTokens.extended.cardBorderHighlight,
              ),
              modifier = Modifier
                .size(72.dp)
                .testTag("voice_mic_button"),
            ) {
              Box(contentAlignment = Alignment.Center) {
                Icon(
                  imageVector = if (uiState.isListening) Icons.Rounded.Stop else Icons.Rounded.Mic,
                  contentDescription = if (uiState.isListening) {
                    stringResource(R.string.cd_voice_mic_stop)
                  } else {
                    stringResource(R.string.cd_voice_mic_start)
                  },
                  tint = if (uiState.isListening) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(32.dp),
                )
              }
            }

            if (uiState.isSpeaking || uiState.isThinking) {
              Button(
                onClick = onInterrupt,
                colors = ButtonDefaults.buttonColors(
                  containerColor = MaterialTheme.colorScheme.errorContainer,
                  contentColor = MaterialTheme.colorScheme.error,
                ),
                modifier = Modifier.testTag("voice_interrupt_button"),
              ) {
                Icon(Icons.Rounded.StopCircle, contentDescription = stringResource(R.string.cd_voice_interrupt))
                Spacer(Modifier.size(8.dp))
                Text(if (uiState.isSpeaking) "Interrupt AI Speech" else "Stop Reply")
              }
            }
          }
        }

        // Voice Profile, Speed & Live Conversation Controls
        item {
          TasleemSurfaceCard(modifier = Modifier.fillMaxWidth()) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text("Live conversation mode", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(
                  "Automatically listen again after AI finishes speaking",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              Switch(
                checked = uiState.liveConversationMode,
                onCheckedChange = onToggleLiveMode,
                modifier = Modifier.testTag("voice_live_mode_switch"),
              )
            }
            Spacer(Modifier.height(10.dp))
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text("Auto-speak AI replies", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(
                  if (uiState.ttsReady) "Android TTS ready" else "Initializing speech engine...",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              Switch(
                checked = uiState.autoSpeakReplies,
                onCheckedChange = onToggleAutoSpeak,
                modifier = Modifier.testTag("voice_autospeak_switch"),
              )
            }
            Spacer(Modifier.height(14.dp))
            Text("Voice profile", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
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
            Spacer(Modifier.height(12.dp))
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

        // Conversation Transcript
        if (uiState.turns.isNotEmpty() || uiState.isThinking) {
          item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
              Text(
                text = "Voice Transcript",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
          items(uiState.turns, key = { it.id }) { turn ->
            VoiceTurnCard(
              turn = turn,
              onSpeak = { onSpeakTurn(turn.text) },
            )
          }
          if (uiState.isThinking) {
            item(key = "voice_thinking") {
              if (uiState.streamingReply.isBlank()) {
                ShimmerSkeletonCard()
              } else {
                TasleemSurfaceCard(highlighted = true, modifier = Modifier.fillMaxWidth()) {
                  MarkdownMessageContent(text = uiState.streamingReply)
                  Spacer(Modifier.height(6.dp))
                  Text(
                    text = "Streaming • ${uiState.streamingModel}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                  )
                }
              }
            }
          }
        }
      }

      // Quick fallback text composer for voice session (great on quiet rooms or emulators)
      Surface(
        modifier = Modifier
          .fillMaxWidth()
          .widthIn(max = 760.dp)
          .padding(horizontal = 16.dp, vertical = 10.dp),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, TasleemThemeTokens.extended.cardBorder),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Icon(Icons.Rounded.RecordVoiceOver, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
          OutlinedTextField(
            value = typedFallback,
            onValueChange = { typedFallback = it },
            placeholder = { Text("Or type to speak with Gemini...") },
            singleLine = true,
            modifier = Modifier
              .weight(1f)
              .testTag("voice_fallback_input"),
          )
          IconButton(
            onClick = {
              val text = typedFallback.trim()
              if (text.isNotEmpty()) {
                typedFallback = ""
                onSubmitPrompt(text)
              }
            },
            enabled = typedFallback.isNotBlank(),
            modifier = Modifier.testTag("voice_fallback_send"),
          ) {
            Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = stringResource(R.string.cd_send_message))
          }
        }
      }
    }
  }
}

@Composable
private fun VoiceTurnCard(
  turn: VoiceTurn,
  onSpeak: () -> Unit,
) {
  val isUser = turn.role == MessageRole.USER
  TasleemSurfaceCard(
    highlighted = !isUser,
    cornerRadius = 18.dp,
    contentPadding = PaddingValues(14.dp),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = if (isUser) "You (Voice)" else "Tasleem • ${turn.modelUsed.ifBlank { "Gemini" }}",
        style = MaterialTheme.typography.labelMedium,
        color = if (isUser) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.SemiBold,
      )
      if (!isUser) {
        IconButton(onClick = onSpeak, modifier = Modifier.size(32.dp)) {
          Icon(
            imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
            contentDescription = "Speak reply again",
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp),
          )
        }
      }
    }
    Spacer(Modifier.height(6.dp))
    if (isUser) {
      Text(turn.text, style = MaterialTheme.typography.bodyLarge)
    } else {
      MarkdownMessageContent(text = turn.text)
    }
  }
}
