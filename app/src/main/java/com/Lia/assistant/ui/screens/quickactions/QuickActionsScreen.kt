package com.Lia.assistant.ui.screens.quickactions

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.Lia.assistant.data.NovaAppState
import com.Lia.assistant.forge.ForgeController
import com.Lia.assistant.ui.components.NovaGlassCard
import com.Lia.assistant.ui.components.NovaTextInputDialog
import com.Lia.assistant.ui.components.NovaTopBar
import com.Lia.assistant.ui.theme.LocalNovaColors
import com.Lia.assistant.ui.theme.LocalNovaReducedMotion
import com.Lia.assistant.ui.theme.NovaMotion
import com.Lia.assistant.ui.theme.NovaSpacing

private data class QuickActionTile(
  val id: String,
  val title: String,
  val phrase: String,
  val icon: ImageVector,
)

@Composable
fun QuickActionsScreen(
  appState: NovaAppState,
  onBack: () -> Unit,
  onOpenVoice: () -> Unit,
  onOpenChat: (String?) -> Unit,
  onOpenForge: () -> Unit,
) {
  val ctx = LocalContext.current
  val colors = LocalNovaColors.current
  val reducedMotion = LocalNovaReducedMotion.current
  var showForgePrompt by remember { mutableStateOf(false) }

  val tiles = remember(appState.assistantName) {
    listOf(
      QuickActionTile(
        id = "forge",
        title = "Build a website",
        phrase = "${appState.assistantName}, ek cafe ki website banao",
        icon = Icons.Default.Public,
      ),
      QuickActionTile(
        id = "voice",
        title = "Live Voice Mode",
        phrase = "Talk in Hindi, Hinglish, or English",
        icon = Icons.Default.Mic,
      ),
      QuickActionTile(
        id = "open_app",
        title = "Open an app",
        phrase = "\"YouTube kholo\"",
        icon = Icons.Default.Apps,
      ),
      QuickActionTile(
        id = "call",
        title = "Call a contact",
        phrase = "\"Mummy ko call karo\"",
        icon = Icons.Default.Call,
      ),
      QuickActionTile(
        id = "message",
        title = "Send a message",
        phrase = "\"Rahul ko WhatsApp karo\"",
        icon = Icons.Default.Sms,
      ),
      QuickActionTile(
        id = "chat",
        title = "Typed Chat",
        phrase = "Write & brainstorm together",
        icon = Icons.Default.ChatBubble,
      ),
    )
  }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .statusBarsPadding()
      .navigationBarsPadding(),
  ) {
    NovaTopBar(
      title = "Quick Actions",
      subtitle = "Real tools ready on tap",
      onBack = onBack,
    )

    LazyVerticalGrid(
      columns = GridCells.Fixed(2),
      modifier = Modifier.fillMaxSize(),
      contentPadding = PaddingValues(NovaSpacing.lg),
      horizontalArrangement = Arrangement.spacedBy(NovaSpacing.md),
      verticalArrangement = Arrangement.spacedBy(NovaSpacing.md),
    ) {
      items(tiles, key = { it.id }) { tile ->
        val interaction = remember { MutableInteractionSource() }
        val pressed by interaction.collectIsPressedAsState()
        val scale by animateFloatAsState(
          targetValue = if (pressed && !reducedMotion) 0.96f else 1f,
          animationSpec = tween(if (reducedMotion) 0 else NovaMotion.fast),
          label = "tileScale",
        )

        NovaGlassCard(
          elevation = if (pressed) 3.dp else 10.dp,
          modifier = Modifier
            .fillMaxWidth()
            .scale(scale)
            .clickable(
              interactionSource = interaction,
              indication = androidx.compose.material3.ripple(),
            ) {
              when (tile.id) {
                "forge" -> showForgePrompt = true
                "voice", "open_app", "call", "message" -> onOpenVoice()
                "chat" -> onOpenChat(null)
              }
            }
            .testTag("quick_action_${tile.id}"),
        ) {
          Box(
            modifier = Modifier
              .size(44.dp)
              .clip(CircleShape)
              .background(colors.accent.copy(alpha = 0.16f))
              .border(1.dp, colors.accent.copy(alpha = 0.35f), CircleShape),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = tile.icon,
              contentDescription = tile.title,
              tint = colors.accent,
            )
          }
          Spacer(Modifier.height(NovaSpacing.md))
          Text(
            text = tile.title,
            style = MaterialTheme.typography.titleMedium,
            color = colors.textPrimary,
          )
          Spacer(Modifier.height(NovaSpacing.xs))
          Text(
            text = tile.phrase,
            style = MaterialTheme.typography.bodySmall,
            color = colors.textSecondary,
            maxLines = 2,
          )
        }
      }
    }
  }

  if (showForgePrompt) {
    NovaTextInputDialog(
      title = "Build a website",
      initialValue = "A luxury artisan cafe with warm lighting and menu showcase",
      placeholder = "Describe the website you want...",
      confirmLabel = "Forge It",
      onConfirm = { prompt ->
        val outcome = ForgeController.start(ctx, prompt)
        if (outcome is ForgeController.StartOutcome.Started) {
          onOpenForge()
        }
      },
      onDismiss = { showForgePrompt = false },
    )
  }
}
