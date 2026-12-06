package com.Lia.assistant.ui.screens.splash

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.Lia.assistant.data.AssistantBrand
import com.Lia.assistant.ui.components.NovaOrbState
import com.Lia.assistant.ui.components.NovaOrbStyle
import com.Lia.assistant.ui.fx.LiaOrb3D
import com.Lia.assistant.ui.theme.LocalNovaColors
import com.Lia.assistant.ui.theme.LocalNovaReducedMotion
import com.Lia.assistant.ui.theme.NovaSpacing
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

object SplashSession {
  @Volatile
  var played: Boolean = false
}

private data class StreakParticle(
  val angle: Float,
  val startDist: Float,
  val speed: Float,
  val size: Float,
  val isGold: Boolean,
)

@Composable
fun LiaSplash3D(
  assistantName: String,
  onFinished: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = LocalNovaColors.current
  val reducedMotion = LocalNovaReducedMotion.current
  val progress = remember { Animatable(0f) }
  val dissolve = remember { Animatable(1f) }

  val particles = remember {
    List(140) { idx ->
      val golden = idx * 2.39996f
      StreakParticle(
        angle = golden,
        startDist = 0.28f + ((idx * 37) % 100) / 110f,
        speed = 0.7f + ((idx * 19) % 50) / 100f,
        size = 1.2f + ((idx * 13) % 25) / 12f,
        isGold = idx % 3 == 0,
      )
    }
  }

  LaunchedEffect(Unit) {
    if (reducedMotion) {
      progress.snapTo(1f)
      delay(450)
      dissolve.animateTo(0f, tween(220))
    } else {
      progress.animateTo(1f, tween(durationMillis = 1550, easing = FastOutSlowInEasing))
      delay(220)
      dissolve.animateTo(0f, tween(durationMillis = 360))
    }
    SplashSession.played = true
    onFinished()
  }

  val p = progress.value
  val orbAlpha = ((p - 0.30f) / 0.45f).coerceIn(0f, 1f)
  val titleAlpha = ((p - 0.55f) / 0.35f).coerceIn(0f, 1f)

  Box(
    modifier = modifier
      .fillMaxSize()
      .graphicsLayer { alpha = dissolve.value }
      .clickable(
        interactionSource = remember { MutableInteractionSource() },
        indication = null,
      ) {
        SplashSession.played = true
        onFinished()
      }
      .semantics { contentDescription = "$assistantName intro animation, tap to skip" },
    contentAlignment = Alignment.Center,
  ) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      drawRect(
        brush = Brush.verticalGradient(
          colors = listOf(colors.backgroundGradientTop, colors.background),
        ),
      )

      val cx = size.width / 2f
      val cy = size.height / 2f
      val maxR = size.maxDimension * 0.7f

      if (!reducedMotion) {
        for (pt in particles) {
          val collapse = (1f - (p * pt.speed).coerceIn(0f, 1f))
          val r = pt.startDist * maxR * collapse
          val x = cx + cos(pt.angle + p * 0.6f) * r
          val y = cy + sin(pt.angle + p * 0.6f) * r
          val tailR = (r + 34.dp.toPx() * collapse).coerceAtLeast(r)
          val tx = cx + cos(pt.angle + p * 0.6f) * tailR
          val ty = cy + sin(pt.angle + p * 0.6f) * tailR
          val tint = if (pt.isGold) colors.accent else colors.lagoon
          drawLine(
            color = tint.copy(alpha = (1f - p * 0.7f).coerceIn(0.08f, 0.85f)),
            start = Offset(x, y),
            end = Offset(tx, ty),
            strokeWidth = pt.size.dp.toPx(),
            cap = StrokeCap.Round,
          )
        }
      }
    }

    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center,
    ) {
      Box(
        modifier = Modifier.graphicsLayer {
          alpha = orbAlpha
          val s = 0.65f + 0.35f * orbAlpha
          scaleX = s
          scaleY = s
        },
      ) {
        LiaOrb3D(
          state = NovaOrbState.IDLE,
          size = 172.dp,
          amplitude = (1f - p) * 0.35f,
          style = NovaOrbStyle.NOVA,
          assistantName = assistantName,
        )
      }

      Spacer(Modifier.height(NovaSpacing.xl))

      Text(
        text = if (assistantName == AssistantBrand.NAME) AssistantBrand.FULL_NAME else assistantName,
        style = MaterialTheme.typography.displayLarge,
        color = colors.textPrimary,
        modifier = Modifier.graphicsLayer {
          alpha = titleAlpha
          translationY = (1f - titleAlpha) * 24f
        },
      )
      Spacer(Modifier.height(NovaSpacing.xs))
      Text(
        text = AssistantBrand.TAGLINE,
        style = MaterialTheme.typography.bodyMedium,
        color = colors.textSecondary,
        modifier = Modifier.graphicsLayer { alpha = titleAlpha * 0.9f },
      )
    }
  }
}
