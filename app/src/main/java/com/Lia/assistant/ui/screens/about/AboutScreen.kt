package com.Lia.assistant.ui.screens.about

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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.Lia.assistant.BuildConfig
import com.Lia.assistant.data.AssistantBrand
import com.Lia.assistant.data.NovaAppState
import com.Lia.assistant.ui.components.NovaGlassCard
import com.Lia.assistant.ui.components.NovaOrbState
import com.Lia.assistant.ui.components.NovaTopBar
import com.Lia.assistant.ui.fx.LiaOrb3D
import com.Lia.assistant.ui.theme.LocalNovaColors
import com.Lia.assistant.ui.theme.NovaSpacing

@Composable
fun AboutScreen(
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
      title = "About",
      onBack = onBack,
    )

    Column(
      modifier = Modifier
        .fillMaxSize()
        .verticalScroll(rememberScrollState())
        .padding(NovaSpacing.lg),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(NovaSpacing.lg),
    ) {
      LiaOrb3D(
        state = NovaOrbState.IDLE,
        size = 120.dp,
        style = appState.orbStyle,
        assistantName = appState.assistantName,
      )

      Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
          text = AssistantBrand.FULL_NAME,
          style = MaterialTheme.typography.displayMedium,
          color = colors.textPrimary,
        )
        Text(
          text = AssistantBrand.TAGLINE,
          style = MaterialTheme.typography.bodyLarge,
          color = colors.textSecondary,
          textAlign = TextAlign.Center,
        )
      }

      NovaGlassCard(modifier = Modifier.fillMaxWidth()) {
        Text(
          text = "Build Information",
          style = MaterialTheme.typography.titleMedium,
          color = colors.textPrimary,
        )
        Spacer(Modifier.height(NovaSpacing.sm))
        Text(
          text = "Version ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})\nEdition: ${BuildConfig.FLAVOR.replaceFirstChar { it.uppercase() }}\nDesign: A pearl of light in the night",
          style = MaterialTheme.typography.bodyMedium,
          color = colors.textSecondary,
        )
      }

      NovaGlassCard(modifier = Modifier.fillMaxWidth()) {
        Text(
          text = "Open Font Licenses",
          style = MaterialTheme.typography.titleMedium,
          color = colors.textPrimary,
        )
        Spacer(Modifier.height(NovaSpacing.sm))
        Text(
          text = "Instrument Serif & Manrope are bundled under the SIL Open Font License (OFL 1.1). License texts are shipped in app assets/fonts/.",
          style = MaterialTheme.typography.bodyMedium,
          color = colors.textSecondary,
        )
      }
    }
  }
}
