package com.example.ui.screens.profile

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Policy
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.data.remote.CloudUsageLog
import com.example.core.data.remote.CloudUserProfile
import com.example.core.data.remote.UiState
import com.example.core.i18n.LocalAppStrings
import com.example.core.model.DevelopmentRoadmap
import com.example.core.model.PhaseStatus
import com.example.core.model.SupportFaqs
import com.example.ui.components.AmbientGlowBackdrop
import com.example.ui.components.SectionHeader
import com.example.ui.components.ShimmerSkeletonCard
import com.example.ui.components.TasleemSurfaceCard
import com.example.ui.components.TasleemTopBar
import com.example.ui.theme.TasleemThemeTokens
import java.text.DateFormat
import java.util.Date

@Composable
fun UsageDashboardScreen(
  profileState: UiState<CloudUserProfile?>,
  usageLogsState: UiState<List<CloudUsageLog>>,
  onBack: () -> Unit,
) {
  val strings = LocalAppStrings.current
  val profile = (profileState as? UiState.Success)?.data
  val dailyRequests = profile?.dailyRequestCount ?: 0L
  val totalTokens = profile?.totalTokensEstimate ?: 0L

  AmbientGlowBackdrop {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .statusBarsPadding()
        .navigationBarsPadding(),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      TasleemTopBar(title = strings.usageDashboardTitle, subtitle = "Live Firestore Telemetry", onBack = onBack)
      LazyColumn(
        modifier = Modifier
          .fillMaxSize()
          .widthIn(max = 840.dp),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        if (profileState is UiState.Error) {
          item {
            TasleemSurfaceCard {
              Text(
                text = "Cloud sync warning: ${profileState.message}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
              )
            }
          }
        }
        item {
          UsageMeterCard(
            title = "Daily AI Requests",
            valueLabel = "$dailyRequests / 100",
            helper = "Rate-limited per authenticated user (${profile?.lastQuotaDate?.ifBlank { "today" } ?: "today"}).",
            progress = (dailyRequests / 100f).coerceIn(0f, 1f),
          )
        }
        item {
          UsageMeterCard(
            title = "Cumulative Token Estimate",
            valueLabel = "$totalTokens / 500,000 tokens",
            helper = "Logged live to Firestore `usage_logs` after every Gemini response.",
            progress = (totalTokens / 500_000f).coerceIn(0f, 1f),
          )
        }
        item {
          UsageMeterCard(
            title = "File Upload Quota",
            valueLabel = "0 MB / 250 MB",
            helper = "Single-file upload limit: 20 MB with MIME verification (activates in Phase 4 & 5).",
            progress = 0f,
          )
        }
        item {
          TasleemSurfaceCard {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
              Icon(Icons.Rounded.Info, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
              Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("External Service Billing Disclosure", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(
                  text = "Gemini API calls, Cloud Firestore storage, and web search grounding operate on Google Firebase / Google Cloud quotas. Free tiers apply where available; higher production usage may require a paid billing plan.",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }

        item { SectionHeader("Recent AI Usage Logs") }

        when (usageLogsState) {
          is UiState.Loading -> {
            item { ShimmerSkeletonCard() }
          }
          is UiState.Error -> {
            item {
              TasleemSurfaceCard {
                Text(
                  text = usageLogsState.message,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.error,
                )
              }
            }
          }
          is UiState.Success -> {
            if (usageLogsState.data.isEmpty()) {
              item {
                TasleemSurfaceCard {
                  Text(
                    text = "No cloud usage entries recorded yet. Send a Gemini message while online to see live telemetry here.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
            } else {
              items(usageLogsState.data.take(15), key = { it.id }) { log ->
                TasleemSurfaceCard(contentPadding = PaddingValues(14.dp)) {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                      Text(
                        text = "${log.modeId.replaceFirstChar { it.uppercase() }} • ${log.modelUsed}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                      )
                      val whenLabel = log.createdAt?.toDate()?.let {
                        DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(it)
                      } ?: log.dayKey
                      Text(
                        text = "$whenLabel • ${log.promptChars} in / ${log.responseChars} out chars",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                    }
                    Text(
                      text = "~${log.estimatedTokens} tok",
                      style = MaterialTheme.typography.labelMedium,
                      color = MaterialTheme.colorScheme.primary,
                    )
                  }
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
private fun UsageMeterCard(
  title: String,
  valueLabel: String,
  helper: String,
  progress: Float,
) {
  TasleemSurfaceCard {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
      Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
      Text(valueLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
    }
    Spacer(Modifier.height(10.dp))
    LinearProgressIndicator(
      progress = { progress },
      modifier = Modifier
        .fillMaxWidth()
        .height(8.dp)
        .clip(RoundedCornerShape(99.dp)),
    )
    Spacer(Modifier.height(8.dp))
    Text(helper, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
  }
}

@Composable
fun PrivacySecurityScreen(onBack: () -> Unit) {
  val strings = LocalAppStrings.current
  AmbientGlowBackdrop {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .statusBarsPadding()
        .navigationBarsPadding(),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      TasleemTopBar(title = strings.privacySecurityTitle, onBack = onBack)
      LazyColumn(
        modifier = Modifier
          .fillMaxSize()
          .widthIn(max = 840.dp),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        item {
          SecurityPrincipleCard(
            icon = Icons.Rounded.Key,
            title = "No Client-Side AI Secrets",
            description = "Gemini API access in Android uses Firebase AI Logic + Firebase App Check instead of embedding private API keys in APK source code.",
          )
        }
        item {
          SecurityPrincipleCard(
            icon = Icons.Rounded.Lock,
            title = "Zero-Trust Firestore Isolation",
            description = "Every collection (`users`, `conversations`, `messages`, `memories`, `saved_items`, `usage_logs`, `feedback`) enforces strict `request.auth.uid` ownership rules.",
          )
        }
        item {
          SecurityPrincipleCard(
            icon = Icons.Rounded.VerifiedUser,
            title = "Consent-Based Personal Memory",
            description = "Tasleem AI never auto-saves passwords, payment details, or identity numbers. Memory entries are approved, edited, or deleted only by you.",
          )
        }
        item {
          SecurityPrincipleCard(
            icon = Icons.Rounded.Policy,
            title = "Least-Privilege Permissions",
            description = "Phase 1 requests zero dangerous runtime permissions. Media uploads use the zero-permission Android Photo Picker; microphone access is requested only when starting voice capture in Phase 4.",
          )
        }
      }
    }
  }
}

@Composable
private fun SecurityPrincipleCard(
  icon: ImageVector,
  title: String,
  description: String,
) {
  TasleemSurfaceCard {
    Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.Top) {
      Box(
        modifier = Modifier
          .size(40.dp)
          .clip(RoundedCornerShape(12.dp))
          .background(MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.75f)),
        contentAlignment = Alignment.Center,
      ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(20.dp))
      }
      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
      }
    }
  }
}

@Composable
fun HelpSupportScreen(onBack: () -> Unit) {
  val strings = LocalAppStrings.current
  val ext = TasleemThemeTokens.extended
  var expandedFaq by rememberSaveable { mutableStateOf<Int?>(0) }

  AmbientGlowBackdrop {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .statusBarsPadding()
        .navigationBarsPadding(),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      TasleemTopBar(title = strings.helpSupportTitle, subtitle = "Roadmap & FAQs", onBack = onBack)
      LazyColumn(
        modifier = Modifier
          .fillMaxSize()
          .widthIn(max = 840.dp),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        item { SectionHeader("Development Roadmap (Phases 1–7)") }

        items(DevelopmentRoadmap, key = { it.number }) { phase ->
          val badgeBg = when (phase.status) {
            PhaseStatus.COMPLETE -> ext.successContainer
            PhaseStatus.NEXT -> MaterialTheme.colorScheme.primaryContainer
            PhaseStatus.PLANNED -> MaterialTheme.colorScheme.surfaceContainerHighest
          }
          val badgeFg = when (phase.status) {
            PhaseStatus.COMPLETE -> ext.success
            PhaseStatus.NEXT -> MaterialTheme.colorScheme.primary
            PhaseStatus.PLANNED -> MaterialTheme.colorScheme.onSurfaceVariant
          }
          TasleemSurfaceCard(highlighted = phase.status == PhaseStatus.COMPLETE) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                  modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(badgeBg),
                  contentAlignment = Alignment.Center,
                ) {
                  if (phase.status == PhaseStatus.COMPLETE) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = badgeFg, modifier = Modifier.size(16.dp))
                  } else {
                    Text("${phase.number}", style = MaterialTheme.typography.labelSmall, color = badgeFg)
                  }
                }
                Text("Phase ${phase.number}: ${phase.title}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
              }
            }
            Spacer(Modifier.height(6.dp))
            Text(phase.summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            Surface(
              shape = RoundedCornerShape(99.dp),
              color = badgeBg,
              border = BorderStroke(0.5.dp, badgeFg.copy(alpha = 0.4f)),
            ) {
              Text(
                text = phase.status.label.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = badgeFg,
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
              )
            }
          }
        }

        item {
          Spacer(Modifier.height(6.dp))
          SectionHeader("Frequently Asked Questions")
        }

        itemsIndexed(SupportFaqs) { index, faq ->
          val isExpanded = expandedFaq == index
          TasleemSurfaceCard(
            onClick = { expandedFaq = if (isExpanded) null else index },
            contentPadding = PaddingValues(16.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Text(
                text = faq.question,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f).padding(end = 8.dp),
              )
              Icon(
                imageVector = if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            AnimatedVisibility(visible = isExpanded) {
              Text(
                text = faq.answer,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 10.dp),
              )
            }
          }
        }

        item {
          Text(
            text = "Tasleem AI • Android Jetpack Compose • v1.0 (Phase 1)",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(vertical = 12.dp),
          )
        }
      }
    }
  }
}
