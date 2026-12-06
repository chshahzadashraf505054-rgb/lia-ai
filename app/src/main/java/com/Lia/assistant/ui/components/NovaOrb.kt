package com.Lia.assistant.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.Lia.assistant.data.AssistantBrand
import com.Lia.assistant.ui.theme.LocalNovaColors
import com.Lia.assistant.ui.theme.LocalNovaReducedMotion
import kotlin.math.PI
import kotlin.math.acos
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

private data class ArcherPoint(
  val x: Float,
  val y: Float,
  val z: Float,
  val seed: Float,
)

@Composable
fun NovaOrb(
  state: NovaOrbState,
  style: NovaOrbStyle = NovaOrbStyle.NOVA,
  size: Dp = 180.dp,
  amplitude: Float = 0f,
  assistantName: String = AssistantBrand.NAME,
  modifier: Modifier = Modifier,
) {
  val colors = LocalNovaColors.current
  val reducedMotion = LocalNovaReducedMotion.current
  val transition = rememberInfiniteTransition(label = "novaOrb")

  val breatheRaw by transition.animateFloat(
    initialValue = 0f,
    targetValue = (2 * PI).toFloat(),
    animationSpec = infiniteRepeatable(
      animation = tween(4200, easing = LinearEasing),
      repeatMode = RepeatMode.Restart,
    ),
    label = "orbBreathe",
  )

  val rotPeriod = when (state) {
    NovaOrbState.THINKING -> 2600
    NovaOrbState.CONNECTING -> 1100
    else -> 9000
  }
  val rotRaw by transition.animateFloat(
    initialValue = 0f,
    targetValue = 360f,
    animationSpec = infiniteRepeatable(
      animation = tween(rotPeriod, easing = LinearEasing),
      repeatMode = RepeatMode.Restart,
    ),
    label = "orbRot",
  )

  val ringRaw by transition.animateFloat(
    initialValue = 0f,
    targetValue = 1f,
    animationSpec = infiniteRepeatable(
      animation = tween(2200, easing = LinearEasing),
      repeatMode = RepeatMode.Restart,
    ),
    label = "orbRings",
  )

  val breathe = if (reducedMotion) 0f else sin(breatheRaw) * 0.035f
  val rotDeg = if (reducedMotion) 0f else rotRaw
  val ringPhase = if (reducedMotion) 0.25f else ringRaw
  val amp = amplitude.coerceIn(0f, 1f)

  val (coreColor, rimColor, haloColor) = when (state) {
    NovaOrbState.IDLE -> Triple(colors.lotus, Color(0xFF8B5CF6), colors.lotus.copy(alpha = 0.28f))
    NovaOrbState.LISTENING -> Triple(colors.lagoon, Color(0xFF7CF5EA), colors.lagoon.copy(alpha = 0.34f))
    NovaOrbState.THINKING -> Triple(colors.accent, colors.lotus, colors.accent.copy(alpha = 0.32f))
    NovaOrbState.SPEAKING -> Triple(colors.accent, colors.lotus, colors.accentSecondary.copy(alpha = 0.38f))
    NovaOrbState.CONNECTING -> Triple(colors.warning, colors.accentSecondary, colors.warning.copy(alpha = 0.28f))
    NovaOrbState.ERROR -> Triple(colors.error.copy(alpha = 0.72f), colors.error, colors.error.copy(alpha = 0.22f))
  }

  val archerPoints = remember {
    val count = 400
    val goldenAngle = PI * (3.0 - sqrt(5.0))
    List(count) { i ->
      val y = 1f - (i.toFloat() / (count - 1)) * 2f
      val radiusAtY = sqrt((1f - y * y).coerceAtLeast(0f))
      val theta = goldenAngle * i
      ArcherPoint(
        x = (cos(theta) * radiusAtY).toFloat(),
        y = y,
        z = (sin(theta) * radiusAtY).toFloat(),
        seed = (i * 0.618034f) % 1f,
      )
    }
  }

  val stateLabel = state.name.lowercase()
  Canvas(
    modifier = modifier
      .size(size)
      .semantics {
        contentDescription = "$assistantName status: $stateLabel"
      },
  ) {
    val center = Offset(this.size.width / 2f, this.size.height / 2f)
    val baseRadius = this.size.minDimension * 0.32f * (1f + breathe + amp * 0.14f)

    // Outer radial halo
    drawCircle(
      brush = Brush.radialGradient(
        colors = listOf(haloColor, Color.Transparent),
        center = center,
        radius = baseRadius * 1.85f,
      ),
      center = center,
      radius = baseRadius * 1.85f,
    )

    if (style == NovaOrbStyle.ARCHER) {
      val rad = rotDeg * (PI / 180.0) * 0.5
      val cosA = cos(rad).toFloat()
      val sinA = sin(rad).toFloat()
      val sphereR = baseRadius * 1.05f
      for (pt in archerPoints) {
        val rx = pt.x * cosA - pt.z * sinA
        val rz = pt.x * sinA + pt.z * cosA
        val depth = ((rz + 1f) * 0.5f).coerceIn(0.1f, 1f)
        val jitter = 1f + amp * 0.18f * sin(pt.seed * 6.28f + rotDeg * 0.1f)
        val px = center.x + rx * sphereR * jitter
        val py = center.y + pt.y * sphereR * jitter
        val particleColor = if (pt.seed > 0.5f) coreColor else rimColor
        drawCircle(
          color = particleColor.copy(alpha = (0.18f + 0.78f * depth)),
          radius = (1.1.dp.toPx() + 1.8.dp.toPx() * depth),
          center = Offset(px, py),
        )
      }
      return@Canvas
    }

    // Listening expanding rings
    if (state == NovaOrbState.LISTENING) {
      for (rIdx in 0..1) {
        val p = (ringPhase + rIdx * 0.5f) % 1f
        val r = baseRadius * (1.05f + p * 0.68f)
        val alpha = (1f - p) * 0.45f
        drawCircle(
          color = rimColor.copy(alpha = alpha),
          radius = r,
          center = center,
          style = Stroke(width = 2.dp.toPx()),
        )
      }
    }

    // Connecting rotating 100-degree arc
    if (state == NovaOrbState.CONNECTING) {
      val arcRadius = baseRadius * 1.24f
      drawArc(
        color = rimColor.copy(alpha = 0.85f),
        startAngle = rotDeg,
        sweepAngle = 100f,
        useCenter = false,
        topLeft = Offset(center.x - arcRadius, center.y - arcRadius),
        size = Size(arcRadius * 2f, arcRadius * 2f),
        style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round),
      )
    }

    // Error pulse ring
    if (state == NovaOrbState.ERROR) {
      val pulseR = baseRadius * (1.12f + 0.18f * ringPhase)
      drawCircle(
        color = colors.error.copy(alpha = (1f - ringPhase) * 0.65f),
        radius = pulseR,
        center = center,
        style = Stroke(width = 2.5.dp.toPx()),
      )
    }

    // Aurora ribbons
    if (style == NovaOrbStyle.AURORA) {
      for (band in 0..2) {
        val bandAngle = rotDeg + band * 120f
        drawArc(
          brush = Brush.sweepGradient(listOf(Color.Transparent, rimColor.copy(alpha = 0.55f), Color.Transparent)),
          startAngle = bandAngle,
          sweepAngle = 140f,
          useCenter = false,
          topLeft = Offset(center.x - baseRadius * 1.18f, center.y - baseRadius * 1.18f),
          size = Size(baseRadius * 2.36f, baseRadius * 2.36f),
          style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round),
        )
      }
    }

    // Core radial gradient
    val coreAlpha = if (state == NovaOrbState.ERROR) 0.72f else 1f
    drawCircle(
      brush = Brush.radialGradient(
        colors = listOf(
          Color.White.copy(alpha = 0.85f * coreAlpha),
          coreColor.copy(alpha = coreAlpha),
          rimColor.copy(alpha = 0.88f * coreAlpha),
        ),
        center = Offset(center.x - baseRadius * 0.28f, center.y - baseRadius * 0.28f),
        radius = baseRadius * 1.3f,
      ),
      center = center,
      radius = baseRadius,
    )

    // Glass specular highlight arc
    if (style == NovaOrbStyle.GLASS) {
      val specR = baseRadius * 0.82f
      drawArc(
        color = Color.White.copy(alpha = 0.65f),
        startAngle = 205f,
        sweepAngle = 72f,
        useCenter = false,
        topLeft = Offset(center.x - specR, center.y - specR),
        size = Size(specR * 2f, specR * 2f),
        style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round),
      )
    }

    // Orbiting particles
    val particleCount = if (state == NovaOrbState.ERROR) {
      0
    } else {
      when (style) {
        NovaOrbStyle.ENERGY -> 8
        NovaOrbStyle.PLASMA -> 6
        NovaOrbStyle.GLASS -> 3
        NovaOrbStyle.MINIMAL, NovaOrbStyle.ARCHER -> 0
        NovaOrbStyle.NOVA, NovaOrbStyle.AURORA -> 5
      }
    }

    for (i in 0 until particleCount) {
      val orbitAngle = ((rotDeg + i * (360f / particleCount)) * PI / 180.0).toFloat()
      val orbitRadius = baseRadius * (1.28f + 0.08f * sin(i * 1.7f + breatheRaw))
      val px = center.x + cos(orbitAngle) * orbitRadius
      val py = center.y + sin(orbitAngle) * orbitRadius * 0.84f
      drawCircle(
        color = (if (i % 2 == 0) coreColor else rimColor).copy(alpha = 0.88f),
        radius = 2.6.dp.toPx() + amp * 1.6.dp.toPx(),
        center = Offset(px, py),
      )
    }
  }
}
