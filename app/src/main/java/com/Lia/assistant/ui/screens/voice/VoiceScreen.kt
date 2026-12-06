package com.Lia.assistant.ui.screens.voice

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.Lia.assistant.data.ApiKeyStore
import com.Lia.assistant.data.NovaAppState
import com.Lia.assistant.ui.components.NovaButton
import com.Lia.assistant.ui.components.NovaButtonStyle
import com.Lia.assistant.ui.components.NovaOrbState
import com.Lia.assistant.ui.components.NovaVoiceVisualizer
import com.Lia.assistant.ui.fx.LiaOrb3D
import com.Lia.assistant.ui.theme.LocalNovaColors
import com.Lia.assistant.ui.theme.NovaShapes
import com.Lia.assistant.ui.theme.NovaSpacing
import com.Lia.assistant.ui.theme.NovaVoiceType
import com.Lia.assistant.ui.theme.depthSurface
import com.Lia.assistant.voice.VoiceForegroundService
import com.Lia.assistant.voice.VoiceSessionManager

@Composable
fun VoiceScreen(
  appState: NovaAppState,
  onClose: () -> Unit,
  onOpenSettings: () -> Unit,
) {
  val ctx = LocalContext.current
  val colors = LocalNovaColors.current
  val state by VoiceSessionManager.state.collectAsStateWithLifecycle()
  val amplitude by VoiceSessionManager.amplitude.collectAsStateWithLifecycle()
  val muted by VoiceSessionManager.muted.collectAsStateWithLifecycle()
  val statusText by VoiceSessionManager.statusText.collectAsStateWithLifecycle()
  val lastError by VoiceSessionManager.lastError.collectAsStateWithLifecycle()
  val detectedLanguage by VoiceSessionManager.detectedLanguage.collectAsStateWithLifecycle()
  val isActive by VoiceSessionManager.isActive.collectAsStateWithLifecycle()

  var hasMicPerm by remember {
    mutableStateOf(
      ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED,
    )
  }
  val hasApiKey = remember(ctx) { ApiKeyStore.hasKey(ctx) }

  val notifLauncher = rememberLauncherForActivityResult(
    ActivityResultContracts.RequestPermission(),
  ) {
    VoiceForegroundService.start(ctx)
  }

  val micLauncher = rememberLauncherForActivityResult(
    ActivityResultContracts.RequestPermission(),
  ) { granted ->
    hasMicPerm = granted
    if (granted) {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
      ) {
        notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
      } else {
        VoiceForegroundService.start(ctx)
      }
    }
  }

  LaunchedEffect(hasMicPerm, hasApiKey) {
    if (hasApiKey) {
      if (hasMicPerm) {
        if (!isActive) {
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
          ) {
            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
          } else {
            VoiceForegroundService.start(ctx)
          }
        }
      } else {
        micLauncher.launch(Manifest.permission.RECORD_AUDIO)
      }
    }
  }

  // Note: Do NOT stop VoiceForegroundService on dispose so voice continues in background!

  BoxWithConstraints(
    modifier = Modifier
      .fillMaxSize()
      .statusBarsPadding()
      .navigationBarsPadding(),
  ) {
    val orbSize = (maxWidth * 0.70f).coerceIn(220.dp, 310.dp)

    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(horizontal = NovaSpacing.xl, vertical = NovaSpacing.lg),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.SpaceBetween,
    ) {
      // Top metadata pill
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column {
          Text(
            text = appState.assistantName,
            style = MaterialTheme.typography.titleLarge,
            color = colors.textPrimary,
          )
          Text(
            text = "${appState.personality.displayName} • ${detectedLanguage.displayName}",
            style = MaterialTheme.typography.labelMedium,
            color = colors.textSecondary,
          )
        }
        IconButton(
          onClick = onClose,
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(CircleShape)
            .background(colors.surfaceGlass)
            .border(1.dp, colors.surfaceBorder, CircleShape)
            .testTag("voice_top_close"),
        ) {
          Icon(
            imageVector = Icons.Default.Close,
            contentDescription = "Minimize voice mode",
            tint = colors.textPrimary,
          )
        }
      }

      // Center stage orb + visualizer ring + status
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
      ) {
        val displayState = when {
          !hasApiKey || !hasMicPerm -> NovaOrbState.ERROR
          else -> state
        }

        Box(
          modifier = Modifier.size(orbSize + 44.dp),
          contentAlignment = Alignment.Center,
        ) {
          if (displayState == NovaOrbState.SPEAKING) {
            NovaVoiceVisualizer(
              amplitude = amplitude,
              active = true,
              ringMode = true,
              modifier = Modifier.size(orbSize + 40.dp),
            )
          }
          LiaOrb3D(
            state = displayState,
            size = orbSize,
            amplitude = amplitude,
            style = appState.orbStyle,
            assistantName = appState.assistantName,
          )
        }

        Spacer(Modifier.height(NovaSpacing.xl))

        val displayMessage = when {
          !hasApiKey -> "Add your Gemini API key to start talking"
          !hasMicPerm -> "Microphone permission is needed to listen"
          lastError != null && state == NovaOrbState.ERROR -> lastError!!
          else -> statusText
        }

        Text(
          text = displayMessage,
          style = NovaVoiceType.statusItalic,
          color = if (displayState == NovaOrbState.ERROR) colors.error else colors.textPrimary,
          textAlign = TextAlign.Center,
          modifier = Modifier.padding(horizontal = NovaSpacing.lg),
        )

        if (!hasApiKey) {
          Spacer(Modifier.height(NovaSpacing.lg))
          NovaButton(
            text = "Open Settings",
            onClick = onOpenSettings,
            style = NovaButtonStyle.PRIMARY,
            testTag = "voice_open_settings",
          )
        } else if (!hasMicPerm) {
          Spacer(Modifier.height(NovaSpacing.lg))
          NovaButton(
            text = "Grant Microphone",
            onClick = {
              val intent = Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:${ctx.packageName}"),
              ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
              ctx.startActivity(intent)
            },
            style = NovaButtonStyle.PRIMARY,
            testTag = "voice_grant_mic",
          )
        }
      }

      // Frosted bottom control row: Mute, Stop (large red-tinted), Close
      Row(
        modifier = Modifier
          .depthSurface(
            shape = NovaShapes.pill,
            elevation = 12.dp,
            backgroundColor = colors.surfaceGlass,
            borderColor = colors.surfaceBorder,
          )
          .padding(horizontal = NovaSpacing.xl, vertical = NovaSpacing.md),
        horizontalArrangement = Arrangement.spacedBy(NovaSpacing.xl),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        IconButton(
          onClick = { VoiceSessionManager.toggleMute() },
          modifier = Modifier
            .size(52.dp)
            .clip(CircleShape)
            .background(if (muted) colors.accent.copy(alpha = 0.25f) else colors.surfaceRaised)
            .border(1.dp, if (muted) colors.accent else colors.surfaceBorder, CircleShape)
            .testTag("voice_mute_button"),
        ) {
          Icon(
            imageVector = if (muted) Icons.Default.MicOff else Icons.Default.Mic,
            contentDescription = if (muted) "Unmute microphone" else "Mute microphone",
            tint = if (muted) colors.accent else colors.textPrimary,
          )
        }

        IconButton(
          onClick = {
            VoiceForegroundService.stop(ctx)
            onClose()
          },
          modifier = Modifier
            .size(64.dp)
            .clip(CircleShape)
            .background(colors.error.copy(alpha = 0.22f))
            .border(1.5.dp, colors.error, CircleShape)
            .testTag("voice_stop_button"),
        ) {
          Icon(
            imageVector = Icons.Default.Stop,
            contentDescription = "Stop voice session",
            tint = colors.error,
            modifier = Modifier.size(30.dp),
          )
        }

        IconButton(
          onClick = onClose,
          modifier = Modifier
            .size(52.dp)
            .clip(CircleShape)
            .background(colors.surfaceRaised)
            .border(1.dp, colors.surfaceBorder, CircleShape)
            .testTag("voice_close_button"),
        ) {
          Icon(
            imageVector = Icons.Default.Close,
            contentDescription = "Close voice screen",
            tint = colors.textPrimary,
          )
        }
      }
    }
  }
}
