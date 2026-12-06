package com.Lia.assistant.forge

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.Lia.assistant.MainActivity
import com.Lia.assistant.R
import com.Lia.assistant.data.ApiKeyStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File
import java.util.concurrent.atomic.AtomicLong

object ForgeController {
  const val EXTRA_OPEN_FORGE = "com.Lia.assistant.EXTRA_OPEN_FORGE"
  private const val NOTIF_CHANNEL_ID = "lia_forge_ready"
  private const val NOTIF_ID = 4202
  private const val STATE_EMIT_INTERVAL_MS = 120L

  sealed class StartOutcome(val spokenMessage: String) {
    data object Started : StartOutcome("Opening the Website Forge.")
    data object MissingKey : StartOutcome("Please add your Gemini API key in Settings first.")
    data object Offline : StartOutcome("You appear to be offline. Connect to the internet and try again.")
    data object Busy : StartOutcome("The Forge is already building a website.")
    data object NothingToEdit : StartOutcome("There is no finished website to edit yet.")
  }

  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private val buildCounter = AtomicLong(0L)

  private val _state = MutableStateFlow(ForgeUiState())
  val state: StateFlow<ForgeUiState> = _state.asStateFlow()

  private val _pendingOpen = MutableStateFlow(false)
  val pendingOpen: StateFlow<Boolean> = _pendingOpen.asStateFlow()

  @Volatile
  var isForgeScreenVisible: Boolean = false

  @Volatile
  private var currentPartialHtml: String = ""

  @Volatile
  private var lastCompletedHtml: String = ""

  @Volatile
  private var buildJob: Job? = null

  fun requestOpen() {
    _pendingOpen.value = true
  }

  fun consumePendingOpen() {
    _pendingOpen.value = false
  }

  fun partialHtml(): String = currentPartialHtml

  fun start(ctx: Context, prompt: String): StartOutcome {
    val cleanPrompt = prompt.trim()
    if (cleanPrompt.isEmpty()) {
      return StartOutcome.NothingToEdit
    }
    val appCtx = ctx.applicationContext
    if (!ApiKeyStore.hasKey(appCtx)) {
      return StartOutcome.MissingKey
    }
    if (!isOnline(appCtx)) {
      return StartOutcome.Offline
    }
    if (_state.value.phase == ForgePhase.BUILDING) {
      return StartOutcome.Busy
    }

    requestOpen()
    launchBuild(
      ctx = appCtx,
      displayPrompt = cleanPrompt,
      isEdit = false,
      baseHtml = null,
    )
    return StartOutcome.Started
  }

  fun edit(ctx: Context, change: String): StartOutcome {
    val cleanChange = change.trim()
    if (cleanChange.isEmpty()) return StartOutcome.NothingToEdit
    val appCtx = ctx.applicationContext
    if (!ApiKeyStore.hasKey(appCtx)) return StartOutcome.MissingKey
    if (!isOnline(appCtx)) return StartOutcome.Offline
    if (_state.value.phase == ForgePhase.BUILDING) return StartOutcome.Busy

    val currentFile = _state.value.file
    val existingHtml = lastCompletedHtml.ifBlank {
      if (currentFile != null && currentFile.exists()) {
        try {
          currentFile.readText()
        } catch (_: Exception) {
          ""
        }
      } else {
        ""
      }
    }
    if (existingHtml.isBlank()) {
      return StartOutcome.NothingToEdit
    }

    requestOpen()
    launchBuild(
      ctx = appCtx,
      displayPrompt = cleanChange,
      isEdit = true,
      baseHtml = existingHtml,
    )
    return StartOutcome.Started
  }

  fun retry(ctx: Context): StartOutcome {
    val prev = _state.value
    if (prev.prompt.isBlank()) return StartOutcome.NothingToEdit
    return if (prev.isEdit && lastCompletedHtml.isNotBlank()) {
      edit(ctx, prev.prompt)
    } else {
      start(ctx, prev.prompt)
    }
  }

  fun cancel() {
    buildJob?.cancel()
    buildJob = null
    if (_state.value.phase == ForgePhase.BUILDING) {
      _state.value = _state.value.copy(
        phase = ForgePhase.CANCELLED,
        error = "Build cancelled",
      )
    }
  }

  fun reset() {
    buildJob?.cancel()
    buildJob = null
    currentPartialHtml = ""
    _state.value = ForgeUiState()
  }

  fun openSaved(file: File) {
    if (!file.exists()) return
    val html = try {
      file.readText()
    } catch (_: Exception) {
      return
    }
    currentPartialHtml = html
    lastCompletedHtml = html
    val sections = ForgeHtml.extractSections(html)
    _state.value = ForgeUiState(
      phase = ForgePhase.DONE,
      prompt = file.nameWithoutExtension.replace('_', ' '),
      isEdit = false,
      stage = ForgeStage.FINALIZING,
      progress = 1f,
      metrics = ForgeMetrics(
        chars = html.length,
        sections = sections.size,
        elapsedSec = 0,
        tokensPerSec = 0,
      ),
      sections = sections,
      log = listOf("Loaded saved website"),
      logSeq = 1L,
      buildId = buildCounter.incrementAndGet(),
      file = file,
      error = null,
    )
    requestOpen()
  }

  fun listSavedWebsites(ctx: Context): List<File> {
    val dir = websitesDir(ctx)
    if (!dir.exists()) return emptyList()
    return dir.listFiles { f -> f.isFile && f.extension.equals("html", ignoreCase = true) }
      ?.sortedByDescending { it.lastModified() }
      ?: emptyList()
  }

  fun deleteWebsite(file: File): Boolean {
    val deleted = try {
      file.delete()
    } catch (_: Exception) {
      false
    }
    if (deleted && _state.value.file?.absolutePath == file.absolutePath) {
      lastCompletedHtml = ""
      currentPartialHtml = ""
      _state.value = ForgeUiState()
    }
    return deleted
  }

  private fun launchBuild(
    ctx: Context,
    displayPrompt: String,
    isEdit: Boolean,
    baseHtml: String?,
  ) {
    buildJob?.cancel()
    val buildId = buildCounter.incrementAndGet()
    currentPartialHtml = ""
    val startMs = System.currentTimeMillis()
    val initialLog = listOf(ForgeStage.INITIALIZING.label)

    _state.value = ForgeUiState(
      phase = ForgePhase.BUILDING,
      prompt = displayPrompt,
      isEdit = isEdit,
      stage = ForgeStage.INITIALIZING,
      progress = ForgeStage.INITIALIZING.baseProgress,
      metrics = ForgeMetrics(),
      sections = emptyList(),
      log = initialLog,
      logSeq = 1L,
      buildId = buildId,
      file = _state.value.file,
      error = null,
    )

    buildJob = scope.launch {
      try {
        val apiKey = ApiKeyStore.getKey(ctx)
        var promptText = if (isEdit && baseHtml != null) {
          ForgeSystemPrompt.forEdit(baseHtml, displayPrompt)
        } else {
          ForgeSystemPrompt.forNewSite(displayPrompt)
        }

        val outcome = executeWithRetries(
          apiKey = apiKey,
          initialPromptText = promptText,
          isEdit = isEdit,
          userPrompt = displayPrompt,
          buildId = buildId,
          startMs = startMs,
        )

        when (outcome) {
          is ForgeStreamOutcome.Error -> {
            _state.value = _state.value.copy(
              phase = ForgePhase.FAILED,
              error = outcome.message,
            )
          }
          is ForgeStreamOutcome.Success -> {
            val cleaned = ForgeHtml.stripFences(outcome.html)
            val finalHtml = when {
              cleaned.lowercase().contains("</html>") && ForgeHtml.looksLikeHtml(cleaned) -> {
                ForgeHtml.withSafetyNet(cleaned)
              }
              cleaned.length >= 14_000 && ForgeHtml.looksLikeHtml(cleaned) -> {
                ForgeHtml.withSafetyNet(ForgeHtml.repairTruncated(cleaned))
              }
              else -> null
            }

            if (finalHtml == null) {
              _state.value = _state.value.copy(
                phase = ForgePhase.FAILED,
                error = "Gemini stopped before finishing. Tap Retry to forge again.",
              )
              return@launch
            }

            currentPartialHtml = finalHtml
            lastCompletedHtml = finalHtml
            val savedFile = saveWebsiteFile(ctx, finalHtml)
            val sections = ForgeHtml.extractSections(finalHtml)
            val elapsed = ((System.currentTimeMillis() - startMs) / 1000L).toInt().coerceAtLeast(1)
            val tps = ((finalHtml.length / 4.0) / elapsed).toInt().coerceAtLeast(1)

            _state.value = _state.value.copy(
              phase = ForgePhase.DONE,
              stage = ForgeStage.FINALIZING,
              progress = 1f,
              metrics = ForgeMetrics(
                chars = finalHtml.length,
                sections = sections.size,
                elapsedSec = elapsed,
                tokensPerSec = tps,
              ),
              sections = sections,
              file = savedFile,
              error = null,
            )

            if (!isForgeScreenVisible) {
              postReadyNotification(ctx)
            }
          }
        }
      } catch (_: CancellationException) {
        if (_state.value.buildId == buildId && _state.value.phase == ForgePhase.BUILDING) {
          _state.value = _state.value.copy(phase = ForgePhase.CANCELLED)
        }
      }
    }
  }

  private suspend fun executeWithRetries(
    apiKey: String,
    initialPromptText: String,
    isEdit: Boolean,
    userPrompt: String,
    buildId: Long,
    startMs: Long,
  ): ForgeStreamOutcome {
    var attemptPrompt = initialPromptText
    var overloadedRetried = false
    var originalityRetried = false

    while (true) {
      val logs = _state.value.log.toMutableList()
      var logSeq = _state.value.logSeq
      var lastStage = ForgeStage.INITIALIZING
      var lastSections = emptyList<String>()
      var nextKbMilestone = 10
      var lastEmitMs = 0L

      val outcome = WebsiteForgeClient.streamHtml(apiKey, attemptPrompt) { rawAccumulated ->
        val stripped = ForgeHtml.stripFences(rawAccumulated)
        currentPartialHtml = stripped

        val now = System.currentTimeMillis()
        if (now - lastEmitMs < STATE_EMIT_INTERVAL_MS) return@streamHtml
        lastEmitMs = now

        val detectedStage = ForgeStageDetector.detect(stripped)
        if (detectedStage.index > lastStage.index) {
          lastStage = detectedStage
          logs.add(0, detectedStage.label)
          logSeq++
        }

        val sections = ForgeHtml.extractSections(stripped)
        val newSections = sections.filter { it !in lastSections }
        for (sec in newSections) {
          logs.add(0, "Laying out $sec")
          logSeq++
        }
        if (sections.isNotEmpty()) {
          lastSections = sections
        }

        val kb = stripped.length / 1024
        if (kb >= nextKbMilestone) {
          logs.add(0, "Generated $kb KB")
          logSeq++
          nextKbMilestone += 10
        }

        while (logs.size > 16) {
          logs.removeAt(logs.lastIndex)
        }

        val elapsed = ((now - startMs) / 1000L).toInt().coerceAtLeast(1)
        val tps = ((stripped.length / 4.0) / elapsed).toInt().coerceAtLeast(0)
        val computedProgress = (detectedStage.baseProgress + (stripped.length / 32000f) * 0.12f)
          .coerceIn(0.05f, 0.98f)

        if (_state.value.buildId == buildId && _state.value.phase == ForgePhase.BUILDING) {
          _state.value = _state.value.copy(
            stage = detectedStage,
            progress = computedProgress,
            metrics = ForgeMetrics(
              chars = stripped.length,
              sections = sections.size,
              elapsedSec = elapsed,
              tokensPerSec = tps,
            ),
            sections = sections,
            log = logs.toList(),
            logSeq = logSeq,
          )
        }
      }

      if (outcome is ForgeStreamOutcome.Error) {
        if (outcome.isOverloaded && !overloadedRetried) {
          overloadedRetried = true
          delay(4000L)
          continue
        }
        return outcome
      }

      val success = outcome as ForgeStreamOutcome.Success
      val cleaned = ForgeHtml.stripFences(success.html)
      val incomplete = cleaned.length < 1500 || !cleaned.lowercase().contains("</html>")
      val acceptTruncated = cleaned.length >= 14_000 && ForgeHtml.looksLikeHtml(cleaned)

      if (incomplete && !acceptTruncated && !originalityRetried && !isEdit) {
        originalityRetried = true
        attemptPrompt = ForgeSystemPrompt.forNewSite(
          prompt = userPrompt,
          extraHint = "write completely original markup, copy and code; finish the whole page",
        )
        continue
      }
      return success
    }
  }

  private fun websitesDir(ctx: Context): File =
    File(ctx.filesDir, "Websites").apply { if (!exists()) mkdirs() }

  private fun saveWebsiteFile(ctx: Context, html: String): File {
    val file = File(websitesDir(ctx), "website_${System.currentTimeMillis()}.html")
    file.writeText(html, Charsets.UTF_8)
    return file
  }

  private fun isOnline(ctx: Context): Boolean {
    val cm = ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return true
    val net = cm.activeNetwork ?: return false
    val caps = cm.getNetworkCapabilities(net) ?: return false
    return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
  }

  private fun postReadyNotification(ctx: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
      ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
    ) {
      return
    }
    val nm = ctx.getSystemService(NotificationManager::class.java) ?: return
    val channel = NotificationChannel(
      NOTIF_CHANNEL_ID,
      "Website Forge",
      NotificationManager.IMPORTANCE_DEFAULT,
    )
    nm.createNotificationChannel(channel)

    val intent = Intent(ctx, MainActivity::class.java).apply {
      putExtra(EXTRA_OPEN_FORGE, true)
      addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
    }
    val pending = PendingIntent.getActivity(
      ctx,
      10,
      intent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
    val notif = NotificationCompat.Builder(ctx, NOTIF_CHANNEL_ID)
      .setSmallIcon(R.mipmap.ic_launcher)
      .setContentTitle("Your website is ready")
      .setContentText("Tap to open the finished 3D website in Website Forge")
      .setContentIntent(pending)
      .setAutoCancel(true)
      .build()
    nm.notify(NOTIF_ID, notif)
  }
}
