package com.Lia.assistant.ui.screens.forge

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.Lia.assistant.forge.ForgePhase
import com.Lia.assistant.forge.ForgeUiState
import com.Lia.assistant.ui.theme.LocalNovaColors
import com.Lia.assistant.ui.theme.LocalNovaReducedMotion
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun ForgeFallbackScene(
  state: ForgeUiState,
  modifier: Modifier = Modifier,
) {
  val colors = LocalNovaColors.current
  val reducedMotion = LocalNovaReducedMotion.current
  val transition = rememberInfiniteTransition(label = "forgeFallback")
  val rotRaw by transition.animateFloat(
    initialValue = 0f,
    targetValue = 360f,
    animationSpec = infiniteRepeatable(
      animation = tween(durationMillis = 9000, easing = LinearEasing),
      repeatMode = RepeatMode.Restart,
    ),
    label = "forgeFallbackAngle",
  )
  val rot = if (reducedMotion) 25f else rotRaw
  val isFailed = state.phase == ForgePhase.FAILED || state.phase == ForgePhase.CANCELLED

  Canvas(modifier = modifier.fillMaxSize()) {
    drawRect(
      brush = Brush.verticalGradient(
        colors = listOf(colors.backgroundGradientTop, colors.background),
      ),
    )

    val cx = size.width / 2f
    val cy = size.height * 0.44f
    val coreR = size.minDimension * (0.16f + state.progress * 0.05f)
    val coreTint = if (isFailed) colors.error else colors.accent
    val ringTint = if (isFailed) colors.textTertiary else colors.lagoon

    // Outer ambient glow
    drawCircle(
      brush = Brush.radialGradient(
        colors = listOf(coreTint.copy(alpha = 0.45f), colors.lotus.copy(alpha = 0.16f), colors.background.copy(alpha = 0f)),
        center = Offset(cx, cy),
        radius = coreR * 2.8f,
      ),
      radius = coreR * 2.8f,
      center = Offset(cx, cy),
    )

    // 6-stage orbital ring
    val stageOrbit = coreR * 2.15f
    drawCircle(
      color = ringTint.copy(alpha = 0.25f),
      radius = stageOrbit,
      center = Offset(cx, cy),
      style = Stroke(width = 1.5.dp.toPx()),
    )

    for (i in 0 until 6) {
      val a = ((i * 60f) + rot * 0.2f) * (PI / 180.0)
      val sx = cx + (cos(a) * stageOrbit).toFloat()
      val sy = cy + (sin(a) * stageOrbit).toFloat()
      val lit = i <= state.stage.index
      drawCircle(
        color = if (lit) coreTint else colors.surfaceBorder,
        radius = if (lit) 7.dp.toPx() else 4.dp.toPx(),
        center = Offset(sx, sy),
      )
    }

    // Core pearl
    drawCircle(
      brush = Brush.radialGradient(
        colors = listOf(colors.textPrimary, coreTint, colors.lotus.copy(alpha = 0.7f)),
        center = Offset(cx - coreR * 0.25f, cy - coreR * 0.25f),
        radius = coreR * 1.2f,
      ),
      radius = coreR,
      center = Offset(cx, cy),
    )
  }
}
