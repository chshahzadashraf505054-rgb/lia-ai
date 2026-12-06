package com.Lia.assistant.ui.screens.forge

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.Lia.assistant.forge.ForgeController
import com.Lia.assistant.forge.ForgeUiState
import com.Lia.assistant.forge.WebsiteFileProvider
import com.Lia.assistant.ui.components.NovaConfirmDialog
import com.Lia.assistant.ui.components.NovaTextInputDialog
import com.Lia.assistant.ui.theme.LocalNovaColors
import com.Lia.assistant.ui.theme.NovaShapes
import com.Lia.assistant.ui.theme.NovaSpacing
import com.Lia.assistant.ui.theme.depthSurface
import kotlinx.coroutines.delay
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ResultToolbar(
  state: ForgeUiState,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val ctx = LocalContext.current
  val colors = LocalNovaColors.current

  var toolbarVisible by remember { mutableStateOf(true) }
  var interactionTick by remember { mutableIntStateOf(0) }
  var showEditDialog by remember { mutableStateOf(false) }
  var showSavedDialog by remember { mutableStateOf(false) }
  var pendingDeleteFile by remember { mutableStateOf<File?>(null) }
  var statusToast by remember { mutableStateOf<String?>(null) }

  val saveLauncher = rememberLauncherForActivityResult(
    ActivityResultContracts.CreateDocument("text/html"),
  ) { uri ->
    val file = state.file
    if (uri != null && file != null && file.exists()) {
      runCatching {
        ctx.contentResolver.openOutputStream(uri)?.use { out ->
          file.inputStream().use { inp -> inp.copyTo(out) }
        }
        statusToast = "Saved HTML file"
      }.onFailure {
        statusToast = "Could not save file"
      }
    }
  }

  // Auto-hide top toolbar after 4 seconds of inactivity
  LaunchedEffect(toolbarVisible, interactionTick) {
    if (toolbarVisible) {
      delay(4000L)
      toolbarVisible = false
    }
  }

  LaunchedEffect(statusToast) {
    if (statusToast != null) {
      delay(2500L)
      statusToast = null
    }
  }

  Box(
    modifier = modifier
      .fillMaxSize()
      .statusBarsPadding()
      .navigationBarsPadding()
      .padding(NovaSpacing.md),
  ) {
    AnimatedVisibility(
      visible = toolbarVisible,
      enter = fadeIn(),
      exit = fadeOut(),
      modifier = Modifier.align(Alignment.TopCenter),
    ) {
      Row(
        modifier = Modifier
          .depthSurface(
            shape = NovaShapes.pill,
            elevation = 14.dp,
            backgroundColor = colors.surfaceGlass,
            borderColor = colors.surfaceBorder,
          )
          .horizontalScroll(rememberScrollState())
          .padding(horizontal = NovaSpacing.sm, vertical = NovaSpacing.xs),
        horizontalArrangement = Arrangement.spacedBy(NovaSpacing.xs),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        ToolbarActionButton(
          icon = Icons.AutoMirrored.Filled.ArrowBack,
          label = "Back",
          onClick = onBack,
          testTag = "forge_toolbar_back",
        )
        ToolbarActionButton(
          icon = Icons.Default.Share,
          label = "Share",
          onClick = {
            interactionTick++
            val file = state.file
            if (file != null && file.exists()) {
              val uri = WebsiteFileProvider.uriFor(ctx, file)
              val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/html"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
              }
              ctx.startActivity(Intent.createChooser(shareIntent, "Share website"))
            }
          },
          testTag = "forge_toolbar_share",
        )
        ToolbarActionButton(
          icon = Icons.Default.Download,
          label = "Save",
          onClick = {
            interactionTick++
            val defaultName = state.file?.name ?: "lia_website.html"
            saveLauncher.launch(defaultName)
          },
          testTag = "forge_toolbar_save",
        )
        ToolbarActionButton(
          icon = Icons.Default.OpenInBrowser,
          label = "Open in browser",
          onClick = {
            interactionTick++
            val file = state.file
            if (file != null && file.exists()) {
              val uri = WebsiteFileProvider.uriFor(ctx, file)
              val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "text/html")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
              }
              runCatching { ctx.startActivity(viewIntent) }
                .onFailure { statusToast = "No browser accepted local HTML" }
            }
          },
          testTag = "forge_toolbar_browser",
        )
        ToolbarActionButton(
          icon = Icons.Default.Edit,
          label = "Edit website",
          onClick = {
            interactionTick++
            showEditDialog = true
          },
          testTag = "forge_toolbar_edit",
        )
        ToolbarActionButton(
          icon = Icons.Default.Refresh,
          label = "Rebuild website",
          onClick = {
            interactionTick++
            val outcome = ForgeController.retry(ctx)
            if (outcome !is ForgeController.StartOutcome.Started) {
              statusToast = outcome.spokenMessage
            }
          },
          testTag = "forge_toolbar_rebuild",
        )
        ToolbarActionButton(
          icon = Icons.Default.FolderOpen,
          label = "My websites",
          onClick = {
            interactionTick++
            showSavedDialog = true
          },
          testTag = "forge_toolbar_saved",
        )
        ToolbarActionButton(
          icon = Icons.Default.Delete,
          label = "Delete website",
          onClick = {
            interactionTick++
            pendingDeleteFile = state.file
          },
          testTag = "forge_toolbar_delete",
        )
      }
    }

    // Status pill if any action produced a message
    if (statusToast != null) {
      Box(
        modifier = Modifier
          .align(Alignment.BottomCenter)
          .padding(bottom = 72.dp)
          .clip(NovaShapes.pill)
          .background(colors.surfaceGlass)
          .border(1.dp, colors.surfaceBorder, NovaShapes.pill)
          .padding(horizontal = NovaSpacing.lg, vertical = NovaSpacing.sm),
      ) {
        Text(
          text = statusToast!!,
          style = MaterialTheme.typography.bodySmall,
          color = colors.textPrimary,
        )
      }
    }

    // Always-visible bottom-right handle to restore auto-hidden toolbar
    IconButton(
      onClick = {
        toolbarVisible = !toolbarVisible
        interactionTick++
      },
      modifier = Modifier
        .align(Alignment.BottomEnd)
        .size(48.dp)
        .clip(CircleShape)
        .background(colors.surfaceGlass)
        .border(1.dp, colors.accent.copy(alpha = 0.55f), CircleShape)
        .testTag("forge_toolbar_toggle"),
    ) {
      Icon(
        imageVector = Icons.Default.Tune,
        contentDescription = "Toggle Forge toolbar",
        tint = colors.accent,
      )
    }
  }

  if (showEditDialog) {
    NovaTextInputDialog(
      title = "Edit Website",
      initialValue = "",
      placeholder = "e.g., Change colors to emerald and add a pricing section",
      confirmLabel = "Apply Edit",
      onConfirm = { change ->
        val outcome = ForgeController.edit(ctx, change)
        if (outcome !is ForgeController.StartOutcome.Started) {
          statusToast = outcome.spokenMessage
        }
      },
      onDismiss = { showEditDialog = false },
    )
  }

  if (showSavedDialog) {
    val files = remember(showSavedDialog, state.buildId) { ForgeController.listSavedWebsites(ctx) }
    val fmt = remember { SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()) }

    AlertDialog(
      onDismissRequest = { showSavedDialog = false },
      containerColor = colors.surface,
      titleContentColor = colors.textPrimary,
      textContentColor = colors.textSecondary,
      title = {
        Text("My Websites", style = MaterialTheme.typography.titleLarge)
      },
      text = {
        if (files.isEmpty()) {
          Text(
            text = "No saved websites yet.",
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textSecondary,
          )
        } else {
          LazyColumn(
            modifier = Modifier
              .fillMaxWidth()
              .heightIn(max = 320.dp),
            verticalArrangement = Arrangement.spacedBy(NovaSpacing.sm),
          ) {
            items(files, key = { it.absolutePath }) { file ->
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .clip(NovaShapes.medium)
                  .background(colors.surfaceRaised)
                  .border(1.dp, colors.surfaceBorder, NovaShapes.medium)
                  .clickable {
                    showSavedDialog = false
                    ForgeController.openSaved(file)
                  }
                  .padding(NovaSpacing.md),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = file.nameWithoutExtension,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text = "${file.length() / 1024} KB • ${fmt.format(Date(file.lastModified()))}",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textTertiary,
                  )
                }
                IconButton(
                  onClick = { pendingDeleteFile = file },
                  modifier = Modifier.minimumInteractiveComponentSize(),
                ) {
                  Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = "Delete saved website",
                    tint = colors.textTertiary,
                  )
                }
              }
            }
          }
        }
      },
      confirmButton = {
        TextButton(onClick = { showSavedDialog = false }) {
          Text("Close", color = colors.accent)
        }
      },
    )
  }

  pendingDeleteFile?.let { fileToDelete ->
    NovaConfirmDialog(
      title = "Delete website?",
      message = "Removes ${fileToDelete.name} permanently from device storage.",
      confirmLabel = "Delete",
      onConfirm = {
        val wasCurrent = state.file?.absolutePath == fileToDelete.absolutePath
        ForgeController.deleteWebsite(fileToDelete)
        if (wasCurrent) {
          onBack()
        }
      },
      onDismiss = { pendingDeleteFile = null },
    )
  }
}

@Composable
private fun ToolbarActionButton(
  icon: ImageVector,
  label: String,
  onClick: () -> Unit,
  testTag: String,
) {
  val colors = LocalNovaColors.current
  IconButton(
    onClick = onClick,
    modifier = Modifier
      .minimumInteractiveComponentSize()
      .testTag(testTag),
  ) {
    Icon(
      imageVector = icon,
      contentDescription = label,
      tint = colors.textPrimary,
    )
  }
}
