package com.example.ui.screens.entry

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.auth.AuthController
import com.example.core.i18n.LocalAppStrings
import com.example.core.i18n.SupportedLanguages
import com.example.ui.components.AmbientGlowBackdrop
import com.example.ui.components.GradientActionButton
import com.example.ui.components.TasleemSurfaceCard
import com.example.ui.theme.TasleemThemeTokens
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun SplashScreen(
  isPreferencesLoaded: Boolean,
  hasCompletedOnboarding: Boolean,
  isSignedIn: Boolean,
  onNavigateToOnboarding: () -> Unit,
  onNavigateToAuth: () -> Unit,
  onNavigateToHome: () -> Unit,
) {
  val strings = LocalAppStrings.current
  val pulse = rememberInfiniteTransition(label = "splash_pulse")
  val scale by pulse.animateFloat(
    initialValue = 0.96f,
    targetValue = 1.05f,
    animationSpec = infiniteRepeatable(
      animation = tween(1400, easing = FastOutSlowInEasing),
      repeatMode = RepeatMode.Reverse,
    ),
    label = "orb_scale",
  )

  LaunchedEffect(isPreferencesLoaded, hasCompletedOnboarding, isSignedIn) {
    if (isPreferencesLoaded) {
      delay(950L)
      when {
        !hasCompletedOnboarding -> onNavigateToOnboarding()
        !isSignedIn -> onNavigateToAuth()
        else -> onNavigateToHome()
      }
    }
  }

  AmbientGlowBackdrop {
    Box(
      modifier = Modifier
        .fillMaxSize()
        .statusBarsPadding()
        .navigationBarsPadding()
        .padding(24.dp),
      contentAlignment = Alignment.Center,
    ) {
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(20.dp),
      ) {
        Box(
          modifier = Modifier
            .size(164.dp)
            .scale(scale)
            .clip(CircleShape)
            .background(
              Brush.radialGradient(
                listOf(
                  MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                  Color.Transparent,
                )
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
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text(
            text = strings.appName,
            style = MaterialTheme.typography.displayMedium,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.testTag("splash_title"),
          )
          Text(
            text = strings.tagline,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
          )
        }
      }

      Surface(
        modifier = Modifier
          .align(Alignment.BottomCenter)
          .padding(bottom = 16.dp),
        shape = RoundedCornerShape(99.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, TasleemThemeTokens.extended.cardBorder),
      ) {
        Text(
          text = "CLOUD SYNC • GEMINI AI",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
        )
      }
    }
  }
}

private data class OnboardingSlide(
  val icon: ImageVector,
  val badge: String,
  val title: String,
  val description: String,
)

@Composable
fun OnboardingScreen(
  currentLanguageCode: String,
  isDarkTheme: Boolean,
  onSelectLanguage: (String) -> Unit,
  onToggleTheme: () -> Unit,
  onFinish: () -> Unit,
) {
  val strings = LocalAppStrings.current
  val slides = remember(strings) {
    listOf(
      OnboardingSlide(
        icon = Icons.Rounded.AutoAwesome,
        badge = "01 / INTELLIGENCE",
        title = strings.onboardingTitle1,
        description = strings.onboardingDesc1,
      ),
      OnboardingSlide(
        icon = Icons.Rounded.Translate,
        badge = "02 / MULTILINGUAL + RTL",
        title = strings.onboardingTitle2,
        description = strings.onboardingDesc2,
      ),
      OnboardingSlide(
        icon = Icons.Rounded.GraphicEq,
        badge = "03 / MULTIMODAL STUDIOS",
        title = strings.onboardingTitle3,
        description = strings.onboardingDesc3,
      ),
    )
  }
  val pagerState = rememberPagerState(pageCount = { slides.size })
  val scope = rememberCoroutineScope()

  AmbientGlowBackdrop {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .statusBarsPadding()
        .navigationBarsPadding()
        .padding(horizontal = 24.dp, vertical = 12.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .widthIn(max = 560.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        IconButton(
          onClick = onToggleTheme,
          modifier = Modifier.testTag("onboarding_theme_toggle"),
        ) {
          Icon(
            imageVector = if (isDarkTheme) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
            contentDescription = stringResource(R.string.cd_theme_toggle),
          )
        }
        TextButton(
          onClick = onFinish,
          modifier = Modifier.testTag("onboarding_skip_button"),
        ) {
          Text(strings.skip)
        }
      }

      HorizontalPager(
        state = pagerState,
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth()
          .widthIn(max = 560.dp),
      ) { page ->
        val slide = slides[page]
        Column(
          modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.Center,
        ) {
          Box(
            modifier = Modifier
              .size(210.dp)
              .clip(RoundedCornerShape(42.dp)),
            contentAlignment = Alignment.Center,
          ) {
            Image(
              painter = painterResource(
                if (page == 0) R.drawable.img_tasleem_orb_1796530469186
                else R.drawable.img_explore_hero_1796530469986
              ),
              contentDescription = null,
              contentScale = ContentScale.Crop,
              modifier = Modifier.fillMaxSize(),
            )
            if (page != 0) {
              Box(
                modifier = Modifier
                  .size(72.dp)
                  .clip(CircleShape)
                  .background(Color.Black.copy(alpha = 0.48f)),
                contentAlignment = Alignment.Center,
              ) {
                Icon(
                  imageVector = slide.icon,
                  contentDescription = null,
                  tint = Color.White,
                  modifier = Modifier.size(34.dp),
                )
              }
            }
          }

          Spacer(Modifier.height(28.dp))
          Text(
            text = slide.badge,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
          )
          Spacer(Modifier.height(10.dp))
          Text(
            text = slide.title,
            style = MaterialTheme.typography.displaySmall,
            textAlign = TextAlign.Center,
          )
          Spacer(Modifier.height(12.dp))
          Text(
            text = slide.description,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 8.dp),
          )

          if (page == 1) {
            Spacer(Modifier.height(22.dp))
            Row(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              SupportedLanguages.all.take(4).forEach { lang ->
                FilterChip(
                  selected = currentLanguageCode == lang.code,
                  onClick = { onSelectLanguage(lang.code) },
                  label = { Text(lang.nativeName) },
                  modifier = Modifier.testTag("onboarding_lang_${lang.code}"),
                )
              }
            }
          }
        }
      }

      Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(vertical = 16.dp),
      ) {
        repeat(slides.size) { index ->
          val active = pagerState.currentPage == index
          Box(
            modifier = Modifier
              .height(8.dp)
              .width(if (active) 28.dp else 8.dp)
              .clip(CircleShape)
              .background(
                if (active) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.outlineVariant
              )
          )
        }
      }

      val isLast = pagerState.currentPage == slides.lastIndex
      GradientActionButton(
        text = if (isLast) strings.getStarted else strings.next,
        icon = Icons.AutoMirrored.Rounded.ArrowForward,
        onClick = {
          if (isLast) {
            onFinish()
          } else {
            scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
          }
        },
        modifier = Modifier
          .fillMaxWidth()
          .widthIn(max = 560.dp)
          .testTag("onboarding_primary_button"),
      )
      Spacer(Modifier.height(12.dp))
    }
  }
}

@Composable
fun AuthScreen(
  authController: AuthController,
  isOnline: Boolean,
  onAuthSuccess: () -> Unit,
) {
  val strings = LocalAppStrings.current
  val ext = TasleemThemeTokens.extended
  val context = LocalContext.current
  val scope = rememberCoroutineScope()

  var isLoading by remember { mutableStateOf(false) }
  var errorMessage by rememberSaveable { mutableStateOf<String?>(null) }

  // Attempt silent auto-sign-in once when online for previously authorized accounts.
  LaunchedEffect(isOnline) {
    if (isOnline) {
      authController.attemptAutoSignIn(
        context = context,
        scope = scope,
        onAuthSuccess = onAuthSuccess,
        onUnauthenticated = {},
      )
    }
  }

  AmbientGlowBackdrop {
    Box(
      modifier = Modifier
        .fillMaxSize()
        .statusBarsPadding()
        .navigationBarsPadding(),
      contentAlignment = Alignment.Center,
    ) {
      Column(
        modifier = Modifier
          .fillMaxSize()
          .widthIn(max = 520.dp)
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 24.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(20.dp),
      ) {
        Spacer(Modifier.height(12.dp))
        Box(
          modifier = Modifier
            .size(92.dp)
            .clip(RoundedCornerShape(26.dp))
            .background(
              Brush.radialGradient(
                listOf(MaterialTheme.colorScheme.primary.copy(alpha = 0.25f), Color.Transparent)
              )
            ),
          contentAlignment = Alignment.Center,
        ) {
          Image(
            painter = painterResource(R.drawable.ic_tasleem_mark_1796530466972),
            contentDescription = stringResource(R.string.cd_app_emblem),
            contentScale = ContentScale.Crop,
            modifier = Modifier
              .size(76.dp)
              .clip(RoundedCornerShape(22.dp)),
          )
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = strings.welcomeBack,
            style = MaterialTheme.typography.headlineLarge,
            textAlign = TextAlign.Center,
          )
          Text(
            text = "Sign in with Google to sync your Gemini chats, multilingual preferences, and usage limits securely across devices.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
          )
        }

        AnimatedVisibility(visible = !isOnline) {
          Surface(
            shape = RoundedCornerShape(14.dp),
            color = ext.warningContainer,
            border = BorderStroke(1.dp, ext.warning.copy(alpha = 0.4f)),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.padding(14.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Icon(Icons.Rounded.CloudOff, contentDescription = null, tint = ext.warning)
              Text(
                text = "You are offline. Connect to the internet to sign in with Google.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
              )
            }
          }
        }

        TasleemSurfaceCard(
          highlighted = true,
          modifier = Modifier.fillMaxWidth(),
          contentPadding = PaddingValues(18.dp),
        ) {
          Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            AuthBenefitRow(
              icon = Icons.Rounded.Sync,
              title = "Seamless Cloud Sync",
              subtitle = "Conversations & preferences follow your Google account.",
            )
            AuthBenefitRow(
              icon = Icons.Rounded.Lock,
              title = "Zero-Trust Account Isolation",
              subtitle = "Strict Firestore ownership rules protect every record.",
            )
            AuthBenefitRow(
              icon = Icons.Rounded.CloudDone,
              title = "Online Gemini + Offline Queue",
              subtitle = "Cached chats stay readable offline; prompts queue safely.",
            )
          }
        }

        AnimatedVisibility(visible = errorMessage != null) {
          Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.85f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
            modifier = Modifier
              .fillMaxWidth()
              .testTag("auth_error_banner"),
          ) {
            Row(
              modifier = Modifier.padding(14.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
              Text(
                text = errorMessage.orEmpty(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.weight(1f),
              )
            }
          }
        }

        Button(
          onClick = {
            errorMessage = null
            isLoading = true
            authController.signInWithGoogle(
              context = context,
              scope = scope,
              onAuthSuccess = {
                isLoading = false
                onAuthSuccess()
              },
              onAuthCancelled = {
                isLoading = false
                errorMessage = "Sign-in was cancelled. Select a Google account to continue."
              },
              onAuthError = { msg ->
                isLoading = false
                errorMessage = msg
              },
            )
          },
          enabled = !isLoading,
          shape = RoundedCornerShape(16.dp),
          colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
          ),
          modifier = Modifier
            .fillMaxWidth()
            .height(54.dp)
            .testTag("auth_google_button"),
        ) {
          if (isLoading) {
            CircularProgressIndicator(
              modifier = Modifier.size(22.dp),
              color = MaterialTheme.colorScheme.onPrimary,
              strokeWidth = 2.4.dp,
            )
            Spacer(Modifier.width(12.dp))
            Text("Signing in...", style = MaterialTheme.typography.labelLarge)
          } else {
            Icon(Icons.Rounded.VerifiedUser, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
            Text(strings.continueWithGoogle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
          }
        }

        Text(
          text = "Powered by Firebase Authentication & Jetpack Credential Manager",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          textAlign = TextAlign.Center,
        )
      }
    }
  }
}

@Composable
private fun AuthBenefitRow(
  icon: ImageVector,
  title: String,
  subtitle: String,
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Box(
      modifier = Modifier
        .size(38.dp)
        .clip(RoundedCornerShape(11.dp))
        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)),
      contentAlignment = Alignment.Center,
    ) {
      Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
    }
    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
      Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
      Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
  }
}
