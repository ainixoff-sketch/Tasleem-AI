package com.example.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.core.i18n.AppStrings

object TasleemRoutes {
  const val SPLASH = "splash"
  const val ONBOARDING = "onboarding"
  const val AUTH = "auth"
  const val HOME = "home"
  const val CHATS = "chats"
  const val EXPLORE = "explore"
  const val LIBRARY = "library"
  const val PROFILE = "profile"

  const val CHAT_BASE = "ai_chat"
  const val CHAT_PATTERN = "ai_chat?conversationId={conversationId}&modeId={modeId}&prompt={prompt}"
  fun chat(
    conversationId: String? = null,
    modeId: String = "general",
    prompt: String = "",
  ): String =
    "$CHAT_BASE?conversationId=${android.net.Uri.encode(conversationId ?: "")}&modeId=$modeId&prompt=${android.net.Uri.encode(prompt)}"

  const val VOICE = "voice_assistant"
  const val IMAGE_STUDIO = "image_studio"
  const val DOCUMENT_STUDIO = "document_studio"
  const val RESEARCH = "research_workspace"
  const val MEMORY = "personal_memory"
  const val SAVED_ITEMS = "saved_items"
  const val SETTINGS = "settings"
  const val LANGUAGE_SETTINGS = "language_settings"
  const val USAGE_DASHBOARD = "usage_dashboard"
  const val PRIVACY_SECURITY = "privacy_security"
  const val HELP_SUPPORT = "help_support"

  val topLevelRoutes = setOf(HOME, CHATS, EXPLORE, LIBRARY, PROFILE)
}

enum class BottomNavTab(
  val route: String,
  val selectedIcon: ImageVector,
  val unselectedIcon: ImageVector,
  val testTag: String,
  val labelSelector: (AppStrings) -> String,
) {
  HOME(
    route = TasleemRoutes.HOME,
    selectedIcon = Icons.Rounded.Home,
    unselectedIcon = Icons.Outlined.Home,
    testTag = "nav_tab_home",
    labelSelector = { it.navHome },
  ),
  CHATS(
    route = TasleemRoutes.CHATS,
    selectedIcon = Icons.Rounded.ChatBubble,
    unselectedIcon = Icons.Outlined.ChatBubbleOutline,
    testTag = "nav_tab_chats",
    labelSelector = { it.navChats },
  ),
  EXPLORE(
    route = TasleemRoutes.EXPLORE,
    selectedIcon = Icons.Rounded.Explore,
    unselectedIcon = Icons.Outlined.Explore,
    testTag = "nav_tab_explore",
    labelSelector = { it.navExplore },
  ),
  LIBRARY(
    route = TasleemRoutes.LIBRARY,
    selectedIcon = Icons.Rounded.Bookmarks,
    unselectedIcon = Icons.Outlined.Bookmarks,
    testTag = "nav_tab_library",
    labelSelector = { it.navLibrary },
  ),
  PROFILE(
    route = TasleemRoutes.PROFILE,
    selectedIcon = Icons.Rounded.Person,
    unselectedIcon = Icons.Outlined.PersonOutline,
    testTag = "nav_tab_profile",
    labelSelector = { it.navProfile },
  ),
}
