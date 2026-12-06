package com.Lia.assistant.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.Lia.assistant.ui.theme.LocalNovaColors
import com.Lia.assistant.ui.theme.LocalNovaReducedMotion
import com.Lia.assistant.ui.theme.NovaMotion
import com.Lia.assistant.ui.theme.NovaShapes
import com.Lia.assistant.ui.theme.NovaSpacing
import com.Lia.assistant.ui.theme.depthSurface
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class NovaButtonStyle {
  PRIMARY,
  SECONDARY,
  TEXT,
}

@Composable
fun NovaGlassCard(
  modifier: Modifier = Modifier,
  shape: Shape = NovaShapes.medium,
  elevation: Dp = 8.dp,
  backgroundColor: Color? = null,
  borderColor: Color? = null,
  contentPadding: Dp = NovaSpacing.lg,
  content: @Composable ColumnScope.() -> Unit,
) {
  Column(
    modifier = modifier
      .depthSurface(
        shape = shape,
        elevation = elevation,
        backgroundColor = backgroundColor,
        borderColor = borderColor,
      )
      .padding(contentPadding),
    content = content,
  )
}

@Composable
fun NovaButton(
  text: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  style: NovaButtonStyle = NovaButtonStyle.PRIMARY,
  icon: ImageVector? = null,
  enabled: Boolean = true,
  testTag: String? = null,
) {
  val colors = LocalNovaColors.current
  val reducedMotion = LocalNovaReducedMotion.current
  val haptic = LocalHapticFeedback.current
  val interaction = remember { MutableInteractionSource() }
  val pressed by interaction.collectIsPressedAsState()

  LaunchedEffect(pressed) {
    if (pressed && enabled) {
      haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }
  }

  val scale by animateFloatAsState(
    targetValue = if (pressed && !reducedMotion && enabled) 0.96f else 1f,
    animationSpec = tween(durationMillis = if (reducedMotion) 0 else NovaMotion.fast),
    label = "novaButtonScale",
  )

  val bg = when (style) {
    NovaButtonStyle.PRIMARY -> if (enabled) colors.accent else colors.accent.copy(alpha = 0.45f)
    NovaButtonStyle.SECONDARY -> colors.surfaceGlass
    NovaButtonStyle.TEXT -> Color.Transparent
  }
  val fg = when (style) {
    NovaButtonStyle.PRIMARY -> colors.onAccent
    NovaButtonStyle.SECONDARY -> colors.textPrimary
    NovaButtonStyle.TEXT -> colors.accent
  }
  val borderMod = if (style == NovaButtonStyle.SECONDARY) {
    Modifier.border(1.dp, colors.surfaceBorder, NovaShapes.pill)
  } else {
    Modifier
  }

  Box(
    modifier = modifier
      .let { if (testTag != null) it.testTag(testTag) else it }
      .scale(scale)
      .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
      .clip(NovaShapes.pill)
      .background(bg, NovaShapes.pill)
      .then(borderMod)
      .clickable(
        enabled = enabled,
        interactionSource = interaction,
        indication = androidx.compose.material3.ripple(),
        onClick = onClick,
      )
      .padding(horizontal = NovaSpacing.xl, vertical = NovaSpacing.md),
    contentAlignment = Alignment.Center,
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.Center,
    ) {
      if (icon != null) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = fg,
          modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(NovaSpacing.sm))
      }
      Text(
        text = text,
        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
        color = fg,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
fun NovaTextField(
  value: String,
  onValueChange: (String) -> Unit,
  modifier: Modifier = Modifier,
  placeholder: String = "",
  label: String? = null,
  singleLine: Boolean = true,
  visualTransformation: VisualTransformation = VisualTransformation.None,
  trailingIcon: (@Composable () -> Unit)? = null,
  keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
  keyboardActions: KeyboardActions = KeyboardActions.Default,
) {
  val colors = LocalNovaColors.current
  OutlinedTextField(
    value = value,
    onValueChange = onValueChange,
    modifier = modifier.fillMaxWidth(),
    singleLine = singleLine,
    label = label?.let { { Text(it, style = MaterialTheme.typography.labelMedium) } },
    placeholder = {
      Text(
        text = placeholder,
        style = MaterialTheme.typography.bodyLarge,
        color = colors.textTertiary,
      )
    },
    trailingIcon = trailingIcon,
    visualTransformation = visualTransformation,
    keyboardOptions = keyboardOptions,
    keyboardActions = keyboardActions,
    shape = NovaShapes.medium,
    textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.textPrimary),
    colors = OutlinedTextFieldDefaults.colors(
      focusedBorderColor = colors.accent,
      unfocusedBorderColor = colors.surfaceBorder,
      focusedContainerColor = colors.surfaceGlass,
      unfocusedContainerColor = colors.surfaceGlass,
      cursorColor = colors.accent,
      focusedTextColor = colors.textPrimary,
      unfocusedTextColor = colors.textPrimary,
    ),
  )
}

@Composable
fun NovaTopBar(
  title: String,
  onBack: (() -> Unit)? = null,
  modifier: Modifier = Modifier,
  subtitle: String? = null,
  trailing: (@Composable () -> Unit)? = null,
) {
  val colors = LocalNovaColors.current
  Row(
    modifier = modifier
      .fillMaxWidth()
      .padding(horizontal = NovaSpacing.lg, vertical = NovaSpacing.md),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    if (onBack != null) {
      IconButton(
        onClick = onBack,
        modifier = Modifier
          .minimumInteractiveComponentSize()
          .clip(CircleShape)
          .background(colors.surfaceGlass)
          .border(1.dp, colors.surfaceBorder, CircleShape)
          .testTag("top_bar_back"),
      ) {
        Icon(
          imageVector = Icons.AutoMirrored.Filled.ArrowBack,
          contentDescription = "Back",
          tint = colors.textPrimary,
        )
      }
      Spacer(Modifier.width(NovaSpacing.md))
    }

    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = title,
        style = MaterialTheme.typography.titleLarge,
        color = colors.textPrimary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      if (!subtitle.isNullOrBlank()) {
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodySmall,
          color = colors.textSecondary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }

    if (trailing != null) {
      Spacer(Modifier.width(NovaSpacing.sm))
      trailing()
    }
  }
}

@Composable
fun NovaSectionHeader(
  title: String,
  modifier: Modifier = Modifier,
) {
  val colors = LocalNovaColors.current
  Text(
    text = title.uppercase(),
    style = MaterialTheme.typography.labelSmall.copy(
      fontWeight = FontWeight.Bold,
      color = colors.textSecondary,
    ),
    modifier = modifier.padding(horizontal = NovaSpacing.xs, vertical = NovaSpacing.sm),
  )
}

@Composable
fun NovaSettingsRow(
  icon: ImageVector,
  title: String,
  modifier: Modifier = Modifier,
  subtitle: String? = null,
  value: String? = null,
  iconTint: Color? = null,
  checked: Boolean? = null,
  onCheckedChange: ((Boolean) -> Unit)? = null,
  onClick: (() -> Unit)? = null,
  testTag: String? = null,
) {
  val colors = LocalNovaColors.current
  val discTint = iconTint ?: colors.accent
  Row(
    modifier = modifier
      .let { if (testTag != null) it.testTag(testTag) else it }
      .fillMaxWidth()
      .defaultMinSize(minHeight = 56.dp)
      .clip(NovaShapes.small)
      .let { m ->
        if (onClick != null) {
          m.clickable(onClick = onClick)
        } else if (checked != null && onCheckedChange != null) {
          m.clickable { onCheckedChange(!checked) }
        } else {
          m
        }
      }
      .padding(horizontal = NovaSpacing.sm, vertical = NovaSpacing.sm),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Box(
      modifier = Modifier
        .size(40.dp)
        .clip(CircleShape)
        .background(discTint.copy(alpha = 0.16f))
        .border(1.dp, discTint.copy(alpha = 0.35f), CircleShape),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = discTint,
        modifier = Modifier.size(20.dp),
      )
    }

    Spacer(Modifier.width(NovaSpacing.md))

    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        color = colors.textPrimary,
      )
      if (!subtitle.isNullOrBlank()) {
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodySmall,
          color = colors.textSecondary,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }

    if (checked != null && onCheckedChange != null) {
      Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        colors = SwitchDefaults.colors(
          checkedThumbColor = colors.onAccent,
          checkedTrackColor = colors.accent,
          uncheckedThumbColor = colors.textSecondary,
          uncheckedTrackColor = colors.surfaceRaised,
          uncheckedBorderColor = colors.surfaceBorder,
        ),
      )
    } else {
      if (!value.isNullOrBlank()) {
        Text(
          text = value,
          style = MaterialTheme.typography.labelMedium,
          color = colors.textSecondary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.width(NovaSpacing.xs))
      }
      if (onClick != null) {
        Icon(
          imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
          contentDescription = null,
          tint = colors.textTertiary,
        )
      }
    }
  }
}

@Composable
fun NovaEmptyState(
  title: String,
  subtitle: String,
  modifier: Modifier = Modifier,
  actionLabel: String? = null,
  onAction: (() -> Unit)? = null,
) {
  val colors = LocalNovaColors.current
  Column(
    modifier = modifier
      .fillMaxWidth()
      .padding(NovaSpacing.xxl),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center,
  ) {
    NovaOrb(
      state = NovaOrbState.IDLE,
      style = NovaOrbStyle.MINIMAL,
      size = 96.dp,
      amplitude = 0f,
      assistantName = "Lia",
    )
    Spacer(Modifier.height(NovaSpacing.lg))
    Text(
      text = title,
      style = MaterialTheme.typography.headlineMedium,
      color = colors.textPrimary,
      textAlign = TextAlign.Center,
    )
    Spacer(Modifier.height(NovaSpacing.sm))
    Text(
      text = subtitle,
      style = MaterialTheme.typography.bodyMedium,
      color = colors.textSecondary,
      textAlign = TextAlign.Center,
    )
    if (actionLabel != null && onAction != null) {
      Spacer(Modifier.height(NovaSpacing.xl))
      NovaButton(
        text = actionLabel,
        onClick = onAction,
        style = NovaButtonStyle.PRIMARY,
      )
    }
  }
}

@Composable
fun NovaVoiceVisualizer(
  amplitude: Float,
  active: Boolean,
  modifier: Modifier = Modifier,
  ringMode: Boolean = true,
) {
  val colors = LocalNovaColors.current
  val reducedMotion = LocalNovaReducedMotion.current
  val transition = rememberInfiniteTransition(label = "visualizer")
  val phase by transition.animateFloat(
    initialValue = 0f,
    targetValue = (2 * PI).toFloat(),
    animationSpec = infiniteRepeatable(
      animation = tween(durationMillis = 1600, easing = LinearEasing),
      repeatMode = RepeatMode.Restart,
    ),
    label = "visualizerPhase",
  )

  val effectivePhase = if (reducedMotion) 0f else phase
  val amp = if (active) amplitude.coerceIn(0.05f, 1f) else 0f

  Canvas(
    modifier = modifier.semantics {
      contentDescription = if (active) "Voice visualizer active" else "Voice visualizer idle"
    },
  ) {
    val barCount = 48
    if (ringMode) {
      val cx = size.width / 2f
      val cy = size.height / 2f
      val baseRadius = size.minDimension * 0.44f
      val maxBarLen = size.minDimension * 0.08f
      for (i in 0 until barCount) {
        val angle = (i.toFloat() / barCount) * (2f * PI.toFloat())
        val wave = 0.5f + 0.5f * sin(angle * 4f + effectivePhase)
        val len = (2.dp.toPx() + maxBarLen * amp * (0.35f + 0.65f * wave))
        val sx = cx + cos(angle) * baseRadius
        val sy = cy + sin(angle) * baseRadius
        val ex = cx + cos(angle) * (baseRadius + len)
        val ey = cy + sin(angle) * (baseRadius + len)
        drawLine(
          color = colors.accent.copy(alpha = if (active) 0.35f + 0.55f * amp else 0.12f),
          start = Offset(sx, sy),
          end = Offset(ex, ey),
          strokeWidth = 2.dp.toPx(),
          cap = StrokeCap.Round,
        )
      }
    } else {
      val step = size.width / barCount
      val midY = size.height / 2f
      for (i in 0 until barCount) {
        val wave = 0.5f + 0.5f * sin(i * 0.45f + effectivePhase)
        val halfH = (2.dp.toPx() + (size.height * 0.42f) * amp * wave)
        val x = i * step + step * 0.5f
        drawLine(
          color = colors.accent.copy(alpha = if (active) 0.4f + 0.6f * amp else 0.2f),
          start = Offset(x, midY - halfH),
          end = Offset(x, midY + halfH),
          strokeWidth = 2.dp.toPx(),
          cap = StrokeCap.Round,
        )
      }
    }
  }
}

@Composable
fun NovaTypingDots(modifier: Modifier = Modifier) {
  val colors = LocalNovaColors.current
  val reducedMotion = LocalNovaReducedMotion.current
  val transition = rememberInfiniteTransition(label = "typingDots")
  val t by transition.animateFloat(
    initialValue = 0f,
    targetValue = 1f,
    animationSpec = infiniteRepeatable(
      animation = tween(900, easing = LinearEasing),
      repeatMode = RepeatMode.Restart,
    ),
    label = "typingDotsT",
  )

  Row(
    modifier = modifier.semantics { contentDescription = "Typing indicator" },
    horizontalArrangement = Arrangement.spacedBy(6.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    repeat(3) { idx ->
      val phase = if (reducedMotion) 0.6f else (0.35f + 0.65f * ((sin((t * 2 * PI + idx * 1.1).toFloat()) + 1f) * 0.5f))
      Box(
        modifier = Modifier
          .size((7 * (0.85f + 0.2f * phase)).dp)
          .clip(CircleShape)
          .background(colors.accent.copy(alpha = phase)),
      )
    }
  }
}
