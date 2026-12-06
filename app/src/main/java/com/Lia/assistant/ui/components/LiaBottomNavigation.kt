package com.Lia.assistant.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.Lia.assistant.ui.fx.LiaOrb3D
import com.Lia.assistant.ui.theme.LocalNovaColors
import com.Lia.assistant.ui.theme.NovaShapes
import com.Lia.assistant.ui.theme.NovaSpacing
import com.Lia.assistant.ui.theme.depthSurface

object NovaRoutes {
  const val SPLASH = "splash"
  const val ONBOARDING = "onboarding"
  const val HOME = "home"
  const val CHAT = "chat"
  const val HISTORY = "history"
  const val SETTINGS = "settings"
  const val VOICE = "voice"
  const val QUICK_ACTIONS = "quick_actions"
  const val PROFILE = "profile"
  const val PERSONALITY = "personality"
  const val ORB_STYLE = "orb_style"
  const val PRIVACY = "privacy"
  const val PERMISSIONS = "permissions"
  const val ABOUT = "about"
  const val DEBUG = "debug"
  const val FORGE = "forge"

  val BOTTOM_BAR_ROUTES = setOf(HOME, CHAT, HISTORY, SETTINGS)
}

@Composable
fun LiaBottomNavigation(
  currentRoute: String?,
  orbState: NovaOrbState,
  orbStyle: NovaOrbStyle,
  amplitude: Float,
  assistantName: String,
  onNavigate: (String) -> Unit,
  onOpenVoice: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = LocalNovaColors.current

  Box(
    modifier = modifier
      .fillMaxWidth()
      .navigationBarsPadding()
      .padding(horizontal = NovaSpacing.lg, vertical = NovaSpacing.md),
    contentAlignment = Alignment.BottomCenter,
  ) {
    Box(
      modifier = Modifier
        .widthIn(max = 520.dp)
        .fillMaxWidth(),
      contentAlignment = Alignment.BottomCenter,
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .height(66.dp)
          .depthSurface(
            shape = NovaShapes.large,
            elevation = 14.dp,
            backgroundColor = colors.surfaceGlass,
            borderColor = colors.surfaceBorder,
          )
          .padding(horizontal = NovaSpacing.sm),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        BottomNavItem(
          label = "Home",
          selected = currentRoute == NovaRoutes.HOME,
          selectedIcon = Icons.Filled.Home,
          unselectedIcon = Icons.Outlined.Home,
          onClick = { onNavigate(NovaRoutes.HOME) },
          testTag = "nav_home",
          modifier = Modifier.weight(1f),
        )
        BottomNavItem(
          label = "Chat",
          selected = currentRoute == NovaRoutes.CHAT,
          selectedIcon = Icons.Filled.ChatBubble,
          unselectedIcon = Icons.Outlined.ChatBubbleOutline,
          onClick = { onNavigate(NovaRoutes.CHAT) },
          testTag = "nav_chat",
          modifier = Modifier.weight(1f),
        )

        Spacer(modifier = Modifier.weight(1f))

        BottomNavItem(
          label = "History",
          selected = currentRoute == NovaRoutes.HISTORY,
          selectedIcon = Icons.Filled.History,
          unselectedIcon = Icons.Outlined.History,
          onClick = { onNavigate(NovaRoutes.HISTORY) },
          testTag = "nav_history",
          modifier = Modifier.weight(1f),
        )
        BottomNavItem(
          label = "Settings",
          selected = currentRoute == NovaRoutes.SETTINGS,
          selectedIcon = Icons.Filled.Settings,
          unselectedIcon = Icons.Outlined.Settings,
          onClick = { onNavigate(NovaRoutes.SETTINGS) },
          testTag = "nav_settings",
          modifier = Modifier.weight(1f),
        )
      }

      // Centre raised Talk orb docked in the bottom bar
      Box(
        modifier = Modifier
          .offset(y = (-14).dp)
          .size(64.dp)
          .clip(CircleShape)
          .background(colors.surfaceRaised, CircleShape)
          .border(1.5.dp, colors.accent.copy(alpha = 0.65f), CircleShape)
          .clickable(onClick = onOpenVoice)
          .testTag("nav_talk_orb")
          .semantics { contentDescription = "Talk to $assistantName" },
        contentAlignment = Alignment.Center,
      ) {
        LiaOrb3D(
          state = orbState,
          size = 56.dp,
          amplitude = amplitude,
          style = orbStyle,
          assistantName = assistantName,
        )
      }
    }
  }
}

@Composable
private fun BottomNavItem(
  label: String,
  selected: Boolean,
  selectedIcon: ImageVector,
  unselectedIcon: ImageVector,
  onClick: () -> Unit,
  testTag: String,
  modifier: Modifier = Modifier,
) {
  val colors = LocalNovaColors.current
  val tint = if (selected) colors.accent else colors.textSecondary
  Column(
    modifier = modifier
      .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
      .clip(NovaShapes.small)
      .clickable(
        interactionSource = remember { MutableInteractionSource() },
        indication = androidx.compose.material3.ripple(bounded = false),
        onClick = onClick,
      )
      .testTag(testTag)
      .padding(vertical = NovaSpacing.xs),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center,
  ) {
    Icon(
      imageVector = if (selected) selectedIcon else unselectedIcon,
      contentDescription = label,
      tint = tint,
      modifier = Modifier.size(22.dp),
    )
    Spacer(Modifier.height(2.dp))
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      color = tint,
      maxLines = 1,
    )
  }
}
