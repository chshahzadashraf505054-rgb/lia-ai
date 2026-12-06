package com.Lia.assistant.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.Lia.assistant.ui.components.NovaOrbState

val LocalBottomBarInset = compositionLocalOf { 0.dp }

private data class StarSpec(val xFrac: Float, val yFrac: Float, val radius: Float, val alpha: Float)

private val SPARSE_STARS = listOf(
  StarSpec(0.12f, 0.08f, 1.4f, 0.45f),
  StarSpec(0.28f, 0.14f, 1.0f, 0.30f),
  StarSpec(0.46f, 0.06f, 1.8f, 0.50f),
  StarSpec(0.71f, 0.11f, 1.2f, 0.36f),
  StarSpec(0.88f, 0.07f, 1.6f, 0.44f),
  StarSpec(0.08f, 0.25f, 1.1f, 0.28f),
  StarSpec(0.35f, 0.29f, 1.3f, 0.32f),
  StarSpec(0.62f, 0.22f, 1.5f, 0.40f),
  StarSpec(0.83f, 0.27f, 1.0f, 0.26f),
  StarSpec(0.19f, 0.44f, 1.2f, 0.25f),
  StarSpec(0.54f, 0.41f, 1.1f, 0.22f),
  StarSpec(0.91f, 0.48f, 1.4f, 0.32f),
  StarSpec(0.15f, 0.67f, 1.0f, 0.22f),
  StarSpec(0.74f, 0.63f, 1.5f, 0.28f),
  StarSpec(0.41f, 0.78f, 1.3f, 0.24f),
  StarSpec(0.86f, 0.84f, 1.2f, 0.28f),
)

fun Modifier.nightSky(
  ambientState: NovaOrbState = NovaOrbState.IDLE,
  tiltX: Float = 0f,
  tiltY: Float = 0f,
): Modifier = composed {
  val colors = LocalNovaColors.current
  val isDark = LocalNovaIsDark.current
  val reducedMotion = LocalNovaReducedMotion.current

  val targetAmbient = when (ambientState) {
    NovaOrbState.IDLE -> colors.lotus.copy(alpha = if (isDark) 0.14f else 0.10f)
    NovaOrbState.LISTENING -> colors.lagoon.copy(alpha = if (isDark) 0.20f else 0.14f)
    NovaOrbState.THINKING -> colors.accent.copy(alpha = if (isDark) 0.16f else 0.12f)
    NovaOrbState.SPEAKING -> colors.accent.copy(alpha = if (isDark) 0.24f else 0.16f)
    NovaOrbState.CONNECTING -> colors.warning.copy(alpha = if (isDark) 0.16f else 0.12f)
    NovaOrbState.ERROR -> colors.error.copy(alpha = if (isDark) 0.20f else 0.14f)
  }

  val animatedAmbient by animateColorAsState(
    targetValue = targetAmbient,
    animationSpec = tween(durationMillis = if (reducedMotion) 0 else NovaMotion.slow),
    label = "nightSkyAmbient",
  )

  val parallaxX = if (reducedMotion) 0f else tiltX.coerceIn(-1f, 1f) * 14f
  val parallaxY = if (reducedMotion) 0f else tiltY.coerceIn(-1f, 1f) * 14f

  drawBehind {
    drawRect(
      brush = Brush.verticalGradient(
        colors = listOf(colors.backgroundGradientTop, colors.background),
      ),
    )

    val glowCenter = Offset(
      x = size.width * 0.5f + parallaxX * 1.4f,
      y = size.height * 0.34f + parallaxY * 1.4f,
    )
    val glowRadius = size.maxDimension * 0.56f
    drawCircle(
      brush = Brush.radialGradient(
        colors = listOf(animatedAmbient, Color.Transparent),
        center = glowCenter,
        radius = glowRadius,
      ),
      center = glowCenter,
      radius = glowRadius,
    )

    val starTint = if (isDark) colors.textPrimary else colors.accent
    for (star in SPARSE_STARS) {
      val sx = (star.xFrac * size.width + parallaxX * 0.5f).coerceIn(0f, size.width)
      val sy = (star.yFrac * size.height + parallaxY * 0.5f).coerceIn(0f, size.height)
      drawCircle(
        color = starTint.copy(alpha = if (isDark) star.alpha else star.alpha * 0.45f),
        radius = star.radius * density,
        center = Offset(sx, sy),
      )
    }
  }
}

fun Modifier.depthSurface(
  shape: Shape = NovaShapes.medium,
  elevation: Dp = 8.dp,
  backgroundColor: Color? = null,
  borderColor: Color? = null,
): Modifier = composed {
  val colors = LocalNovaColors.current
  val fill = backgroundColor ?: colors.surfaceGlass
  val border = borderColor ?: colors.surfaceBorder

  this
    .drawBehind {
      val elevPx = elevation.toPx()
      val radiusPx = 20.dp.toPx()
      // Coloured ambient shadow below card
      drawRoundRect(
        color = colors.depthShadow.copy(alpha = (colors.depthShadow.alpha * 0.45f).coerceIn(0f, 0.55f)),
        topLeft = Offset(0f, elevPx * 0.45f),
        size = size,
        cornerRadius = CornerRadius(radiusPx, radiusPx),
      )
      // Surface fill
      drawRoundRect(
        color = fill,
        cornerRadius = CornerRadius(radiusPx, radiusPx),
      )
      // Border
      drawRoundRect(
        color = border,
        cornerRadius = CornerRadius(radiusPx, radiusPx),
        style = Stroke(width = 1.dp.toPx()),
      )
      // Subtle top rim highlight
      drawLine(
        brush = Brush.horizontalGradient(
          listOf(Color.Transparent, colors.rimLight, Color.Transparent),
        ),
        start = Offset(radiusPx * 0.6f, 1.dp.toPx()),
        end = Offset(size.width - radiusPx * 0.6f, 1.dp.toPx()),
        strokeWidth = 1.dp.toPx(),
      )
    }
    .clip(shape)
}
