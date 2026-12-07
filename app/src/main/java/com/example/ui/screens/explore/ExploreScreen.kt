package com.example.ui.screens.explore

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.i18n.LocalAppStrings
import com.example.core.model.ModeCategory
import com.example.core.model.SpecializedModes
import com.example.ui.components.TasleemSurfaceCard
import com.example.ui.components.accentPairForIndex
import com.example.ui.theme.TasleemThemeTokens

@Composable
fun ExploreAiScreen(
  onSelectMode: (modeId: String) -> Unit,
) {
  val strings = LocalAppStrings.current
  var selectedCategory by rememberSaveable { mutableStateOf(ModeCategory.ALL) }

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
                text = "Each mode carries dedicated instructions, formatting focus, and curated starter prompts.",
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
        TasleemSurfaceCard(
          onClick = { onSelectMode(mode.id) },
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
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Text(
                  text = mode.title,
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = FontWeight.SemiBold,
                  modifier = Modifier.weight(1f),
                )
                Icon(
                  imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.size(18.dp),
                )
              }
              Text(
                text = mode.description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              Spacer(Modifier.height(2.dp))
              Text(
                text = "Instruction: ${mode.systemInstructionSummary}",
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
  }
}
