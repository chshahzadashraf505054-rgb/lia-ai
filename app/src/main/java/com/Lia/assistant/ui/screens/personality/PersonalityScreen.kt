package com.Lia.assistant.ui.screens.personality

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.SentimentVerySatisfied
import androidx.compose.material.icons.filled.TheaterComedy
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.Lia.assistant.data.NovaAppState
import com.Lia.assistant.data.Personality
import com.Lia.assistant.ui.components.NovaGlassCard
import com.Lia.assistant.ui.components.NovaTopBar
import com.Lia.assistant.ui.theme.LocalNovaColors
import com.Lia.assistant.ui.theme.LocalNovaReducedMotion
import com.Lia.assistant.ui.theme.NovaMotion
import com.Lia.assistant.ui.theme.NovaSpacing

@Composable
fun PersonalityScreen(
  appState: NovaAppState,
  onBack: () -> Unit,
) {
  val colors = LocalNovaColors.current
  val reducedMotion = LocalNovaReducedMotion.current

  Column(
    modifier = Modifier
      .fillMaxSize()
      .statusBarsPadding()
      .navigationBarsPadding(),
  ) {
    NovaTopBar(
      title = "Personalities",
      subtitle = "Changes take effect immediately",
      onBack = onBack,
    )

    LazyVerticalGrid(
      columns = GridCells.Fixed(2),
      modifier = Modifier.fillMaxSize(),
      contentPadding = PaddingValues(NovaSpacing.lg),
      horizontalArrangement = Arrangement.spacedBy(NovaSpacing.md),
      verticalArrangement = Arrangement.spacedBy(NovaSpacing.md),
    ) {
      items(Personality.entries, key = { it.name }) { item ->
        val selected = appState.personality == item
        val scale by animateFloatAsState(
          targetValue = if (selected && !reducedMotion) 1.04f else 1f,
          animationSpec = tween(if (reducedMotion) 0 else NovaMotion.fast),
          label = "personalityScale",
        )
        val dimAlpha = if (selected) 1f else 0.78f

        NovaGlassCard(
          elevation = if (selected) 16.dp else 6.dp,
          borderColor = if (selected) colors.accent else colors.surfaceBorder,
          modifier = Modifier
            .fillMaxWidth()
            .scale(scale)
            .alpha(dimAlpha)
            .clickable { appState.applyPersonality(item) }
            .testTag("personality_${item.name.lowercase()}"),
        ) {
          Box(
            modifier = Modifier
              .size(42.dp)
              .clip(CircleShape)
              .background(if (selected) colors.accent.copy(alpha = 0.22f) else colors.surfaceRaised)
              .border(
                1.dp,
                if (selected) colors.accent else colors.surfaceBorder,
                CircleShape,
              ),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = iconForPersonality(item),
              contentDescription = item.displayName,
              tint = if (selected) colors.accent else colors.textSecondary,
              modifier = Modifier.size(20.dp),
            )
          }
          Spacer(Modifier.height(NovaSpacing.md))
          Text(
            text = item.displayName,
            style = MaterialTheme.typography.titleMedium,
            color = if (selected) colors.accent else colors.textPrimary,
          )
          Spacer(Modifier.height(NovaSpacing.xs))
          Text(
            text = item.description,
            style = MaterialTheme.typography.bodySmall,
            color = colors.textSecondary,
            maxLines = 2,
          )
        }
      }
    }
  }
}

private fun iconForPersonality(p: Personality): ImageVector = when (p) {
  Personality.NORMAL -> Icons.Default.AutoAwesome
  Personality.FRIENDLY -> Icons.Default.EmojiEmotions
  Personality.PROFESSIONAL -> Icons.Default.Work
  Personality.FUNNY -> Icons.Default.SentimentVerySatisfied
  Personality.COMPANION -> Icons.Default.FavoriteBorder
  Personality.GF_MODE -> Icons.Default.Favorite
  Personality.TEACHER -> Icons.Default.School
  Personality.DEVELOPER -> Icons.Default.Code
  Personality.HUNGRY -> Icons.Default.Restaurant
  Personality.NAUTANKI -> Icons.Default.TheaterComedy
}
