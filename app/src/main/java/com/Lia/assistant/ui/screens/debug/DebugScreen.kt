package com.Lia.assistant.ui.screens.debug

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.Lia.assistant.ui.components.NovaGlassCard
import com.Lia.assistant.ui.components.NovaSectionHeader
import com.Lia.assistant.ui.components.NovaTopBar
import com.Lia.assistant.ui.theme.LocalNovaColors
import com.Lia.assistant.ui.theme.NovaSpacing
import com.Lia.assistant.voice.EchoGuard
import com.Lia.assistant.voice.VoiceLatencyTracker
import com.Lia.assistant.voice.VoiceSessionManager

@Composable
fun DebugScreen(
  onBack: () -> Unit,
) {
  val colors = LocalNovaColors.current
  val state by VoiceSessionManager.state.collectAsStateWithLifecycle()
  val isActive by VoiceSessionManager.isActive.collectAsStateWithLifecycle()
  val personality by VoiceSessionManager.currentPersonality.collectAsStateWithLifecycle()
  val configuredLang by VoiceSessionManager.currentLanguage.collectAsStateWithLifecycle()
  val detectedLang by VoiceSessionManager.detectedLanguage.collectAsStateWithLifecycle()
  val vadActive by VoiceSessionManager.vadActive.collectAsStateWithLifecycle()
  val muted by VoiceSessionManager.muted.collectAsStateWithLifecycle()
  val amplitude by VoiceSessionManager.amplitude.collectAsStateWithLifecycle()
  val lastError by VoiceSessionManager.lastError.collectAsStateWithLifecycle()
  val latency by VoiceLatencyTracker.snapshot.collectAsStateWithLifecycle()
  val reconnects by VoiceLatencyTracker.reconnectCount.collectAsStateWithLifecycle()

  Column(
    modifier = Modifier
      .fillMaxSize()
      .statusBarsPadding()
      .navigationBarsPadding(),
  ) {
    NovaTopBar(
      title = "Voice Pipeline Debugger",
      subtitle = "Live telemetry & per-turn latency",
      onBack = onBack,
    )

    Column(
      modifier = Modifier
        .fillMaxSize()
        .verticalScroll(rememberScrollState())
        .padding(NovaSpacing.lg),
      verticalArrangement = Arrangement.spacedBy(NovaSpacing.md),
    ) {
      NovaSectionHeader("Session & Pipeline")
      NovaGlassCard {
        DebugMetricRow("Connection State", "${state.name} (active=$isActive)")
        DebugMetricRow("Personality", personality.displayName)
        DebugMetricRow("Configured Language", configuredLang.displayName)
        DebugMetricRow("Detected Language", detectedLang.displayName)
        DebugMetricRow("VAD Active", if (vadActive) "Speaking detected" else "Silent")
        DebugMetricRow("User Mic Muted", if (muted) "Yes" else "No")
        DebugMetricRow("EchoGuard Muted", if (EchoGuard.isMicMuted()) "Yes (450ms tail)" else "No")
        DebugMetricRow("Live Amplitude", String.format("%.3f", amplitude))
        DebugMetricRow("Reconnect Count", reconnects.toString())
        if (!lastError.isNullOrBlank()) {
          Spacer(Modifier.height(NovaSpacing.xs))
          Text(
            text = "Last error: $lastError",
            style = MaterialTheme.typography.bodySmall,
            color = colors.error,
          )
        }
      }

      NovaSectionHeader("Per-Turn Latency")
      NovaGlassCard {
        DebugMetricRow("TTFB (Speech End -> 1st Byte)", formatMs(latency.ttfbMs))
        DebugMetricRow("Audio Start (Speech End -> Play)", formatMs(latency.audioStartMs))
        DebugMetricRow("Turn Duration", formatMs(latency.turnDurationMs))
      }
    }
  }
}

@Composable
private fun DebugMetricRow(label: String, value: String) {
  val colors = LocalNovaColors.current
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .padding(vertical = NovaSpacing.xs),
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.bodyMedium,
      color = colors.textSecondary,
    )
    Text(
      text = value,
      style = MaterialTheme.typography.labelLarge,
      color = colors.textPrimary,
    )
  }
}

private fun formatMs(ms: Long?): String = if (ms == null) "—" else "$ms ms"
