package com.Lia.assistant.ui.screens.history

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.Lia.assistant.data.NovaAppState
import com.Lia.assistant.ui.components.NovaConfirmDialog
import com.Lia.assistant.ui.components.NovaEmptyState
import com.Lia.assistant.ui.components.NovaGlassCard
import com.Lia.assistant.ui.components.NovaTextField
import com.Lia.assistant.ui.components.NovaTopBar
import com.Lia.assistant.ui.theme.LocalBottomBarInset
import com.Lia.assistant.ui.theme.LocalNovaColors
import com.Lia.assistant.ui.theme.LocalNovaReducedMotion
import com.Lia.assistant.ui.theme.NovaSpacing
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HistoryScreen(
  appState: NovaAppState,
  onStartChat: () -> Unit,
) {
  val colors = LocalNovaColors.current
  val reducedMotion = LocalNovaReducedMotion.current
  val bottomInset = LocalBottomBarInset.current
  var query by remember { mutableStateOf("") }
  var showClearConfirm by remember { mutableStateOf(false) }

  val filtered = remember(appState.conversations.toList(), query) {
    val q = query.trim().lowercase()
    if (q.isEmpty()) appState.conversations.toList()
    else appState.conversations.filter {
      it.title.lowercase().contains(q) || it.preview.lowercase().contains(q)
    }
  }

  val listState = rememberLazyListState()
  val formatter = remember { SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()) }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .statusBarsPadding()
      .padding(bottom = bottomInset),
  ) {
    NovaTopBar(
      title = "History",
      subtitle = "${appState.conversations.size} saved sessions",
      trailing = if (appState.conversations.isNotEmpty()) {
        {
          IconButton(
            onClick = { showClearConfirm = true },
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .testTag("history_clear_all"),
          ) {
            Icon(
              imageVector = Icons.Default.DeleteSweep,
              contentDescription = "Clear history",
              tint = colors.textSecondary,
            )
          }
        }
      } else null,
    )

    Box(modifier = Modifier.padding(horizontal = NovaSpacing.lg)) {
      NovaTextField(
        value = query,
        onValueChange = { query = it },
        placeholder = "Search conversations...",
        trailingIcon = {
          Icon(
            imageVector = Icons.Default.Search,
            contentDescription = "Search",
            tint = colors.textTertiary,
          )
        },
        modifier = Modifier.testTag("history_search_field"),
      )
    }

    Spacer(Modifier.height(NovaSpacing.md))

    if (filtered.isEmpty()) {
      Box(
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth(),
        contentAlignment = Alignment.Center,
      ) {
        NovaEmptyState(
          title = "No conversations yet",
          subtitle = "Start a chat or voice session with ${appState.assistantName} and your highlights will appear here.",
          actionLabel = "Start Chatting",
          onAction = onStartChat,
        )
      }
    } else {
      LazyColumn(
        state = listState,
        modifier = Modifier.weight(1f),
        contentPadding = PaddingValues(horizontal = NovaSpacing.lg, vertical = NovaSpacing.sm),
        verticalArrangement = Arrangement.spacedBy(NovaSpacing.md),
      ) {
        itemsIndexed(filtered, key = { _, item -> item.id }) { index, entry ->
          val tiltX by remember(index, reducedMotion) {
            derivedStateOf {
              if (reducedMotion) 0f
              else {
                val info = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == index }
                if (info != null && info.offset < 0) {
                  (info.offset / 28f).coerceIn(-12f, 0f)
                } else {
                  0f
                }
              }
            }
          }

          NovaGlassCard(
            modifier = Modifier
              .fillMaxWidth()
              .graphicsLayer {
                rotationX = tiltX
                cameraDistance = 12f * density
              },
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = entry.title,
                  style = MaterialTheme.typography.titleMedium,
                  color = colors.textPrimary,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(NovaSpacing.xs))
                Text(
                  text = entry.preview,
                  style = MaterialTheme.typography.bodyMedium,
                  color = colors.textSecondary,
                  maxLines = 2,
                  overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(NovaSpacing.xs))
                Text(
                  text = "${entry.mode} • ${formatter.format(Date(entry.timestampMs))}",
                  style = MaterialTheme.typography.labelSmall,
                  color = colors.textTertiary,
                )
              }
              IconButton(
                onClick = { appState.deleteConversation(entry.id) },
                modifier = Modifier.minimumInteractiveComponentSize(),
              ) {
                Icon(
                  imageVector = Icons.Default.Delete,
                  contentDescription = "Delete conversation",
                  tint = colors.textTertiary,
                )
              }
            }
          }
        }
      }
    }
  }

  if (showClearConfirm) {
    NovaConfirmDialog(
      title = "Clear all history?",
      message = "This removes saved conversation summaries from this device.",
      confirmLabel = "Clear",
      onConfirm = { appState.clearConversations() },
      onDismiss = { showClearConfirm = false },
    )
  }
}
