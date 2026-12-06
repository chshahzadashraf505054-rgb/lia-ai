package com.Lia.assistant.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.Lia.assistant.ui.theme.LocalNovaColors
import com.Lia.assistant.ui.theme.NovaShapes
import com.Lia.assistant.ui.theme.NovaSpacing
import com.Lia.assistant.ui.theme.depthSurface

data class ChatMessage(
  val id: String,
  val text: String,
  val isUser: Boolean,
  val isStreaming: Boolean = false,
  val isError: Boolean = false,
  val forgePrompt: String? = null,
)

@Composable
fun NovaMessageBubble(
  message: ChatMessage,
  modifier: Modifier = Modifier,
  onCopy: ((String) -> Unit)? = null,
  onRetry: (() -> Unit)? = null,
  onSpeak: ((String) -> Unit)? = null,
  onOpenForge: (() -> Unit)? = null,
) {
  val colors = LocalNovaColors.current
  val alignment = if (message.isUser) Alignment.End else Alignment.Start
  val bubbleBg = when {
    message.isError -> colors.error.copy(alpha = 0.16f)
    message.isUser -> colors.userBubble
    else -> colors.assistantBubble
  }
  val borderColor = when {
    message.isError -> colors.error.copy(alpha = 0.45f)
    message.isUser -> colors.accent.copy(alpha = 0.30f)
    else -> colors.surfaceBorder
  }

  Column(
    modifier = modifier.fillMaxWidth(),
    horizontalAlignment = alignment,
  ) {
    Box(
      modifier = Modifier
        .widthIn(max = 340.dp)
        .depthSurface(
          shape = NovaShapes.medium,
          elevation = if (message.isUser) 4.dp else 8.dp,
          backgroundColor = bubbleBg,
          borderColor = borderColor,
        )
        .padding(horizontal = NovaSpacing.lg, vertical = NovaSpacing.md),
    ) {
      Column {
        if (message.isStreaming && message.text.isBlank()) {
          NovaTypingDots()
        } else {
          Text(
            text = message.text,
            style = MaterialTheme.typography.bodyLarge,
            color = if (message.isError) colors.error else colors.textPrimary,
          )
        }

        if (message.forgePrompt != null && onOpenForge != null) {
          Spacer(Modifier.height(NovaSpacing.sm))
          Row(
            modifier = Modifier
              .clip(NovaShapes.small)
              .background(colors.accent.copy(alpha = 0.16f))
              .border(1.dp, colors.accent.copy(alpha = 0.45f), NovaShapes.small)
              .clickable(onClick = onOpenForge)
              .padding(horizontal = NovaSpacing.md, vertical = NovaSpacing.sm)
              .testTag("open_forge_chip"),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(
              imageVector = Icons.Default.Public,
              contentDescription = "Open Website Forge",
              tint = colors.accent,
              modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(NovaSpacing.sm))
            Text(
              text = "Open Website Forge",
              style = MaterialTheme.typography.labelLarge,
              color = colors.accent,
            )
          }
        }
      }
    }

    if (!message.isUser && !message.isStreaming && message.text.isNotBlank()) {
      Row(
        horizontalArrangement = Arrangement.spacedBy(NovaSpacing.xs),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        if (onCopy != null) {
          IconButton(
            onClick = { onCopy(message.text) },
            modifier = Modifier.minimumInteractiveComponentSize(),
          ) {
            Icon(
              imageVector = Icons.Default.ContentCopy,
              contentDescription = "Copy reply",
              tint = colors.textSecondary,
              modifier = Modifier.size(16.dp),
            )
          }
        }
        if (onSpeak != null && !message.isError) {
          IconButton(
            onClick = { onSpeak(message.text) },
            modifier = Modifier.minimumInteractiveComponentSize(),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.VolumeUp,
              contentDescription = "Speak reply",
              tint = colors.textSecondary,
              modifier = Modifier.size(16.dp),
            )
          }
        }
        if (onRetry != null) {
          IconButton(
            onClick = onRetry,
            modifier = Modifier.minimumInteractiveComponentSize(),
          ) {
            Icon(
              imageVector = Icons.Default.Refresh,
              contentDescription = "Retry reply",
              tint = colors.textSecondary,
              modifier = Modifier.size(16.dp),
            )
          }
        }
      }
    }
  }
}
