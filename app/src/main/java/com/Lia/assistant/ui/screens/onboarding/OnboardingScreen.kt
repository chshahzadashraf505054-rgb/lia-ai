package com.Lia.assistant.ui.screens.onboarding

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.Lia.assistant.data.NovaAppState
import com.Lia.assistant.ui.components.NovaButton
import com.Lia.assistant.ui.components.NovaButtonStyle
import com.Lia.assistant.ui.components.NovaOrbState
import com.Lia.assistant.ui.components.NovaOrbStyle
import com.Lia.assistant.ui.fx.LiaOrb3D
import com.Lia.assistant.ui.theme.LocalNovaColors
import com.Lia.assistant.ui.theme.LocalNovaReducedMotion
import com.Lia.assistant.ui.theme.NovaSpacing
import kotlinx.coroutines.launch

private data class OnboardingPage(
  val title: String,
  val subtitle: String,
  val orbState: NovaOrbState,
)

@Composable
fun OnboardingScreen(
  appState: NovaAppState,
  onComplete: () -> Unit,
) {
  val colors = LocalNovaColors.current
  val reducedMotion = LocalNovaReducedMotion.current
  val name = appState.assistantName
  val pages = listOf(
    OnboardingPage(
      title = "Meet $name, your voice companion",
      subtitle = "Speak naturally in Hindi, Hinglish, or English with real-time Gemini Live voice and natural barge-in.",
      orbState = NovaOrbState.IDLE,
    ),
    OnboardingPage(
      title = "Ten distinct personalities",
      subtitle = "Switch anytime between Normal, Friendly, Teacher, Developer, Nautanki, and more — even mid-session.",
      orbState = NovaOrbState.THINKING,
    ),
    OnboardingPage(
      title = "Voice & typed chat in sync",
      subtitle = "Ask $name to open apps, call contacts, prepare messages, or craft interactive 3D websites in the Website Forge.",
      orbState = NovaOrbState.SPEAKING,
    ),
    OnboardingPage(
      title = "Private & key-owned",
      subtitle = "Your Gemini API key stays locally on your device. Add your key in Settings anytime to start talking.",
      orbState = NovaOrbState.LISTENING,
    ),
  )

  val pagerState = rememberPagerState(pageCount = { pages.size })
  val scope = rememberCoroutineScope()

  Column(
    modifier = Modifier
      .fillMaxSize()
      .statusBarsPadding()
      .navigationBarsPadding()
      .padding(horizontal = NovaSpacing.xl, vertical = NovaSpacing.lg),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.End,
    ) {
      NovaButton(
        text = "Skip",
        onClick = {
          appState.applyHasOnboarded(true)
          onComplete()
        },
        style = NovaButtonStyle.TEXT,
        testTag = "onboarding_skip_button",
      )
    }

    HorizontalPager(
      state = pagerState,
      modifier = Modifier
        .weight(1f)
        .fillMaxWidth(),
    ) { page ->
      val item = pages[page]
      val pageOffset = (pagerState.currentPage - page) + pagerState.currentPageOffsetFraction
      val parallaxOffset = if (reducedMotion) 0f else pageOffset * 90f

      Column(
        modifier = Modifier
          .fillMaxSize()
          .widthIn(max = 520.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
      ) {
        // Distinct orb pose per page
        Box(
          modifier = Modifier.size(230.dp),
          contentAlignment = Alignment.Center,
        ) {
          when (page) {
            0 -> {
              LiaOrb3D(
                state = item.orbState,
                size = 200.dp,
                style = appState.orbStyle,
                assistantName = name,
              )
            }
            1 -> {
              LiaOrb3D(
                state = item.orbState,
                size = 156.dp,
                style = NovaOrbStyle.ENERGY,
                assistantName = name,
                modifier = Modifier.offset(x = (-18).dp, y = (-12).dp),
              )
              LiaOrb3D(
                state = NovaOrbState.IDLE,
                size = 64.dp,
                style = NovaOrbStyle.GLASS,
                assistantName = name,
                modifier = Modifier.offset(x = 68.dp, y = 44.dp),
              )
            }
            2 -> {
              Row(horizontalArrangement = Arrangement.spacedBy(NovaSpacing.lg)) {
                LiaOrb3D(
                  state = NovaOrbState.SPEAKING,
                  size = 112.dp,
                  amplitude = 0.45f,
                  style = NovaOrbStyle.PLASMA,
                  assistantName = name,
                )
                LiaOrb3D(
                  state = NovaOrbState.LISTENING,
                  size = 112.dp,
                  amplitude = 0.25f,
                  style = NovaOrbStyle.AURORA,
                  assistantName = name,
                )
              }
            }
            else -> {
              Canvas(modifier = Modifier.size(216.dp)) {
                drawCircle(
                  color = colors.lagoon.copy(alpha = 0.55f),
                  style = Stroke(width = 3.dp.toPx()),
                )
              }
              LiaOrb3D(
                state = item.orbState,
                size = 162.dp,
                style = NovaOrbStyle.GLASS,
                assistantName = name,
              )
            }
          }
        }

        Spacer(Modifier.height(NovaSpacing.xxl))

        Column(
          modifier = Modifier.graphicsLayer {
            translationX = parallaxOffset * 0.6f
          },
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          Text(
            text = item.title,
            style = MaterialTheme.typography.displayMedium,
            color = colors.textPrimary,
            textAlign = TextAlign.Center,
          )
          Spacer(Modifier.height(NovaSpacing.md))
          Text(
            text = item.subtitle,
            style = MaterialTheme.typography.bodyLarge,
            color = colors.textSecondary,
            textAlign = TextAlign.Center,
          )
        }
      }
    }

    // Page indicators
    Row(
      horizontalArrangement = Arrangement.spacedBy(NovaSpacing.sm),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      repeat(pages.size) { index ->
        val active = pagerState.currentPage == index
        Box(
          modifier = Modifier
            .size(width = if (active) 24.dp else 8.dp, height = 8.dp)
            .clip(CircleShape)
            .background(if (active) colors.accent else colors.surfaceBorder),
        )
      }
    }

    Spacer(Modifier.height(NovaSpacing.xl))

    val isLast = pagerState.currentPage == pages.lastIndex
    NovaButton(
      text = if (isLast) "Get Started" else "Continue",
      onClick = {
        if (isLast) {
          appState.applyHasOnboarded(true)
          onComplete()
        } else {
          scope.launch {
            pagerState.animateScrollToPage(pagerState.currentPage + 1)
          }
        }
      },
      style = NovaButtonStyle.PRIMARY,
      modifier = Modifier.fillMaxWidth().widthIn(max = 420.dp),
      testTag = "onboarding_next_button",
    )
  }
}
