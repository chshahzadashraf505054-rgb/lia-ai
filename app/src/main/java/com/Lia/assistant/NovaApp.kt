package com.Lia.assistant

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.Lia.assistant.data.NovaAppState
import com.Lia.assistant.forge.ForgeController
import com.Lia.assistant.ui.components.LiaBottomNavigation
import com.Lia.assistant.ui.components.NovaRoutes
import com.Lia.assistant.ui.fx.rememberDeviceTilt
import com.Lia.assistant.ui.navigation.FlavorRoutes
import com.Lia.assistant.ui.screens.about.AboutScreen
import com.Lia.assistant.ui.screens.chat.ChatScreen
import com.Lia.assistant.ui.screens.debug.DebugScreen
import com.Lia.assistant.ui.screens.forge.ForgeScreen
import com.Lia.assistant.ui.screens.history.HistoryScreen
import com.Lia.assistant.ui.screens.home.HomeScreen
import com.Lia.assistant.ui.screens.onboarding.OnboardingScreen
import com.Lia.assistant.ui.screens.orbstyle.OrbStyleScreen
import com.Lia.assistant.ui.screens.permissions.PermissionsScreen
import com.Lia.assistant.ui.screens.personality.PersonalityScreen
import com.Lia.assistant.ui.screens.privacy.PrivacyScreen
import com.Lia.assistant.ui.screens.profile.ProfileScreen
import com.Lia.assistant.ui.screens.quickactions.QuickActionsScreen
import com.Lia.assistant.ui.screens.settings.SettingsScreen
import com.Lia.assistant.ui.screens.voice.VoiceScreen
import com.Lia.assistant.ui.theme.LocalBottomBarInset
import com.Lia.assistant.ui.theme.LocalNovaColors
import com.Lia.assistant.ui.theme.LocalNovaReducedMotion
import com.Lia.assistant.ui.theme.NovaMotion
import com.Lia.assistant.ui.theme.nightSky
import com.Lia.assistant.voice.VoiceSessionManager

@Composable
fun NovaApp(appState: NovaAppState) {
  val ctx = LocalContext.current
  val colors = LocalNovaColors.current
  val reducedMotion = LocalNovaReducedMotion.current

  if (!appState.isLoaded) {
    Box(
      modifier = Modifier
        .fillMaxSize()
        .background(colors.background),
    )
    return
  }

  val navController = rememberNavController()
  val navBackStackEntry by navController.currentBackStackEntryAsState()
  val currentRoute = navBackStackEntry?.destination?.route

  val orbState by VoiceSessionManager.state.collectAsStateWithLifecycle()
  val amplitude by VoiceSessionManager.amplitude.collectAsStateWithLifecycle()
  val pendingForgeOpen by ForgeController.pendingOpen.collectAsStateWithLifecycle()
  val tilt by rememberDeviceTilt(enabled = !reducedMotion)

  var pendingChatPrompt by remember { mutableStateOf<String?>(null) }

  LaunchedEffect(pendingForgeOpen) {
    if (pendingForgeOpen) {
      ForgeController.consumePendingOpen()
      navController.navigate(NovaRoutes.FORGE) {
        launchSingleTop = true
      }
    }
  }

  fun navigateTopTab(route: String) {
    navController.navigate(route) {
      popUpTo(navController.graph.findStartDestination().id) {
        saveState = true
      }
      launchSingleTop = true
      restoreState = true
    }
  }

  val showBottomBar = currentRoute in NovaRoutes.BOTTOM_BAR_ROUTES
  val bottomBarInset = if (showBottomBar) 96.dp else 0.dp
  val startDestination = if (appState.hasOnboarded) NovaRoutes.HOME else NovaRoutes.ONBOARDING

  CompositionLocalProvider(LocalBottomBarInset provides bottomBarInset) {
    Box(
      modifier = Modifier
        .fillMaxSize()
        .nightSky(
          ambientState = orbState,
          tiltX = tilt.first,
          tiltY = tilt.second,
        ),
    ) {
      NavHost(
        navController = navController,
        startDestination = startDestination,
        modifier = Modifier.fillMaxSize(),
        enterTransition = {
          if (reducedMotion) fadeIn(tween(0))
          else fadeIn(tween(NovaMotion.medium)) + slideInHorizontally(tween(NovaMotion.medium)) { it / 14 }
        },
        exitTransition = {
          if (reducedMotion) fadeOut(tween(0))
          else fadeOut(tween(NovaMotion.fast))
        },
        popEnterTransition = {
          if (reducedMotion) fadeIn(tween(0))
          else fadeIn(tween(NovaMotion.medium)) + slideInHorizontally(tween(NovaMotion.medium)) { -it / 14 }
        },
        popExitTransition = {
          if (reducedMotion) fadeOut(tween(0))
          else fadeOut(tween(NovaMotion.fast)) + slideOutHorizontally(tween(NovaMotion.fast)) { it / 14 }
        },
      ) {
        composable(NovaRoutes.ONBOARDING) {
          OnboardingScreen(
            appState = appState,
            onComplete = {
              navController.navigate(NovaRoutes.HOME) {
                popUpTo(NovaRoutes.ONBOARDING) { inclusive = true }
                launchSingleTop = true
              }
            },
          )
        }

        composable(NovaRoutes.HOME) {
          HomeScreen(
            appState = appState,
            onOpenVoice = { navController.navigate(NovaRoutes.VOICE) { launchSingleTop = true } },
            onOpenChat = { prompt ->
              pendingChatPrompt = prompt
              navigateTopTab(NovaRoutes.CHAT)
            },
            onOpenQuickActions = {
              navController.navigate(NovaRoutes.QUICK_ACTIONS) { launchSingleTop = true }
            },
            onOpenProfile = {
              navController.navigate(NovaRoutes.PROFILE) { launchSingleTop = true }
            },
            onOpenForge = { prompt ->
              val outcome = ForgeController.start(ctx, prompt)
              if (outcome is ForgeController.StartOutcome.Started) {
                navController.navigate(NovaRoutes.FORGE) { launchSingleTop = true }
              } else {
                pendingChatPrompt = prompt
                navigateTopTab(NovaRoutes.CHAT)
              }
            },
          )
        }

        composable(NovaRoutes.CHAT) {
          val prompt = pendingChatPrompt
          ChatScreen(
            appState = appState,
            initialPrompt = prompt,
            onBack = { navigateTopTab(NovaRoutes.HOME) },
            onOpenForge = {
              navController.navigate(NovaRoutes.FORGE) { launchSingleTop = true }
            },
          )
          LaunchedEffect(prompt) {
            if (prompt != null) {
              pendingChatPrompt = null
            }
          }
        }

        composable(NovaRoutes.HISTORY) {
          HistoryScreen(
            appState = appState,
            onStartChat = { navigateTopTab(NovaRoutes.CHAT) },
          )
        }

        composable(NovaRoutes.SETTINGS) {
          SettingsScreen(
            appState = appState,
            onOpenPersonality = { navController.navigate(NovaRoutes.PERSONALITY) { launchSingleTop = true } },
            onOpenOrbStyle = { navController.navigate(NovaRoutes.ORB_STYLE) { launchSingleTop = true } },
            onOpenProfile = { navController.navigate(NovaRoutes.PROFILE) { launchSingleTop = true } },
            onOpenPermissions = { navController.navigate(NovaRoutes.PERMISSIONS) { launchSingleTop = true } },
            onOpenPrivacy = { navController.navigate(NovaRoutes.PRIVACY) { launchSingleTop = true } },
            onOpenAbout = { navController.navigate(NovaRoutes.ABOUT) { launchSingleTop = true } },
            onOpenDebug = { navController.navigate(NovaRoutes.DEBUG) { launchSingleTop = true } },
            onOpenAccessibilityDisclosure = {
              navController.navigate("accessibility_disclosure") { launchSingleTop = true }
            },
          )
        }

        composable(NovaRoutes.VOICE) {
          VoiceScreen(
            appState = appState,
            onClose = { navController.popBackStack() },
            onOpenSettings = {
              navController.popBackStack()
              navigateTopTab(NovaRoutes.SETTINGS)
            },
          )
        }

        composable(NovaRoutes.QUICK_ACTIONS) {
          QuickActionsScreen(
            appState = appState,
            onBack = { navController.popBackStack() },
            onOpenVoice = { navController.navigate(NovaRoutes.VOICE) { launchSingleTop = true } },
            onOpenChat = { prompt ->
              pendingChatPrompt = prompt
              navigateTopTab(NovaRoutes.CHAT)
            },
            onOpenForge = { navController.navigate(NovaRoutes.FORGE) { launchSingleTop = true } },
          )
        }

        composable(NovaRoutes.PROFILE) {
          ProfileScreen(
            appState = appState,
            onBack = { navController.popBackStack() },
          )
        }

        composable(NovaRoutes.PERSONALITY) {
          PersonalityScreen(
            appState = appState,
            onBack = { navController.popBackStack() },
          )
        }

        composable(NovaRoutes.ORB_STYLE) {
          OrbStyleScreen(
            appState = appState,
            onBack = { navController.popBackStack() },
          )
        }

        composable(NovaRoutes.PRIVACY) {
          PrivacyScreen(
            appState = appState,
            onBack = { navController.popBackStack() },
          )
        }

        composable(NovaRoutes.PERMISSIONS) {
          PermissionsScreen(
            onBack = { navController.popBackStack() },
          )
        }

        composable(NovaRoutes.ABOUT) {
          AboutScreen(
            appState = appState,
            onBack = { navController.popBackStack() },
          )
        }

        composable(NovaRoutes.DEBUG) {
          DebugScreen(
            onBack = { navController.popBackStack() },
          )
        }

        composable(NovaRoutes.FORGE) {
          ForgeScreen(
            onBack = { navController.popBackStack() },
          )
        }

        FlavorRoutes.registerAccessibilityDisclosureRoute(this, navController)
      }

      if (showBottomBar) {
        LiaBottomNavigation(
          currentRoute = currentRoute,
          orbState = orbState,
          orbStyle = appState.orbStyle,
          amplitude = amplitude,
          assistantName = appState.assistantName,
          onNavigate = { route -> navigateTopTab(route) },
          onOpenVoice = { navController.navigate(NovaRoutes.VOICE) { launchSingleTop = true } },
          modifier = Modifier.align(Alignment.BottomCenter),
        )
      }
    }
  }
}
