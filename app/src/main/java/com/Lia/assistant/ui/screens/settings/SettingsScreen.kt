package com.Lia.assistant.ui.screens.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Contrast
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SlowMotionVideo
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.Lia.assistant.R
import com.Lia.assistant.data.ApiKeyStore
import com.Lia.assistant.data.LanguagePreference
import com.Lia.assistant.data.NovaAppState
import com.Lia.assistant.ui.components.NovaGlassCard
import com.Lia.assistant.ui.components.NovaPickerDialog
import com.Lia.assistant.ui.components.NovaSectionHeader
import com.Lia.assistant.ui.components.NovaSettingsRow
import com.Lia.assistant.ui.components.NovaTextInputDialog
import com.Lia.assistant.ui.components.NovaTopBar
import com.Lia.assistant.ui.components.PickerOption
import com.Lia.assistant.ui.navigation.FlavorRoutes
import com.Lia.assistant.ui.theme.LocalBottomBarInset
import com.Lia.assistant.ui.theme.LocalNovaColors
import com.Lia.assistant.ui.theme.NovaSpacing
import com.Lia.assistant.ui.theme.ThemeMode

private val AVAILABLE_VOICES = listOf(
  PickerOption("Aoede", "Aoede", "Warm, expressive natural voice (Default)"),
  PickerOption("Kore", "Kore", "Bright, clear conversational tone"),
  PickerOption("Puck", "Puck", "Playful, energetic cadence"),
  PickerOption("Charon", "Charon", "Calm, grounded low register"),
  PickerOption("Fenrir", "Fenrir", "Crisp, focused studio tone"),
)

@Composable
fun SettingsScreen(
  appState: NovaAppState,
  onOpenPersonality: () -> Unit,
  onOpenOrbStyle: () -> Unit,
  onOpenProfile: () -> Unit,
  onOpenPermissions: () -> Unit,
  onOpenPrivacy: () -> Unit,
  onOpenAbout: () -> Unit,
  onOpenDebug: () -> Unit,
  onOpenAccessibilityDisclosure: () -> Unit,
) {
  val ctx = LocalContext.current
  val colors = LocalNovaColors.current
  val bottomInset = LocalBottomBarInset.current

  var hasKey by remember { mutableStateOf(ApiKeyStore.hasKey(ctx)) }
  var showKeyDialog by remember { mutableStateOf(false) }
  var showNameDialog by remember { mutableStateOf(false) }
  var showLanguageDialog by remember { mutableStateOf(false) }
  var showVoiceDialog by remember { mutableStateOf(false) }
  var showThemeDialog by remember { mutableStateOf(false) }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .statusBarsPadding()
      .padding(bottom = bottomInset),
  ) {
    NovaTopBar(
      title = "Settings",
      subtitle = "Customize ${appState.assistantName}",
    )

    Column(
      modifier = Modifier
        .fillMaxSize()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = NovaSpacing.lg, vertical = NovaSpacing.sm),
      verticalArrangement = Arrangement.spacedBy(NovaSpacing.md),
    ) {
      // Profile summary card on top
      NovaGlassCard(
        elevation = 4.dp,
        modifier = Modifier
          .fillMaxWidth()
          .clickable(onClick = onOpenProfile),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Box(
            modifier = Modifier
              .size(56.dp)
              .clip(CircleShape)
              .background(colors.accentGlow)
              .border(1.5.dp, colors.accent.copy(alpha = 0.6f), CircleShape),
            contentAlignment = Alignment.Center,
          ) {
            Image(
              painter = painterResource(R.drawable.ic_lia_orb_foreground_1796596742809),
              contentDescription = "${appState.assistantName} avatar",
              contentScale = ContentScale.Crop,
              modifier = Modifier.size(48.dp).clip(CircleShape),
            )
          }
          Spacer(Modifier.width(NovaSpacing.md))
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = appState.userName.ifBlank { "Personalize Profile" },
              style = MaterialTheme.typography.titleLarge,
              color = colors.textPrimary,
            )
            Text(
              text = "${appState.assistantName} • ${appState.personality.displayName}",
              style = MaterialTheme.typography.bodySmall,
              color = colors.textSecondary,
            )
          }
        }
      }

      NovaSectionHeader("Gemini & Assistant")
      NovaGlassCard(elevation = 6.dp) {
        NovaSettingsRow(
          icon = Icons.Default.Key,
          title = "Gemini API Key",
          subtitle = if (hasKey) "Saved locally on this device" else "Required for Voice, Chat & Website Forge",
          value = if (hasKey) "Saved" else "Not set",
          iconTint = if (hasKey) colors.lagoon else colors.warning,
          onClick = { showKeyDialog = true },
          testTag = "settings_api_key_row",
        )
        NovaSettingsRow(
          icon = Icons.Default.Person,
          title = "Assistant Name",
          subtitle = "Rename your companion anytime",
          value = appState.assistantName,
          onClick = { showNameDialog = true },
          testTag = "settings_assistant_name_row",
        )
        NovaSettingsRow(
          icon = Icons.Default.Face,
          title = "Personality",
          subtitle = appState.personality.description,
          value = appState.personality.displayName,
          onClick = onOpenPersonality,
          testTag = "settings_personality_row",
        )
        NovaSettingsRow(
          icon = Icons.Default.Language,
          title = "Language",
          subtitle = appState.language.description,
          value = appState.language.displayName,
          onClick = { showLanguageDialog = true },
          testTag = "settings_language_row",
        )
        NovaSettingsRow(
          icon = Icons.Default.RecordVoiceOver,
          title = "Voice",
          subtitle = "Gemini Live prebuilt voice",
          value = appState.voiceName,
          onClick = { showVoiceDialog = true },
          testTag = "settings_voice_row",
        )
      }

      NovaSectionHeader("Appearance & Motion")
      NovaGlassCard(elevation = 8.dp) {
        NovaSettingsRow(
          icon = Icons.Default.AutoAwesome,
          title = "Orb Style",
          subtitle = appState.orbStyle.description,
          value = appState.orbStyle.displayName,
          onClick = onOpenOrbStyle,
          testTag = "settings_orb_style_row",
        )
        NovaSettingsRow(
          icon = Icons.Default.Contrast,
          title = "Theme",
          subtitle = "Night sky dark, daylight, or follow system",
          value = appState.themeMode.displayName,
          onClick = { showThemeDialog = true },
          testTag = "settings_theme_row",
        )
        NovaSettingsRow(
          icon = Icons.Default.SlowMotionVideo,
          title = "Reduced Motion",
          subtitle = "Disables parallax tilt, shader motion, and animations",
          checked = appState.reducedMotion,
          onCheckedChange = { appState.applyReducedMotion(it) },
          testTag = "settings_reduced_motion_switch",
        )
      }

      NovaSectionHeader("Permissions & System")
      NovaGlassCard(elevation = 10.dp) {
        NovaSettingsRow(
          icon = Icons.Default.Security,
          title = "Permissions",
          subtitle = "Microphone, Contacts, Phone & Notifications",
          onClick = onOpenPermissions,
          testTag = "settings_permissions_row",
        )
        FlavorRoutes.AccessibilitySettingsRows(
          onOpenDisclosure = onOpenAccessibilityDisclosure,
        )
        NovaSettingsRow(
          icon = Icons.Default.Lock,
          title = "Privacy & Data",
          subtitle = "Local storage, memory & safety rules",
          onClick = onOpenPrivacy,
          testTag = "settings_privacy_row",
        )
        NovaSettingsRow(
          icon = Icons.Default.BugReport,
          title = "Voice Pipeline Debugger",
          subtitle = "Live connection, VAD & per-turn latency",
          onClick = onOpenDebug,
          testTag = "settings_debug_row",
        )
        NovaSettingsRow(
          icon = Icons.Default.Info,
          title = "About ${appState.assistantName}",
          subtitle = "Version, licenses & build flavor",
          onClick = onOpenAbout,
          testTag = "settings_about_row",
        )
      }

      Spacer(Modifier.height(NovaSpacing.lg))
    }
  }

  if (showKeyDialog) {
    NovaTextInputDialog(
      title = "Gemini API Key",
      initialValue = ApiKeyStore.getKey(ctx),
      placeholder = "AIza...",
      helperText = "Stored only in private on-device preferences. Never logged or uploaded.",
      isSecret = true,
      onConfirm = { newKey ->
        ApiKeyStore.saveKey(ctx, newKey)
        hasKey = ApiKeyStore.hasKey(ctx)
      },
      onDismiss = { showKeyDialog = false },
    )
  }

  if (showNameDialog) {
    NovaTextInputDialog(
      title = "Assistant Name",
      initialValue = appState.assistantName,
      placeholder = "Lia",
      helperText = "Takes effect immediately across voice, chat, and notifications.",
      onConfirm = { appState.applyAssistantName(it) },
      onDismiss = { showNameDialog = false },
    )
  }

  if (showLanguageDialog) {
    NovaPickerDialog(
      title = "Language Preference",
      options = LanguagePreference.entries.map {
        PickerOption(it, it.displayName, it.description)
      },
      selected = appState.language,
      onSelect = { appState.applyLanguage(it) },
      onDismiss = { showLanguageDialog = false },
    )
  }

  if (showVoiceDialog) {
    NovaPickerDialog(
      title = "Assistant Voice",
      options = AVAILABLE_VOICES,
      selected = appState.voiceName,
      onSelect = { appState.applyVoiceName(it) },
      onDismiss = { showVoiceDialog = false },
    )
  }

  if (showThemeDialog) {
    NovaPickerDialog(
      title = "Theme Mode",
      options = ThemeMode.entries.map { PickerOption(it, it.displayName) },
      selected = appState.themeMode,
      onSelect = { appState.applyThemeMode(it) },
      onDismiss = { showThemeDialog = false },
    )
  }
}
