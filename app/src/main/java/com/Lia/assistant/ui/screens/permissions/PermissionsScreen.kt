package com.Lia.assistant.ui.screens.permissions

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.Lia.assistant.ui.components.NovaButton
import com.Lia.assistant.ui.components.NovaButtonStyle
import com.Lia.assistant.ui.components.NovaGlassCard
import com.Lia.assistant.ui.components.NovaTopBar
import com.Lia.assistant.ui.theme.LocalNovaColors
import com.Lia.assistant.ui.theme.LocalNovaReducedMotion
import com.Lia.assistant.ui.theme.NovaSpacing

private data class PermSpec(
  val permission: String,
  val title: String,
  val description: String,
  val requiredForCore: Boolean,
)

@Composable
fun PermissionsScreen(
  onBack: () -> Unit,
) {
  val ctx = LocalContext.current
  val colors = LocalNovaColors.current
  val reducedMotion = LocalNovaReducedMotion.current
  var refreshTick by remember { mutableIntStateOf(0) }

  val specs = remember {
    buildList {
      add(
        PermSpec(
          permission = Manifest.permission.RECORD_AUDIO,
          title = "Microphone",
          description = "Required for real-time Gemini Live voice conversations.",
          requiredForCore = true,
        ),
      )
      add(
        PermSpec(
          permission = Manifest.permission.READ_CONTACTS,
          title = "Contacts",
          description = "Lets you call or message contacts by name.",
          requiredForCore = false,
        ),
      )
      add(
        PermSpec(
          permission = Manifest.permission.CALL_PHONE,
          title = "Phone Calls",
          description = "Places calls directly when you ask (falls back to dialer if off).",
          requiredForCore = false,
        ),
      )
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        add(
          PermSpec(
            permission = Manifest.permission.POST_NOTIFICATIONS,
            title = "Notifications",
            description = "Shows the live voice session control and Website Forge alerts.",
            requiredForCore = false,
          ),
        )
      }
    }
  }

  val launcher = rememberLauncherForActivityResult(
    ActivityResultContracts.RequestPermission(),
  ) {
    refreshTick++
  }

  val lifecycleOwner = LocalLifecycleOwner.current
  DisposableEffect(lifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_RESUME) {
        refreshTick++
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .statusBarsPadding()
      .navigationBarsPadding(),
  ) {
    NovaTopBar(
      title = "Permissions",
      subtitle = "Tap any row to grant or adjust",
      onBack = onBack,
    )

    Column(
      modifier = Modifier
        .fillMaxSize()
        .verticalScroll(rememberScrollState())
        .padding(NovaSpacing.lg),
      verticalArrangement = Arrangement.spacedBy(NovaSpacing.md),
    ) {
      specs.forEach { spec ->
        val granted = remember(refreshTick, spec.permission) {
          ContextCompat.checkSelfPermission(ctx, spec.permission) == PackageManager.PERMISSION_GRANTED
        }

        val pulse = remember { Animatable(1f) }
        LaunchedEffect(granted) {
          if (!reducedMotion) {
            pulse.snapTo(1.35f)
            pulse.animateTo(1f, tween(350))
          }
        }

        val dotColor = when {
          granted -> colors.lagoon
          spec.requiredForCore -> colors.error
          else -> colors.warning
        }

        NovaGlassCard(
          modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 64.dp)
            .clickable {
              if (!granted) {
                launcher.launch(spec.permission)
              } else {
                val intent = Intent(
                  Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                  Uri.parse("package:${ctx.packageName}"),
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                ctx.startActivity(intent)
              }
            },
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Box(
              modifier = Modifier
                .size(12.dp)
                .scale(pulse.value)
                .clip(CircleShape)
                .background(dotColor),
            )
            Spacer(Modifier.width(NovaSpacing.md))
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = spec.title,
                style = MaterialTheme.typography.titleMedium,
                color = colors.textPrimary,
              )
              Spacer(Modifier.height(2.dp))
              Text(
                text = spec.description,
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
              )
            }
            Spacer(Modifier.width(NovaSpacing.sm))
            Text(
              text = if (granted) "Granted" else "Grant",
              style = MaterialTheme.typography.labelLarge,
              color = if (granted) colors.lagoon else colors.accent,
            )
          }
        }
      }

      Spacer(Modifier.height(NovaSpacing.sm))

      NovaButton(
        text = "Open App Settings",
        onClick = {
          val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.parse("package:${ctx.packageName}"),
          ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
          ctx.startActivity(intent)
        },
        style = NovaButtonStyle.SECONDARY,
        modifier = Modifier.fillMaxWidth(),
      )
    }
  }
}
