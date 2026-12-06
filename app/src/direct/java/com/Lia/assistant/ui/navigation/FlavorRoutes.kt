package com.Lia.assistant.ui.navigation

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import com.Lia.assistant.action.NovaAccessibilityService
import com.Lia.assistant.ui.components.NovaButton
import com.Lia.assistant.ui.components.NovaButtonStyle
import com.Lia.assistant.ui.components.NovaGlassCard
import com.Lia.assistant.ui.components.NovaSettingsRow
import com.Lia.assistant.ui.components.NovaTopBar
import com.Lia.assistant.ui.theme.LocalNovaColors
import com.Lia.assistant.ui.theme.NovaSpacing

object FlavorRoutes {
  const val ACCESSIBILITY_DISCLOSURE = "accessibility_disclosure"

  fun registerAccessibilityDisclosureRoute(
    builder: NavGraphBuilder,
    navController: NavHostController,
  ) {
    builder.composable(ACCESSIBILITY_DISCLOSURE) {
      AccessibilityDisclosureScreen(onBack = { navController.popBackStack() })
    }
  }

  @Composable
  fun AccessibilitySettingsRows(
    onOpenDisclosure: () -> Unit,
  ) {
    val ctx = LocalContext.current
    val colors = LocalNovaColors.current
    var accessibilityEnabled by remember { mutableStateOf(NovaAccessibilityService.isEnabled(ctx)) }
    var overlayEnabled by remember { mutableStateOf(Settings.canDrawOverlays(ctx)) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
      val observer = LifecycleEventObserver { _, event ->
        if (event == Lifecycle.Event.ON_RESUME) {
          accessibilityEnabled = NovaAccessibilityService.isEnabled(ctx)
          overlayEnabled = Settings.canDrawOverlays(ctx)
        }
      }
      lifecycleOwner.lifecycle.addObserver(observer)
      onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    NovaSettingsRow(
      icon = Icons.Default.AccessibilityNew,
      title = "Screen Control (Accessibility)",
      subtitle = if (accessibilityEnabled) "Enabled for screen reading & actions" else "Tap to review disclosure & enable",
      value = if (accessibilityEnabled) "On" else "Off",
      iconTint = if (accessibilityEnabled) colors.lagoon else colors.accent,
      onClick = onOpenDisclosure,
      testTag = "settings_accessibility_row",
    )

    NovaSettingsRow(
      icon = Icons.Default.Layers,
      title = "Overlay Edge Glow",
      subtitle = if (overlayEnabled) "Shows ambient glow over other apps" else "Grant overlay permission for system glow",
      value = if (overlayEnabled) "On" else "Off",
      iconTint = if (overlayEnabled) colors.lagoon else colors.textSecondary,
      onClick = {
        val intent = Intent(
          Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
          Uri.parse("package:${ctx.packageName}"),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        ctx.startActivity(intent)
      },
      testTag = "settings_overlay_row",
    )
  }
}

@Composable
fun AccessibilityDisclosureScreen(
  onBack: () -> Unit,
) {
  val ctx = LocalContext.current
  val colors = LocalNovaColors.current
  var isEnabled by remember { mutableStateOf(NovaAccessibilityService.isEnabled(ctx)) }

  val lifecycleOwner = LocalLifecycleOwner.current
  DisposableEffect(lifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_RESUME) {
        isEnabled = NovaAccessibilityService.isEnabled(ctx)
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .statusBarsPadding(),
  ) {
    NovaTopBar(
      title = "Screen Control Disclosure",
      subtitle = "Direct edition Accessibility capability",
      onBack = onBack,
    )

    Column(
      modifier = Modifier
        .fillMaxSize()
        .verticalScroll(rememberScrollState())
        .padding(NovaSpacing.lg),
      verticalArrangement = Arrangement.spacedBy(NovaSpacing.lg),
    ) {
      NovaGlassCard {
        Text(
          text = "How AccessibilityService is used",
          style = MaterialTheme.typography.titleMedium,
          color = colors.textPrimary,
        )
        Spacer(Modifier.height(NovaSpacing.sm))
        Text(
          text = "When enabled by you in Android Settings, the Direct edition uses AccessibilityService only when you ask Lia to read visible text on screen, tap a button, enter text, scroll, or assist with social/WhatsApp workflows.\n\n" +
            "• Irreversible actions (such as publishing a post) always pause for your explicit confirmation.\n" +
            "• Screen contents are inspected transiently in memory and never stored or sent anywhere except the active tool turn.",
          style = MaterialTheme.typography.bodyLarge,
          color = colors.textSecondary,
        )
      }

      NovaGlassCard {
        Text(
          text = "Current status: ${if (isEnabled) "Enabled" else "Not enabled"}",
          style = MaterialTheme.typography.titleMedium,
          color = if (isEnabled) colors.lagoon else colors.warning,
        )
        Spacer(Modifier.height(NovaSpacing.md))
        NovaButton(
          text = if (isEnabled) "Manage in Android Settings" else "Open Accessibility Settings",
          onClick = {
            ctx.startActivity(
              Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
          },
          style = NovaButtonStyle.PRIMARY,
          modifier = Modifier.fillMaxWidth(),
          testTag = "open_accessibility_settings_button",
        )
      }
    }
  }
}
