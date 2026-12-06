package com.Lia.assistant.ui.fx

import android.view.WindowManager
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.Lia.assistant.ui.components.NovaOrbState
import com.Lia.assistant.ui.theme.LocalNovaReducedMotion
import com.Lia.assistant.voice.VoiceSessionManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle

val EDGE_GLOW_RESTING = Color(0xFF8B5CF6)
val EDGE_GLOW_SPEAKING = Color(0xFFFF6FAE)
val EDGE_GLOW_ERROR = Color(0xFFFF7A85)

@Composable
fun ListeningEdgeGlow(
  state: NovaOrbState,
  amplitude: Float,
  modifier: Modifier = Modifier,
) {
  val reducedMotion = LocalNovaReducedMotion.current
  val targetColor = when (state) {
    NovaOrbState.SPEAKING -> EDGE_GLOW_SPEAKING
    NovaOrbState.ERROR -> EDGE_GLOW_ERROR
    else -> EDGE_GLOW_RESTING
  }
  val glowColor by animateColorAsState(
    targetValue = targetColor,
    animationSpec = tween(durationMillis = if (reducedMotion) 0 else 280),
    label = "edgeGlowColor",
  )

  val transition = rememberInfiniteTransition(label = "edgeGlowPulse")
  val pulseRaw by transition.animateFloat(
    initialValue = 0.55f,
    targetValue = 1.0f,
    animationSpec = infiniteRepeatable(
      animation = tween(1400, easing = LinearEasing),
      repeatMode = RepeatMode.Reverse,
    ),
    label = "edgeGlowPulseAlpha",
  )
  val pulse = if (reducedMotion) 0.78f else pulseRaw
  val ampBoost = (amplitude.coerceIn(0f, 1f) * 0.35f)

  Canvas(modifier = modifier.fillMaxSize()) {
    val edgeWidth = 26.dp.toPx()
    val alphaOuter = (0.28f * pulse + ampBoost).coerceIn(0.12f, 0.70f)
    val alphaInner = (0.65f * pulse + ampBoost).coerceIn(0.25f, 0.95f)

    // Outer soft edge wash
    drawRoundRect(
      color = glowColor.copy(alpha = alphaOuter),
      topLeft = Offset(edgeWidth * 0.25f, edgeWidth * 0.25f),
      size = Size(size.width - edgeWidth * 0.5f, size.height - edgeWidth * 0.5f),
      cornerRadius = CornerRadius(24.dp.toPx(), 24.dp.toPx()),
      style = Stroke(width = edgeWidth),
    )

    // Crisp luminous inner edge stroke
    drawRoundRect(
      brush = Brush.verticalGradient(
        colors = listOf(
          glowColor.copy(alpha = alphaInner),
          glowColor.copy(alpha = alphaInner * 0.55f),
          glowColor.copy(alpha = alphaInner),
        ),
      ),
      topLeft = Offset(1.5.dp.toPx(), 1.5.dp.toPx()),
      size = Size(size.width - 3.dp.toPx(), size.height - 3.dp.toPx()),
      cornerRadius = CornerRadius(20.dp.toPx(), 20.dp.toPx()),
      style = Stroke(width = 3.dp.toPx()),
    )
  }
}

@Composable
fun ListeningEdgeGlowOverlayHost() {
  val isActive by VoiceSessionManager.isActive.collectAsStateWithLifecycle()
  val state by VoiceSessionManager.state.collectAsStateWithLifecycle()
  val amplitude by VoiceSessionManager.amplitude.collectAsStateWithLifecycle()

  if (!isActive && state != NovaOrbState.ERROR) return

  Dialog(
    onDismissRequest = {},
    properties = DialogProperties(
      dismissOnBackPress = false,
      dismissOnClickOutside = false,
      usePlatformDefaultWidth = false,
      decorFitsSystemWindows = false,
    ),
  ) {
    val view = LocalView.current
    SideEffect {
      val dialogWindow = (view.parent as? DialogWindowProvider)?.window ?: return@SideEffect
      dialogWindow.setDimAmount(0f)
      dialogWindow.setBackgroundDrawableResource(android.R.color.transparent)
      dialogWindow.addFlags(
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
          WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
          WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
          WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
      )
    }
    ListeningEdgeGlow(
      state = state,
      amplitude = amplitude,
    )
  }
}
