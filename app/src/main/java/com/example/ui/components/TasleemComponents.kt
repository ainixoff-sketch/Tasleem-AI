package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.TasleemThemeTokens

@Composable
fun AmbientGlowBackdrop(
  modifier: Modifier = Modifier,
  content: @Composable () -> Unit,
) {
  val bg = MaterialTheme.colorScheme.background
  val ext = TasleemThemeTokens.extended
  Box(
    modifier = modifier
      .fillMaxSize()
      .background(bg)
      .drawBehind {
        drawCircle(
          brush = Brush.radialGradient(
            colors = listOf(ext.glowPrimary, Color.Transparent),
            center = Offset(size.width * 0.15f, size.height * 0.08f),
            radius = size.maxDimension * 0.55f,
          ),
          center = Offset(size.width * 0.15f, size.height * 0.08f),
          radius = size.maxDimension * 0.55f,
        )
        drawCircle(
          brush = Brush.radialGradient(
            colors = listOf(ext.glowSecondary, Color.Transparent),
            center = Offset(size.width * 0.9f, size.height * 0.22f),
            radius = size.maxDimension * 0.45f,
          ),
          center = Offset(size.width * 0.9f, size.height * 0.22f),
          radius = size.maxDimension * 0.45f,
        )
      }
  ) {
    content()
  }
}

@Composable
fun TasleemSurfaceCard(
  modifier: Modifier = Modifier,
  highlighted: Boolean = false,
  cornerRadius: Dp = 20.dp,
  containerColor: Color = MaterialTheme.colorScheme.surfaceContainer,
  contentPadding: PaddingValues = PaddingValues(16.dp),
  onClick: (() -> Unit)? = null,
  content: @Composable ColumnScope.() -> Unit,
) {
  val ext = TasleemThemeTokens.extended
  val border = BorderStroke(
    width = if (highlighted) 1.25.dp else 1.dp,
    color = if (highlighted) ext.cardBorderHighlight else ext.cardBorder,
  )
  val shape = RoundedCornerShape(cornerRadius)
  if (onClick != null) {
    Surface(
      onClick = onClick,
      modifier = modifier,
      shape = shape,
      color = containerColor,
      border = border,
      tonalElevation = if (ext.isDark) 0.dp else 1.dp,
      shadowElevation = if (ext.isDark) 0.dp else 2.dp,
    ) {
      Column(modifier = Modifier.padding(contentPadding), content = content)
    }
  } else {
    Surface(
      modifier = modifier,
      shape = shape,
      color = containerColor,
      border = border,
      tonalElevation = if (ext.isDark) 0.dp else 1.dp,
      shadowElevation = if (ext.isDark) 0.dp else 2.dp,
    ) {
      Column(modifier = Modifier.padding(contentPadding), content = content)
    }
  }
}

@Composable
fun GradientActionButton(
  text: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  icon: ImageVector? = null,
  enabled: Boolean = true,
) {
  val ext = TasleemThemeTokens.extended
  val shape = RoundedCornerShape(16.dp)
  val brush = Brush.horizontalGradient(listOf(ext.gradientStart, ext.gradientEnd))
  Button(
    onClick = onClick,
    enabled = enabled,
    modifier = modifier
      .height(52.dp)
      .clip(shape)
      .background(if (enabled) brush else Brush.horizontalGradient(listOf(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.surfaceVariant))),
    shape = shape,
    colors = ButtonDefaults.buttonColors(
      containerColor = Color.Transparent,
      contentColor = Color.White,
      disabledContainerColor = Color.Transparent,
      disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
    ),
    contentPadding = PaddingValues(horizontal = 20.dp),
  ) {
    if (icon != null) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        modifier = Modifier.size(18.dp),
      )
      Spacer(Modifier.width(8.dp))
    }
    Text(
      text = text,
      style = MaterialTheme.typography.labelLarge,
      fontWeight = FontWeight.SemiBold,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TasleemTopBar(
  title: String,
  onBack: (() -> Unit)? = null,
  subtitle: String? = null,
  actions: @Composable () -> Unit = {},
) {
  CenterAlignedTopAppBar(
    title = {
      Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
          text = title,
          style = MaterialTheme.typography.titleLarge,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        if (!subtitle.isNullOrBlank()) {
          Text(
            text = subtitle,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    },
    navigationIcon = {
      if (onBack != null) {
        IconButton(
          onClick = onBack,
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag("top_bar_back_button"),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
            contentDescription = stringResource(R.string.cd_back),
          )
        }
      }
    },
    actions = { actions() },
    colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
      containerColor = Color.Transparent,
      titleContentColor = MaterialTheme.colorScheme.onBackground,
      navigationIconContentColor = MaterialTheme.colorScheme.onBackground,
      actionIconContentColor = MaterialTheme.colorScheme.onBackground,
    ),
  )
}

@Composable
fun PhaseIntegrationBanner(
  phaseLabel: String,
  title: String,
  description: String,
  modifier: Modifier = Modifier,
) {
  val ext = TasleemThemeTokens.extended
  Surface(
    modifier = modifier.fillMaxWidth(),
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (ext.isDark) 0.42f else 0.55f),
    border = BorderStroke(1.dp, ext.cardBorderHighlight),
  ) {
    Row(
      modifier = Modifier.padding(14.dp),
      verticalAlignment = Alignment.Top,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Box(
        modifier = Modifier
          .size(34.dp)
          .clip(CircleShape)
          .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = Icons.Rounded.Schedule,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(18.dp),
        )
      }
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(
          text = phaseLabel.uppercase(),
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.primary,
        )
        Text(
          text = title,
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.SemiBold,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
          text = description,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }
}

@Composable
fun EmptyStateCard(
  icon: ImageVector,
  title: String,
  description: String,
  modifier: Modifier = Modifier,
  actionLabel: String? = null,
  actionTestTag: String? = null,
  onAction: (() -> Unit)? = null,
) {
  TasleemSurfaceCard(
    modifier = modifier.fillMaxWidth(),
    contentPadding = PaddingValues(horizontal = 24.dp, vertical = 28.dp),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth(),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Box(
        modifier = Modifier
          .size(56.dp)
          .clip(CircleShape)
          .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(26.dp),
        )
      }
      Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        textAlign = TextAlign.Center,
      )
      Text(
        text = description,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
      )
      if (actionLabel != null && onAction != null) {
        Spacer(Modifier.height(4.dp))
        GradientActionButton(
          text = actionLabel,
          onClick = onAction,
          icon = Icons.Rounded.AutoAwesome,
          modifier = if (actionTestTag != null) Modifier.testTag(actionTestTag) else Modifier,
        )
      }
    }
  }
}

@Composable
fun ShimmerSkeletonCard(modifier: Modifier = Modifier) {
  val ext = TasleemThemeTokens.extended
  val transition = rememberInfiniteTransition(label = "shimmer")
  val offset by transition.animateFloat(
    initialValue = -300f,
    targetValue = 900f,
    animationSpec = infiniteRepeatable(
      animation = tween(durationMillis = 1200, easing = LinearEasing),
      repeatMode = RepeatMode.Restart,
    ),
    label = "shimmer_offset",
  )
  val brush = Brush.linearGradient(
    colors = listOf(ext.shimmerBase, ext.shimmerHighlight, ext.shimmerBase),
    start = Offset(offset, 0f),
    end = Offset(offset + 280f, 120f),
  )
  TasleemSurfaceCard(modifier = modifier.fillMaxWidth()) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
      Box(
        modifier = Modifier
          .size(40.dp)
          .clip(CircleShape)
          .background(brush)
      )
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
          modifier = Modifier
            .fillMaxWidth(0.65f)
            .height(14.dp)
            .clip(RoundedCornerShape(7.dp))
            .background(brush)
        )
        Box(
          modifier = Modifier
            .fillMaxWidth(0.9f)
            .height(10.dp)
            .clip(RoundedCornerShape(5.dp))
            .background(brush)
        )
      }
    }
  }
}

@Composable
fun SectionHeader(
  title: String,
  modifier: Modifier = Modifier,
  actionLabel: String? = null,
  onAction: (() -> Unit)? = null,
) {
  Row(
    modifier = modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      text = title,
      style = MaterialTheme.typography.titleMedium,
      fontWeight = FontWeight.SemiBold,
    )
    if (actionLabel != null && onAction != null) {
      TextButton(onClick = onAction) {
        Text(
          text = actionLabel,
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.primary,
        )
      }
    }
  }
}

@Composable
fun SettingNavRow(
  icon: ImageVector,
  title: String,
  subtitle: String? = null,
  trailingText: String? = null,
  testTag: String? = null,
  onClick: () -> Unit,
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
      .minimumInteractiveComponentSize()
      .clickable(onClick = onClick)
      .padding(horizontal = 16.dp, vertical = 14.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    Box(
      modifier = Modifier
        .size(40.dp)
        .clip(RoundedCornerShape(12.dp))
        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(20.dp),
      )
    }
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      if (!subtitle.isNullOrBlank()) {
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
    if (!trailingText.isNullOrBlank()) {
      Text(
        text = trailingText,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.primary,
      )
    }
    Icon(
      imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
      contentDescription = null,
      tint = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.size(20.dp),
    )
  }
}

@Composable
fun accentPairForIndex(index: Int): Pair<Color, Color> =
  when (index % 3) {
    1 -> MaterialTheme.colorScheme.secondary to MaterialTheme.colorScheme.secondaryContainer
    2 -> MaterialTheme.colorScheme.tertiary to MaterialTheme.colorScheme.tertiaryContainer
    else -> MaterialTheme.colorScheme.primary to MaterialTheme.colorScheme.primaryContainer
  }
