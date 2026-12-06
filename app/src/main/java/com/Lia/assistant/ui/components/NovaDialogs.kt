package com.Lia.assistant.ui.components

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.Lia.assistant.ui.theme.LocalNovaColors
import com.Lia.assistant.ui.theme.NovaShapes
import com.Lia.assistant.ui.theme.NovaSpacing

data class PickerOption<T>(
  val value: T,
  val label: String,
  val description: String? = null,
)

@Composable
fun <T> NovaPickerDialog(
  title: String,
  options: List<PickerOption<T>>,
  selected: T,
  onSelect: (T) -> Unit,
  onDismiss: () -> Unit,
) {
  val colors = LocalNovaColors.current
  Dialog(onDismissRequest = onDismiss) {
    NovaGlassCard(
      shape = NovaShapes.large,
      backgroundColor = colors.surface,
      borderColor = colors.surfaceBorder,
    ) {
      Text(
        text = title,
        style = MaterialTheme.typography.headlineMedium,
        color = colors.textPrimary,
      )
      Spacer(Modifier.height(NovaSpacing.md))
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(NovaSpacing.xs),
      ) {
        options.forEach { opt ->
          val isSelected = opt.value == selected
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .defaultMinSize(minHeight = 48.dp)
              .clip(NovaShapes.small)
              .then(
                if (isSelected) {
                  Modifier.border(1.dp, colors.accent.copy(alpha = 0.6f), NovaShapes.small)
                } else {
                  Modifier
                }
              )
              .clickable {
                onSelect(opt.value)
                onDismiss()
              }
              .padding(horizontal = NovaSpacing.sm, vertical = NovaSpacing.sm),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            RadioButton(
              selected = isSelected,
              onClick = {
                onSelect(opt.value)
                onDismiss()
              },
              colors = RadioButtonDefaults.colors(
                selectedColor = colors.accent,
                unselectedColor = colors.textSecondary,
              ),
            )
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = opt.label,
                style = MaterialTheme.typography.titleMedium,
                color = colors.textPrimary,
              )
              if (!opt.description.isNullOrBlank()) {
                Text(
                  text = opt.description,
                  style = MaterialTheme.typography.bodySmall,
                  color = colors.textSecondary,
                )
              }
            }
          }
        }
      }
      Spacer(Modifier.height(NovaSpacing.md))
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End,
      ) {
        NovaButton(
          text = "Close",
          onClick = onDismiss,
          style = NovaButtonStyle.TEXT,
        )
      }
    }
  }
}

@Composable
fun NovaTextInputDialog(
  title: String,
  initialValue: String,
  placeholder: String,
  confirmLabel: String = "Save",
  isSecret: Boolean = false,
  helperText: String? = null,
  onConfirm: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  val colors = LocalNovaColors.current
  var text by remember(initialValue) { mutableStateOf(initialValue) }

  Dialog(onDismissRequest = onDismiss) {
    NovaGlassCard(
      shape = NovaShapes.large,
      backgroundColor = colors.surface,
      borderColor = colors.surfaceBorder,
    ) {
      Text(
        text = title,
        style = MaterialTheme.typography.headlineMedium,
        color = colors.textPrimary,
      )
      if (!helperText.isNullOrBlank()) {
        Spacer(Modifier.height(NovaSpacing.xs))
        Text(
          text = helperText,
          style = MaterialTheme.typography.bodySmall,
          color = colors.textSecondary,
        )
      }
      Spacer(Modifier.height(NovaSpacing.md))
      NovaTextField(
        value = text,
        onValueChange = { text = it },
        placeholder = placeholder,
        visualTransformation = if (isSecret) PasswordVisualTransformation() else VisualTransformation.None,
      )
      Spacer(Modifier.height(NovaSpacing.lg))
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(NovaSpacing.sm, Alignment.End),
      ) {
        NovaButton(
          text = "Cancel",
          onClick = onDismiss,
          style = NovaButtonStyle.TEXT,
        )
        NovaButton(
          text = confirmLabel,
          onClick = {
            onConfirm(text)
            onDismiss()
          },
          style = NovaButtonStyle.PRIMARY,
        )
      }
    }
  }
}

@Composable
fun NovaConfirmDialog(
  title: String,
  message: String,
  confirmLabel: String = "Confirm",
  onConfirm: () -> Unit,
  onDismiss: () -> Unit,
) {
  val colors = LocalNovaColors.current
  Dialog(onDismissRequest = onDismiss) {
    NovaGlassCard(
      shape = NovaShapes.large,
      backgroundColor = colors.surface,
      borderColor = colors.surfaceBorder,
    ) {
      Text(
        text = title,
        style = MaterialTheme.typography.headlineMedium,
        color = colors.textPrimary,
      )
      Spacer(Modifier.height(NovaSpacing.sm))
      Text(
        text = message,
        style = MaterialTheme.typography.bodyLarge,
        color = colors.textSecondary,
      )
      Spacer(Modifier.height(NovaSpacing.lg))
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(NovaSpacing.sm, Alignment.End),
      ) {
        NovaButton(
          text = "Cancel",
          onClick = onDismiss,
          style = NovaButtonStyle.TEXT,
        )
        NovaButton(
          text = confirmLabel,
          onClick = {
            onConfirm()
            onDismiss()
          },
          style = NovaButtonStyle.PRIMARY,
        )
      }
    }
  }
}
