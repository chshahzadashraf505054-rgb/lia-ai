package com.Lia.assistant.ui.screens.privacy

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.Lia.assistant.data.NovaAppState
import com.Lia.assistant.ui.components.NovaGlassCard
import com.Lia.assistant.ui.components.NovaTopBar
import com.Lia.assistant.ui.theme.LocalNovaColors
import com.Lia.assistant.ui.theme.NovaSpacing

@Composable
fun PrivacyScreen(
  appState: NovaAppState,
  onBack: () -> Unit,
) {
  val colors = LocalNovaColors.current

  Column(
    modifier = Modifier
      .fillMaxSize()
      .statusBarsPadding()
      .navigationBarsPadding(),
  ) {
    NovaTopBar(
      title = "Privacy & Data",
      subtitle = "How ${appState.assistantName} handles your data",
      onBack = onBack,
    )

    Column(
      modifier = Modifier
        .fillMaxSize()
        .verticalScroll(rememberScrollState())
        .padding(NovaSpacing.lg),
      verticalArrangement = Arrangement.spacedBy(NovaSpacing.md),
    ) {
      NovaGlassCard {
        Text(
          text = "Your Gemini API Key",
          style = MaterialTheme.typography.titleMedium,
          color = colors.textPrimary,
        )
        Spacer(Modifier.height(NovaSpacing.xs))
        Text(
          text = "Your Gemini API key is stored locally inside private app SharedPreferences on your device. It is sent directly to Google's Gemini endpoints and is never written to logs.",
          style = MaterialTheme.typography.bodyLarge,
          color = colors.textSecondary,
        )
      }

      NovaGlassCard {
        Text(
          text = "Voice & Session Memory",
          style = MaterialTheme.typography.titleMedium,
          color = colors.textPrimary,
        )
        Spacer(Modifier.height(NovaSpacing.xs))
        Text(
          text = "Live voice audio streams directly between your microphone and Gemini Live only while a voice session is active. A 12-turn rolling context stays strictly in RAM during a session and is cleared immediately when you tap Stop.",
          style = MaterialTheme.typography.bodyLarge,
          color = colors.textSecondary,
        )
      }

      NovaGlassCard {
        Text(
          text = "Phone Actions & Messaging",
          style = MaterialTheme.typography.titleMedium,
          color = colors.textPrimary,
        )
        Spacer(Modifier.height(NovaSpacing.xs))
        Text(
          text = "Contact names are queried locally only when you ask to call or message someone. Messages never use silent SMS permissions.",
          style = MaterialTheme.typography.bodyLarge,
          color = colors.textSecondary,
        )
      }
    }
  }
}
