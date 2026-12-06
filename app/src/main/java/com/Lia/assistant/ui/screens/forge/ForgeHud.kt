package com.Lia.assistant.ui.screens.forge

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Public
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.Lia.assistant.forge.ForgeStage
import com.Lia.assistant.forge.ForgeUiState
import com.Lia.assistant.ui.components.NovaButton
import com.Lia.assistant.ui.components.NovaButtonStyle
import com.Lia.assistant.ui.components.NovaGlassCard
import com.Lia.assistant.ui.theme.LocalNovaColors
import com.Lia.assistant.ui.theme.LocalNovaReducedMotion
import com.Lia.assistant.ui.theme.NovaShapes
import com.Lia.assistant.ui.theme.NovaSpacing
import com.Lia.assistant.ui.theme.NovaTypography
import com.Lia.assistant.ui.theme.depthSurface
import kotlin.math.roundToInt

@Composable
fun ForgeHud(
  state: ForgeUiState,
  onCancel: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = LocalNovaColors.current
  val reducedMotion = LocalNovaReducedMotion.current
  val haptics = LocalHapticFeedback.current

  var lastStageIdx by remember(state.buildId) { mutableIntStateOf(0) }
  LaunchedEffect(state.stage.index) {
    if (state.stage.index > lastStageIdx) {
      lastStageIdx = state.stage.index
      haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }
  }

  val animatedProgress by animateFloatAsState(
    targetValue = state.progress.coerceIn(0f, 1f),
    animationSpec = tween(durationMillis = if (reducedMotion) 0 else 280),
    label = "forgeProgress",
  )
  val percent = (animatedProgress * 100f).roundToInt()

  Box(
    modifier = modifier
      .fillMaxSize()
      .statusBarsPadding()
      .navigationBarsPadding()
      .padding(NovaSpacing.lg),
  ) {
    // Top prompt chip
    Row(
      modifier = Modifier
        .align(Alignment.TopCenter)
        .widthIn(max = 560.dp)
        .depthSurface(
          shape = NovaShapes.pill,
          elevation = 8.dp,
          backgroundColor = colors.surfaceGlass,
          borderColor = colors.surfaceBorder,
        )
        .padding(horizontal = NovaSpacing.lg, vertical = NovaSpacing.sm),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(NovaSpacing.sm),
    ) {
      Icon(
        imageVector = Icons.Default.Public,
        contentDescription = "Website prompt",
        tint = colors.accent,
      )
      Text(
        text = state.prompt,
        style = MaterialTheme.typography.bodyMedium,
        color = colors.textPrimary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }

    // Bottom glass HUD card
    NovaGlassCard(
      elevation = 16.dp,
      borderColor = colors.accent.copy(alpha = 0.4f),
      modifier = Modifier
        .align(Alignment.BottomCenter)
        .widthIn(max = 560.dp)
        .fillMaxWidth()
        .semantics { liveRegion = LiveRegionMode.Polite },
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = if (state.isEdit) "EDITING WEBSITE" else "WEBSITE FORGE",
            style = MaterialTheme.typography.labelSmall,
            color = colors.accent,
          )
          Spacer(Modifier.height(2.dp))
          if (reducedMotion) {
            Text(
              text = state.stage.label,
              style = MaterialTheme.typography.titleLarge,
              color = colors.textPrimary,
            )
          } else {
            AnimatedContent(
              targetState = state.stage.label,
              transitionSpec = {
                (fadeIn(tween(220)) + slideInVertically { it / 2 })
                  .togetherWith(fadeOut(tween(160)) + slideOutVertically { -it / 2 })
              },
              label = "forgeStageLabel",
            ) { label ->
              Text(
                text = label,
                style = MaterialTheme.typography.titleLarge,
                color = colors.textPrimary,
              )
            }
          }
        }

        Text(
          text = "$percent%",
          style = NovaTypography.displayMedium,
          color = colors.accent,
        )
      }

      Spacer(Modifier.height(NovaSpacing.md))

      // 6-segment stage track
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        ForgeStage.entries.forEach { st ->
          val active = st.index <= state.stage.index
          Box(
            modifier = Modifier
              .weight(1f)
              .height(6.dp)
              .clip(NovaShapes.pill)
              .background(if (active) colors.accent else colors.surfaceBorder),
          )
        }
      }

      Spacer(Modifier.height(NovaSpacing.md))

      // 4 metrics: KB, Sections, tok/s, Elapsed
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        MetricChip(label = "Size", value = String.format("%.1f KB", state.metrics.chars / 1024f))
        MetricChip(label = "Sections", value = state.metrics.sections.toString())
        MetricChip(label = "Speed", value = "${state.metrics.tokensPerSec} tok/s")
        MetricChip(label = "Elapsed", value = "${state.metrics.elapsedSec}s")
      }

      Spacer(Modifier.height(NovaSpacing.md))

      NovaButton(
        text = "Cancel Build",
        icon = Icons.Default.Close,
        onClick = onCancel,
        style = NovaButtonStyle.SECONDARY,
        modifier = Modifier
          .fillMaxWidth()
          .defaultMinSize(minHeight = 48.dp),
        testTag = "forge_cancel_button",
      )
    }
  }
}

@Composable
private fun MetricChip(label: String, value: String) {
  val colors = LocalNovaColors.current
  Column(horizontalAlignment = Alignment.CenterHorizontally) {
    Text(
      text = value,
      style = MaterialTheme.typography.labelLarge,
      color = colors.textPrimary,
    )
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      color = colors.textTertiary,
    )
  }
}
