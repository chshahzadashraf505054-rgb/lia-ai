package com.Lia.assistant.ui.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController

object FlavorRoutes {
  fun registerAccessibilityDisclosureRoute(
    builder: NavGraphBuilder,
    navController: NavHostController,
  ) = Unit

  @Composable
  fun AccessibilitySettingsRows(
    onOpenDisclosure: () -> Unit,
  ) = Unit
}
