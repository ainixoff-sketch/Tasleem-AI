package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

// --- Premium Dark Palette (Obsidian Navy + Luminous Violet & Electric Blue) ---
val DarkBackground = Color(0xFF060913)
val DarkSurface = Color(0xFF0B1020)
val DarkSurfaceVariant = Color(0xFF141D35)
val DarkSurfaceContainerLowest = Color(0xFF04060D)
val DarkSurfaceContainerLow = Color(0xFF0E1428)
val DarkSurfaceContainer = Color(0xFF131B33)
val DarkSurfaceContainerHigh = Color(0xFF1A2442)
val DarkSurfaceContainerHighest = Color(0xFF222F54)

val DarkPrimary = Color(0xFF947BFF)
val DarkOnPrimary = Color(0xFF0B0524)
val DarkPrimaryContainer = Color(0xFF2B1F6B)
val DarkOnPrimaryContainer = Color(0xFFE9E2FF)

val DarkSecondary = Color(0xFF56AEFF)
val DarkOnSecondary = Color(0xFF041A33)
val DarkSecondaryContainer = Color(0xFF12325C)
val DarkOnSecondaryContainer = Color(0xFFD6EAFF)

val DarkTertiary = Color(0xFF3CE0D0)
val DarkOnTertiary = Color(0xFF022420)
val DarkTertiaryContainer = Color(0xFF0E3E39)
val DarkOnTertiaryContainer = Color(0xFFC8FBF5)

val DarkOnBackground = Color(0xFFF2F4FF)
val DarkOnSurface = Color(0xFFF2F4FF)
val DarkOnSurfaceVariant = Color(0xFF9BA7C7)
val DarkOutline = Color(0xFF334166)
val DarkOutlineVariant = Color(0xFF222D4A)

val DarkError = Color(0xFFFF7A8A)
val DarkOnError = Color(0xFF3B060E)
val DarkErrorContainer = Color(0xFF5C1320)
val DarkOnErrorContainer = Color(0xFFFFD9DE)

// --- Premium Light Palette (Alabaster Lavender + Royal Violet & Cobalt Blue) ---
val LightBackground = Color(0xFFF6F4FC)
val LightSurface = Color(0xFFFFFFFF)
val LightSurfaceVariant = Color(0xFFECE7F8)
val LightSurfaceContainerLowest = Color(0xFFFFFFFF)
val LightSurfaceContainerLow = Color(0xFFF9F7FE)
val LightSurfaceContainer = Color(0xFFF1EDFA)
val LightSurfaceContainerHigh = Color(0xFFE8E2F6)
val LightSurfaceContainerHighest = Color(0xFFDFD7F2)

val LightPrimary = Color(0xFF5B3CE6)
val LightOnPrimary = Color(0xFFFFFFFF)
val LightPrimaryContainer = Color(0xFFE7E0FF)
val LightOnPrimaryContainer = Color(0xFF1D0D66)

val LightSecondary = Color(0xFF2563EB)
val LightOnSecondary = Color(0xFFFFFFFF)
val LightSecondaryContainer = Color(0xFFDBEAFE)
val LightOnSecondaryContainer = Color(0xFF0B276B)

val LightTertiary = Color(0xFF0D9488)
val LightOnTertiary = Color(0xFFFFFFFF)
val LightTertiaryContainer = Color(0xFFCCFBF1)
val LightOnTertiaryContainer = Color(0xFF043832)

val LightOnBackground = Color(0xFF111428)
val LightOnSurface = Color(0xFF111428)
val LightOnSurfaceVariant = Color(0xFF525B7A)
val LightOutline = Color(0xFFC2B9DC)
val LightOutlineVariant = Color(0xFFDDD6EE)

val LightError = Color(0xFFDC2626)
val LightOnError = Color(0xFFFFFFFF)
val LightErrorContainer = Color(0xFFFEE2E2)
val LightOnErrorContainer = Color(0xFF6B0B0B)

@Immutable
data class TasleemExtendedColors(
  val isDark: Boolean,
  val glowPrimary: Color,
  val glowSecondary: Color,
  val glowTertiary: Color,
  val cardBorder: Color,
  val cardBorderHighlight: Color,
  val shimmerBase: Color,
  val shimmerHighlight: Color,
  val success: Color,
  val onSuccess: Color,
  val successContainer: Color,
  val warning: Color,
  val warningContainer: Color,
  val gradientStart: Color,
  val gradientEnd: Color,
)

val DarkTasleemExtendedColors = TasleemExtendedColors(
  isDark = true,
  glowPrimary = Color(0x388B6CFF),
  glowSecondary = Color(0x284EA8FF),
  glowTertiary = Color(0x1E38DFD1),
  cardBorder = Color(0xFF233052),
  cardBorderHighlight = Color(0x668B6CFF),
  shimmerBase = Color(0xFF16203B),
  shimmerHighlight = Color(0xFF26355E),
  success = Color(0xFF4ADE80),
  onSuccess = Color(0xFF052E16),
  successContainer = Color(0xFF0F3B24),
  warning = Color(0xFFFBBF24),
  warningContainer = Color(0xFF3D2C08),
  gradientStart = Color(0xFF7B5CFF),
  gradientEnd = Color(0xFF3B82F6),
)

val LightTasleemExtendedColors = TasleemExtendedColors(
  isDark = false,
  glowPrimary = Color(0x225B3CE6),
  glowSecondary = Color(0x1C2563EB),
  glowTertiary = Color(0x140D9488),
  cardBorder = Color(0xFFE0D9F0),
  cardBorderHighlight = Color(0x555B3CE6),
  shimmerBase = Color(0xFFE9E4F5),
  shimmerHighlight = Color(0xFFF6F3FD),
  success = Color(0xFF15803D),
  onSuccess = Color(0xFFFFFFFF),
  successContainer = Color(0xFFDCFCE7),
  warning = Color(0xFFB45309),
  warningContainer = Color(0xFFFEF3C7),
  gradientStart = Color(0xFF5B3CE6),
  gradientEnd = Color(0xFF2563EB),
)
