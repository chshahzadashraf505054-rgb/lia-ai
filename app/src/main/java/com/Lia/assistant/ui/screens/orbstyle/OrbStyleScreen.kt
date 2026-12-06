package com.Lia.assistant.ui.screens.orbstyle

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.Lia.assistant.data.NovaAppState
import com.Lia.assistant.ui.components.NovaGlassCard
import com.Lia.assistant.ui.components.NovaOrb
import com.Lia.assistant.ui.components.NovaOrbState
import com.Lia.assistant.ui.components.NovaOrbStyle
import com.Lia.assistant.ui.components.NovaTopBar
import com.Lia.assistant.ui.fx.LiaOrb3D
import com.Lia.assistant.ui.theme.LocalNovaColors
import com.Lia.assistant.ui.theme.LocalNovaReducedMotion
import com.Lia.assistant.ui.theme.NovaShapes
import com.Lia.assistant.ui.theme.NovaSpacing
import kotlinx.coroutines.launch
import kotlin.math.absoluteValue

@Composable
fun OrbStyleScreen(
  appState: NovaAppState,
  onBack: () -> Unit,
) {
  val colors = LocalNovaColors.current
  val reducedMotion = LocalNovaReducedMotion.current
  val styles = NovaOrbStyle.entries
  val initialPage = styles.indexOf(appState.orbStyle).coerceAtLeast(0)
  val pagerState = rememberPagerState(initialPage = initialPage, pageCount = { styles.size })
  val scope = rememberCoroutineScope()

  var previewState by remember { mutableStateOf(NovaOrbState.IDLE) }

  LaunchedEffect(pagerState.currentPage) {
    appState.applyOrbStyle(styles[pagerState.currentPage])
  }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .statusBarsPadding()
      .navigationBarsPadding(),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    NovaTopBar(
      title = "Orb Style",
      subtitle = "Choose ${appState.assistantName}'s 3D presence",
      onBack = onBack,
    )

    Spacer(Modifier.height(NovaSpacing.md))

    // Large live preview orb
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .height(220.dp),
      contentAlignment = Alignment.Center,
    ) {
      LiaOrb3D(
        state = previewState,
        size = 200.dp,
        amplitude = if (previewState == NovaOrbState.SPEAKING) 0.65f else 0.15f,
        style = appState.orbStyle,
        assistantName = appState.assistantName,
      )
    }

    // Idle / Listening / Speaking toggle chips
    Row(
      horizontalArrangement = Arrangement.spacedBy(NovaSpacing.sm),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      listOf(
        NovaOrbState.IDLE to "Idle",
        NovaOrbState.LISTENING to "Listening",
        NovaOrbState.SPEAKING to "Speaking",
      ).forEach { (stateOption, label) ->
        val selected = previewState == stateOption
        Box(
          modifier = Modifier
            .defaultMinSize(minHeight = 48.dp)
            .clip(NovaShapes.pill)
            .background(if (selected) colors.accent else colors.surfaceGlass)
            .border(1.dp, if (selected) colors.accent else colors.surfaceBorder, NovaShapes.pill)
            .clickable { previewState = stateOption }
            .padding(horizontal = NovaSpacing.lg, vertical = NovaSpacing.sm)
            .testTag("orb_preview_${label.lowercase()}"),
          contentAlignment = Alignment.Center,
        ) {
          Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) colors.onAccent else colors.textPrimary,
          )
        }
      }
    }

    Spacer(Modifier.height(NovaSpacing.xl))

    // Coverflow snapping carousel of the 7 styles
    HorizontalPager(
      state = pagerState,
      pageSize = PageSize.Fixed(200.dp),
      contentPadding = PaddingValues(horizontal = 90.dp),
      pageSpacing = NovaSpacing.md,
      modifier = Modifier
        .fillMaxWidth()
        .weight(1f),
    ) { page ->
      val style = styles[page]
      val pageOffset = (pagerState.currentPage - page) + pagerState.currentPageOffsetFraction
      val absOffset = pageOffset.absoluteValue.coerceIn(0f, 1.5f)
      val scale = 1f - absOffset * 0.16f
      val rotY = if (reducedMotion) 0f else (pageOffset * 35f).coerceIn(-35f, 35f)
      val selected = pagerState.currentPage == page

      NovaGlassCard(
        elevation = if (selected) 14.dp else 6.dp,
        borderColor = if (selected) colors.accent else colors.surfaceBorder,
        modifier = Modifier
          .width(200.dp)
          .graphicsLayer {
            scaleX = scale
            scaleY = scale
            rotationY = rotY
            cameraDistance = 12f * density
          }
          .clickable {
            scope.launch { pagerState.animateScrollToPage(page) }
          }
          .testTag("orb_style_card_${style.name.lowercase()}"),
      ) {
        Column(
          modifier = Modifier.fillMaxWidth(),
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          NovaOrb(
            state = previewState,
            style = style,
            size = 92.dp,
            amplitude = if (previewState == NovaOrbState.SPEAKING) 0.5f else 0.1f,
            assistantName = appState.assistantName,
          )
          Spacer(Modifier.height(NovaSpacing.md))
          Text(
            text = style.displayName,
            style = MaterialTheme.typography.titleMedium,
            color = if (selected) colors.accent else colors.textPrimary,
          )
          Spacer(Modifier.height(NovaSpacing.xs))
          Text(
            text = style.description,
            style = MaterialTheme.typography.bodySmall,
            color = colors.textSecondary,
            textAlign = TextAlign.Center,
            maxLines = 2,
          )
        }
      }
    }
  }
}
