package com.Lia.assistant.ui.screens.forge

import android.app.Activity
import android.app.ActivityManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.Lia.assistant.forge.ForgeController
import com.Lia.assistant.forge.ForgePhase
import com.Lia.assistant.ui.components.NovaButton
import com.Lia.assistant.ui.components.NovaButtonStyle
import com.Lia.assistant.ui.components.NovaGlassCard
import com.Lia.assistant.ui.components.NovaTextField
import com.Lia.assistant.ui.components.NovaTopBar
import com.Lia.assistant.ui.theme.LocalNovaColors
import com.Lia.assistant.ui.theme.LocalNovaReducedMotion
import com.Lia.assistant.ui.theme.NovaSpacing

@Composable
fun ForgeScreen(
  onBack: () -> Unit,
) {
  val ctx = LocalContext.current
  val view = LocalView.current
  val colors = LocalNovaColors.current
  val reducedMotion = LocalNovaReducedMotion.current
  val state by ForgeController.state.collectAsStateWithLifecycle()

  val isLowRam = remember(ctx) {
    val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
    am?.isLowRamDevice == true
  }

  var useFallbackScene by remember { mutableStateOf(isLowRam) }
  var sitePainted by remember(state.buildId) { mutableStateOf(false) }
  var revealAnimationDone by remember(state.buildId) { mutableStateOf(false) }
  var promptDraft by remember { mutableStateOf("") }

  BackHandler {
    onBack()
  }

  DisposableEffect(Unit) {
    ForgeController.isForgeScreenVisible = true
    onDispose {
      ForgeController.isForgeScreenVisible = false
      val window = (view.context as? Activity)?.window
      if (window != null) {
        val controller = WindowCompat.getInsetsController(window, view)
        controller.show(WindowInsetsCompat.Type.systemBars())
      }
    }
  }

  // Immersive bars only during BUILDING
  LaunchedEffect(state.phase) {
    val window = (view.context as? Activity)?.window ?: return@LaunchedEffect
    val controller = WindowCompat.getInsetsController(window, view)
    if (state.phase == ForgePhase.BUILDING) {
      controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
      controller.hide(WindowInsetsCompat.Type.systemBars())
    } else {
      controller.show(WindowInsetsCompat.Type.systemBars())
    }
  }

  // If reduced motion or fallback scene, skip 1.45s WebGL reveal transition
  LaunchedEffect(state.buildId, sitePainted, useFallbackScene, reducedMotion) {
    if (sitePainted && (useFallbackScene || reducedMotion)) {
      revealAnimationDone = true
    }
  }

  val showGeneratedSite = state.phase == ForgePhase.DONE && sitePainted && revealAnimationDone

  Box(modifier = Modifier.fillMaxSize()) {
    // 1. Live sandboxed WebView underneath once HTML exists
    if (state.phase == ForgePhase.BUILDING || state.phase == ForgePhase.DONE) {
      GeneratedSiteView(
        state = state,
        onSitePainted = { sitePainted = true },
        modifier = Modifier.fillMaxSize(),
      )
    }

    // 2. Foreground 3D Forge reactor until reveal completes (NOT wrapped in AnimatedVisibility/graphicsLayer)
    if (!showGeneratedSite && state.phase != ForgePhase.IDLE) {
      if (useFallbackScene) {
        ForgeFallbackScene(
          state = state,
          modifier = Modifier.fillMaxSize(),
        )
      } else {
        ForgeWebGlScene(
          state = state,
          triggerReveal = state.phase == ForgePhase.DONE && sitePainted && !reducedMotion,
          onRevealFinished = { revealAnimationDone = true },
          onWebGLFailed = { useFallbackScene = true },
          modifier = Modifier.fillMaxSize(),
        )
      }
    }

    // 3. HUD during BUILDING
    AnimatedVisibility(
      visible = state.phase == ForgePhase.BUILDING,
      enter = fadeIn(),
      exit = fadeOut(),
    ) {
      ForgeHud(
        state = state,
        onCancel = { ForgeController.cancel() },
      )
    }

    // 4. Result Toolbar when site is revealed
    AnimatedVisibility(
      visible = showGeneratedSite,
      enter = fadeIn(),
      exit = fadeOut(),
    ) {
      ResultToolbar(
        state = state,
        onBack = onBack,
      )
    }

    // 5. Failed / Cancelled recovery card
    if (state.phase == ForgePhase.FAILED || state.phase == ForgePhase.CANCELLED) {
      Box(
        modifier = Modifier
          .fillMaxSize()
          .statusBarsPadding()
          .navigationBarsPadding()
          .padding(NovaSpacing.xl),
        contentAlignment = Alignment.Center,
      ) {
        NovaGlassCard(
          borderColor = colors.error.copy(alpha = 0.6f),
          modifier = Modifier.widthIn(max = 460.dp),
        ) {
          Text(
            text = if (state.phase == ForgePhase.CANCELLED) "Build Cancelled" else "Forge Paused",
            style = MaterialTheme.typography.headlineMedium,
            color = colors.textPrimary,
          )
          Spacer(Modifier.height(NovaSpacing.sm))
          Text(
            text = state.error ?: "The website build did not complete.",
            style = MaterialTheme.typography.bodyLarge,
            color = colors.textSecondary,
          )
          Spacer(Modifier.height(NovaSpacing.lg))
          NovaButton(
            text = "Retry Build",
            onClick = { ForgeController.retry(ctx) },
            style = NovaButtonStyle.PRIMARY,
            modifier = Modifier.fillMaxWidth(),
            testTag = "forge_retry_button",
          )
          Spacer(Modifier.height(NovaSpacing.sm))
          NovaButton(
            text = "Back",
            onClick = onBack,
            style = NovaButtonStyle.SECONDARY,
            modifier = Modifier.fillMaxWidth(),
            testTag = "forge_error_back_button",
          )
        }
      }
    }

    // 6. Idle launcher if entered without an active build
    if (state.phase == ForgePhase.IDLE) {
      Column(
        modifier = Modifier
          .fillMaxSize()
          .statusBarsPadding()
          .navigationBarsPadding(),
      ) {
        NovaTopBar(
          title = "Website Forge",
          subtitle = "3D real-time website studio",
          onBack = onBack,
        )
        Column(
          modifier = Modifier
            .fillMaxSize()
            .padding(NovaSpacing.xl),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.Center,
        ) {
          NovaGlassCard(modifier = Modifier.widthIn(max = 520.dp)) {
            Text(
              text = "Describe a website to forge",
              style = MaterialTheme.typography.titleLarge,
              color = colors.textPrimary,
            )
            Spacer(Modifier.height(NovaSpacing.sm))
            Text(
              text = "Lia crafts a complete responsive page with animated typography, 3D motion, and theme cohesion.",
              style = MaterialTheme.typography.bodyMedium,
              color = colors.textSecondary,
              textAlign = TextAlign.Start,
            )
            Spacer(Modifier.height(NovaSpacing.lg))
            NovaTextField(
              value = promptDraft,
              onValueChange = { promptDraft = it },
              placeholder = "e.g., An artisan coffee roastery in Mumbai with warm editorial design",
            )
            Spacer(Modifier.height(NovaSpacing.lg))
            NovaButton(
              text = "Ignite Forge",
              onClick = { ForgeController.start(ctx, promptDraft) },
              enabled = promptDraft.isNotBlank(),
              style = NovaButtonStyle.PRIMARY,
              modifier = Modifier.fillMaxWidth(),
              testTag = "forge_ignite_button",
            )
          }
        }
      }
    }
  }
}
