package com.Lia.assistant.ui.screens.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Public
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.Lia.assistant.R
import com.Lia.assistant.data.NovaAppState
import com.Lia.assistant.license.AccessKeyBanner
import com.Lia.assistant.ui.components.NovaButton
import com.Lia.assistant.ui.components.NovaButtonStyle
import com.Lia.assistant.ui.components.NovaGlassCard
import com.Lia.assistant.ui.components.NovaOrbState
import com.Lia.assistant.ui.fx.LiaOrb3D
import com.Lia.assistant.ui.theme.LocalBottomBarInset
import com.Lia.assistant.ui.theme.LocalNovaColors
import com.Lia.assistant.ui.theme.LocalNovaReducedMotion
import com.Lia.assistant.ui.theme.NovaSpacing
import com.Lia.assistant.ui.theme.NovaVoiceType
import com.Lia.assistant.voice.VoiceSessionManager
import java.util.Calendar

private data class TrySayingPrompt(
  val title: String,
  val phrase: String,
  val actionType: String,
)

@Composable
fun HomeScreen(
  appState: NovaAppState,
  onOpenVoice: () -> Unit,
  onOpenChat: (String?) -> Unit,
  onOpenQuickActions: () -> Unit,
  onOpenProfile: () -> Unit,
  onOpenForge: (String) -> Unit,
) {
  val colors = LocalNovaColors.current
  val reducedMotion = LocalNovaReducedMotion.current
  val bottomInset = LocalBottomBarInset.current
  val orbState by VoiceSessionManager.state.collectAsStateWithLifecycle()
  val amplitude by VoiceSessionManager.amplitude.collectAsStateWithLifecycle()
  val name = appState.assistantName

  val entrance = remember { Animatable(if (reducedMotion) 1f else 0f) }
  LaunchedEffect(Unit) {
    if (!reducedMotion) {
      entrance.animateTo(1f, tween(durationMillis = 520))
    }
  }

  val greeting = remember(appState.userName) {
    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    val salutation = when (hour) {
      in 5..11 -> "Good morning"
      in 12..16 -> "Good afternoon"
      in 17..21 -> "Good evening"
      else -> "Good night"
    }
    if (appState.userName.isNotBlank()) "$salutation, ${appState.userName}" else salutation
  }

  val trySayingItems = remember(name) {
    listOf(
      TrySayingPrompt("Website Forge", "$name, ek cafe ki website banao", "forge"),
      TrySayingPrompt("Open Apps", "YouTube kholo", "voice"),
      TrySayingPrompt("Quick Call", "Mummy ko call karo", "voice"),
      TrySayingPrompt("Hinglish Chat", "Aaj ka mood boost karne ke liye joke sunao", "chat"),
      TrySayingPrompt("Learn Fast", "Quantum computing simple words me samjhao", "chat"),
    )
  }

  val rowState = rememberLazyListState()

  BoxWithConstraints(
    modifier = Modifier
      .fillMaxSize()
      .statusBarsPadding(),
  ) {
    val orbSize = (maxWidth * 0.55f).coerceIn(170.dp, 260.dp)

    Column(
      modifier = Modifier
        .fillMaxSize()
        .verticalScroll(rememberScrollState())
        .padding(bottom = bottomInset + NovaSpacing.xl),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      // Floating glass header: Logo + Quick Actions + Profile
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = NovaSpacing.lg, vertical = NovaSpacing.md),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(NovaSpacing.sm),
        ) {
          Box(
            modifier = Modifier
              .size(48.dp)
              .clip(CircleShape)
              .background(colors.surfaceGlass)
              .border(1.dp, colors.surfaceBorder, CircleShape),
            contentAlignment = Alignment.Center,
          ) {
            Image(
              painter = painterResource(R.drawable.ic_lia_orb_foreground_1796596742809),
              contentDescription = "$name logo",
              contentScale = ContentScale.Crop,
              modifier = Modifier.size(36.dp).clip(CircleShape),
            )
          }
          Column {
            Text(
              text = name,
              style = MaterialTheme.typography.titleMedium,
              color = colors.textPrimary,
            )
            Text(
              text = appState.personality.displayName,
              style = MaterialTheme.typography.labelSmall,
              color = colors.accent,
            )
          }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(NovaSpacing.sm)) {
          IconButton(
            onClick = onOpenQuickActions,
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .clip(CircleShape)
              .background(colors.surfaceGlass)
              .border(1.dp, colors.surfaceBorder, CircleShape)
              .testTag("home_quick_actions_button"),
          ) {
            Icon(
              imageVector = Icons.Default.Bolt,
              contentDescription = "Quick actions",
              tint = colors.accent,
            )
          }
          IconButton(
            onClick = onOpenProfile,
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .clip(CircleShape)
              .background(colors.surfaceGlass)
              .border(1.dp, colors.surfaceBorder, CircleShape)
              .testTag("home_profile_button"),
          ) {
            Icon(
              imageVector = Icons.Default.Person,
              contentDescription = "Profile",
              tint = colors.textPrimary,
            )
          }
        }
      }

      // Direct flavor access key banner (no-op in play)
      AccessKeyBanner(onOpenProfile = onOpenProfile)

      Spacer(Modifier.height(NovaSpacing.md))

      // Time-based serif greeting
      Text(
        text = greeting,
        style = NovaVoiceType.greeting,
        color = colors.textPrimary,
        textAlign = TextAlign.Center,
        modifier = Modifier
          .padding(horizontal = NovaSpacing.xl)
          .graphicsLayer {
            alpha = entrance.value
            translationY = (1f - entrance.value) * 18f
          },
      )

      Spacer(Modifier.height(NovaSpacing.lg))

      // Hero 3D Orb
      Box(
        modifier = Modifier
          .clip(CircleShape)
          .clickable(onClick = onOpenVoice)
          .testTag("home_hero_orb"),
        contentAlignment = Alignment.Center,
      ) {
        LiaOrb3D(
          state = orbState,
          size = orbSize,
          amplitude = amplitude,
          style = appState.orbStyle,
          assistantName = name,
        )
      }

      Spacer(Modifier.height(NovaSpacing.sm))

      Text(
        text = if (orbState == NovaOrbState.IDLE) "Tap me to talk" else "$name is active",
        style = NovaVoiceType.statusItalic,
        color = colors.textSecondary,
      )

      Spacer(Modifier.height(NovaSpacing.xl))

      // Floating Talk + Type pills
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = NovaSpacing.xl),
        horizontalArrangement = Arrangement.spacedBy(NovaSpacing.md, Alignment.CenterHorizontally),
      ) {
        NovaButton(
          text = "Talk",
          icon = Icons.Default.Mic,
          onClick = onOpenVoice,
          style = NovaButtonStyle.PRIMARY,
          testTag = "home_talk_button",
        )
        NovaButton(
          text = "Type",
          icon = Icons.Default.ChatBubbleOutline,
          onClick = { onOpenChat(null) },
          style = NovaButtonStyle.SECONDARY,
          testTag = "home_type_button",
        )
      }

      Spacer(Modifier.height(NovaSpacing.xxl))

      // Try saying row with 3D scroll tilt
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = NovaSpacing.lg),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "Try saying",
          style = MaterialTheme.typography.titleMedium,
          color = colors.textPrimary,
        )
        NovaButton(
          text = "All actions",
          onClick = onOpenQuickActions,
          style = NovaButtonStyle.TEXT,
          testTag = "home_all_actions_button",
        )
      }

      Spacer(Modifier.height(NovaSpacing.sm))

      LazyRow(
        state = rowState,
        contentPadding = PaddingValues(horizontal = NovaSpacing.lg),
        horizontalArrangement = Arrangement.spacedBy(NovaSpacing.md),
      ) {
        itemsIndexed(trySayingItems) { index, item ->
          val tiltDeg by remember(index, reducedMotion) {
            derivedStateOf {
              if (reducedMotion) 0f
              else {
                val itemInfo = rowState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == index }
                if (itemInfo == null) 0f
                else {
                  val center = rowState.layoutInfo.viewportEndOffset / 2f
                  val itemCenter = itemInfo.offset + itemInfo.size / 2f
                  ((itemCenter - center) / center.coerceAtLeast(1f) * -6f).coerceIn(-6f, 6f)
                }
              }
            }
          }

          NovaGlassCard(
            modifier = Modifier
              .width(210.dp)
              .graphicsLayer {
                rotationY = tiltDeg
                cameraDistance = 12f * density
              }
              .clickable {
                when (item.actionType) {
                  "forge" -> onOpenForge(item.phrase)
                  "voice" -> onOpenVoice()
                  else -> onOpenChat(item.phrase)
                }
              },
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(NovaSpacing.sm),
            ) {
              Icon(
                imageVector = if (item.actionType == "forge") Icons.Default.Public else Icons.Default.Mic,
                contentDescription = null,
                tint = colors.accent,
                modifier = Modifier.size(18.dp),
              )
              Text(
                text = item.title,
                style = MaterialTheme.typography.labelLarge,
                color = colors.accent,
              )
            }
            Spacer(Modifier.height(NovaSpacing.sm))
            Text(
              text = "\"${item.phrase}\"",
              style = MaterialTheme.typography.bodyLarge,
              color = colors.textPrimary,
              maxLines = 2,
            )
          }
        }
      }
    }
  }
}
