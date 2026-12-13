package com.example.ui.screens.explore

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.data.remote.CloudModeInstruction
import com.example.core.i18n.LocalAppStrings
import com.example.core.memory.MemoryGuardrail
import com.example.core.memory.MemoryGuardrailResult
import com.example.core.memory.ResponseTone
import com.example.core.model.AiMode
import com.example.core.model.ModeCategory
import com.example.core.model.SpecializedModes
import com.example.ui.components.TasleemSurfaceCard
import com.example.ui.components.accentPairForIndex
import com.example.ui.theme.TasleemThemeTokens

@Composable
fun ExploreAiScreen(
  modeCustomizations: Map<String, CloudModeInstruction> = emptyMap(),
  guardrailWarning: String? = null,
  onSelectMode: (modeId: String) -> Unit,
  onSaveModeCustomization: (modeId: String, instruction: String, tone: ResponseTone) -> Boolean = { _, _, _ -> true },
  onResetModeCustomization: (modeId: String) -> Unit = {},
  onClearWarning: () -> Unit = {},
) {
  val strings = LocalAppStrings.current
  var selectedCategory by rememberSaveable { mutableStateOf(ModeCategory.ALL) }
  var customizingMode by remember { mutableStateOf<AiMode?>(null) }

  val filteredModes = remember(selectedCategory) {
    if (selectedCategory == ModeCategory.ALL) SpecializedModes.all
    else SpecializedModes.all.filter { it.category == selectedCategory }
  }

  Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      modifier = Modifier
        .fillMaxSize()
        .widthIn(max = 840.dp),
      contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      item {
        Text(
          text = strings.navExplore,
          style = MaterialTheme.typography.headlineLarge,
        )
      }

      // Hero card
      item {
        Surface(
          shape = RoundedCornerShape(24.dp),
          border = BorderStroke(1.dp, TasleemThemeTokens.extended.cardBorderHighlight),
          modifier = Modifier
            .fillMaxWidth()
            .height(148.dp),
        ) {
          Box(modifier = Modifier.fillMaxSize()) {
            Image(
              painter = painterResource(R.drawable.img_explore_hero_1796530469986),
              contentDescription = stringResource(R.string.cd_hero_banner),
              contentScale = ContentScale.Crop,
              modifier = Modifier.fillMaxSize(),
            )
            Box(
              modifier = Modifier
                .fillMaxSize()
                .background(
                  Brush.horizontalGradient(
                    listOf(Color(0xE0060913), Color(0x66060913))
                  )
                )
            )
            Column(
              modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(20.dp)
                .fillMaxWidth(0.78f),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Text(
                text = "10 SPECIALIZED MODES",
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFF947BFF),
              )
              Text(
                text = "Tailored System Intelligence",
                style = MaterialTheme.typography.headlineSmall,
                color = Color.White,
              )
              Text(
                text = "Customize tone and instructions per mode, or tap any mode to start chatting.",
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFFC8D2F0),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }
      }

      // Category chips
      item {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          items(ModeCategory.entries, key = { it.name }) { category ->
            FilterChip(
              selected = selectedCategory == category,
              onClick = { selectedCategory = category },
              label = { Text(category.label) },
              modifier = Modifier.testTag("explore_filter_${category.name.lowercase()}"),
            )
          }
        }
      }

      items(filteredModes, key = { it.id }) { mode ->
        val (accent, accentContainer) = accentPairForIndex(mode.accentIndex)
        val custom = modeCustomizations[mode.id]
        val activeTone = custom?.let { ResponseTone.fromKey(it.responseTone) }
        val isCustomized = custom != null && (custom.customInstruction.isNotBlank() || activeTone != ResponseTone.BALANCED)

        TasleemSurfaceCard(
          onClick = { onSelectMode(mode.id) },
          highlighted = isCustomized,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("explore_mode_${mode.id}"),
          contentPadding = PaddingValues(16.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
          ) {
            Box(
              modifier = Modifier
                .size(46.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(accentContainer.copy(alpha = 0.8f)),
              contentAlignment = Alignment.Center,
            ) {
              Icon(
                imageVector = mode.icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(24.dp),
              )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                Text(
                  text = mode.title,
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = FontWeight.SemiBold,
                  modifier = Modifier.weight(1f),
                )
                IconButton(
                  onClick = {
                    onClearWarning()
                    customizingMode = mode
                  },
                  modifier = Modifier
                    .size(48.dp)
                    .testTag("explore_customize_${mode.id}"),
                ) {
                  Icon(
                    imageVector = Icons.Rounded.Tune,
                    contentDescription = "Customize ${mode.title}",
                    tint = if (isCustomized) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                  )
                }
                Icon(
                  imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.size(18.dp),
                )
              }
              if (isCustomized && activeTone != null) {
                Surface(
                  shape = RoundedCornerShape(99.dp),
                  color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.8f),
                ) {
                  Text(
                    text = "Custom • ${activeTone.label}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                  )
                }
              }
              Text(
                text = mode.description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              Spacer(Modifier.height(2.dp))
              Text(
                text = if (!custom?.customInstruction.isNullOrBlank()) {
                  "Custom instruction: ${custom.customInstruction}"
                } else {
                  "Instruction: ${mode.systemInstructionSummary}"
                },
                style = MaterialTheme.typography.bodySmall,
                color = accent,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }
      }

      item { Spacer(Modifier.height(16.dp)) }
    }

    customizingMode?.let { mode ->
      ModeCustomizationDialog(
        mode = mode,
        currentCustomization = modeCustomizations[mode.id],
        externalWarning = guardrailWarning,
        onDismiss = { customizingMode = null },
        onSave = { instruction, tone ->
          val ok = onSaveModeCustomization(mode.id, instruction, tone)
          if (ok) {
            customizingMode = null
          }
          ok
        },
        onReset = {
          onResetModeCustomization(mode.id)
          customizingMode = null
        },
      )
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ModeCustomizationDialog(
  mode: AiMode,
  currentCustomization: CloudModeInstruction?,
  externalWarning: String? = null,
  onDismiss: () -> Unit,
  onSave: (instruction: String, tone: ResponseTone) -> Boolean,
  onReset: () -> Unit,
) {
  var instruction by rememberSaveable(mode.id) {
    mutableStateOf(currentCustomization?.customInstruction.orEmpty())
  }
  var selectedTone by rememberSaveable(mode.id) {
    mutableStateOf(ResponseTone.fromKey(currentCustomization?.responseTone))
  }
  var inlineError by remember(mode.id) { mutableStateOf<String?>(null) }
  val shownError = inlineError ?: externalWarning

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
          text = "Customize ${mode.shortTitle}",
          style = MaterialTheme.typography.titleLarge,
          fontWeight = FontWeight.SemiBold,
        )
        Text(
          text = "Response tone",
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          ResponseTone.entries.forEach { tone ->
            FilterChip(
              selected = selectedTone == tone,
              onClick = { selectedTone = tone },
              label = { Text(tone.label) },
              modifier = Modifier.testTag("mode_tone_${tone.name.lowercase()}"),
            )
          }
        }
        OutlinedTextField(
          value = instruction,
          onValueChange = {
            if (it.length <= 600) {
              instruction = it
              inlineError = null
            }
          },
          label = { Text("Custom instruction (optional)") },
          placeholder = { Text("e.g. Always include unit tests and Kotlin Coroutines tips.") },
          supportingText = { Text("${instruction.length}/600") },
          minLines = 2,
          maxLines = 4,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("mode_custom_instruction_input"),
        )
        if (!shownError.isNullOrBlank()) {
          Text(
            text = shownError,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier
              .fillMaxWidth()
              .testTag("mode_custom_error"),
          )
        }
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.End,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          if (currentCustomization != null) {
            TextButton(
              onClick = onReset,
              modifier = Modifier.testTag("mode_custom_reset_button"),
            ) {
              Text("Reset")
            }
          }
          TextButton(onClick = onDismiss) { Text("Cancel") }
          Spacer(Modifier.size(8.dp))
          Button(
            onClick = {
              val trimmed = instruction.trim()
              if (trimmed.isNotEmpty()) {
                when (val check = MemoryGuardrail.inspect(trimmed)) {
                  is MemoryGuardrailResult.Blocked -> {
                    inlineError = check.reason
                    return@Button
                  }
                  MemoryGuardrailResult.Allowed -> Unit
                }
              }
              onSave(trimmed, selectedTone)
            },
            modifier = Modifier.testTag("mode_custom_save_button"),
          ) {
            Text("Save")
          }
        }
      }
    }
  }
}
