package com.Lia.assistant.ui.screens.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.Lia.assistant.data.NovaAppState
import com.Lia.assistant.license.AccessKeySection
import com.Lia.assistant.ui.components.NovaButton
import com.Lia.assistant.ui.components.NovaButtonStyle
import com.Lia.assistant.ui.components.NovaGlassCard
import com.Lia.assistant.ui.components.NovaSectionHeader
import com.Lia.assistant.ui.components.NovaTextField
import com.Lia.assistant.ui.components.NovaTopBar
import com.Lia.assistant.ui.theme.LocalNovaColors
import com.Lia.assistant.ui.theme.NovaSpacing
import kotlin.math.roundToInt

@Composable
fun ProfileScreen(
  appState: NovaAppState,
  onBack: () -> Unit,
) {
  val colors = LocalNovaColors.current
  var userNameDraft by remember(appState.userName) { mutableStateOf(appState.userName) }
  var assistantNameDraft by remember(appState.assistantName) { mutableStateOf(appState.assistantName) }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .statusBarsPadding()
      .navigationBarsPadding(),
  ) {
    NovaTopBar(
      title = "Profile",
      subtitle = "Personalize how ${appState.assistantName} greets you",
      onBack = onBack,
    )

    Column(
      modifier = Modifier
        .fillMaxSize()
        .verticalScroll(rememberScrollState())
        .padding(NovaSpacing.lg),
      verticalArrangement = Arrangement.spacedBy(NovaSpacing.lg),
    ) {
      AccessKeySection()

      NovaSectionHeader("Identity")
      NovaGlassCard {
        NovaTextField(
          value = userNameDraft,
          onValueChange = { userNameDraft = it },
          label = "Your name",
          placeholder = "What should ${appState.assistantName} call you?",
        )
        Spacer(Modifier.height(NovaSpacing.md))
        NovaTextField(
          value = assistantNameDraft,
          onValueChange = { assistantNameDraft = it },
          label = "Assistant name",
          placeholder = "Lia",
        )
        Spacer(Modifier.height(NovaSpacing.lg))
        NovaButton(
          text = "Save Names",
          onClick = {
            appState.applyUserName(userNameDraft)
            appState.applyAssistantName(assistantNameDraft)
          },
          style = NovaButtonStyle.PRIMARY,
          modifier = Modifier.fillMaxWidth(),
        )
      }

      NovaSectionHeader("Voice Audio")
      NovaGlassCard {
        Text(
          text = "Playback volume: ${(appState.voiceVolume * 100).roundToInt()}%",
          style = MaterialTheme.typography.titleMedium,
          color = colors.textPrimary,
        )
        Slider(
          value = appState.voiceVolume,
          onValueChange = { appState.applyVoiceVolume(it) },
          valueRange = 0.2f..1.0f,
          colors = SliderDefaults.colors(
            thumbColor = colors.accent,
            activeTrackColor = colors.accent,
            inactiveTrackColor = colors.surfaceBorder,
          ),
        )

        Spacer(Modifier.height(NovaSpacing.md))

        Text(
          text = "Speech pace: ${String.format("%.1fx", appState.speechSpeed)}",
          style = MaterialTheme.typography.titleMedium,
          color = colors.textPrimary,
        )
        Slider(
          value = appState.speechSpeed,
          onValueChange = { appState.applySpeechSpeed(it) },
          valueRange = 0.7f..1.5f,
          colors = SliderDefaults.colors(
            thumbColor = colors.accent,
            activeTrackColor = colors.accent,
            inactiveTrackColor = colors.surfaceBorder,
          ),
        )
      }
    }
  }
}
