package com.Lia.assistant.action

import android.content.Context
import android.content.Intent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

object InstalledAppLabelCache {
  private const val TTL_MS = 15 * 60 * 1000L
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private val mutex = Mutex()

  @Volatile
  private var cachedMap: Map<String, String> = emptyMap()

  @Volatile
  private var lastLoadedAtMs: Long = 0L

  fun prewarm(ctx: Context) {
    val appCtx = ctx.applicationContext
    scope.launch {
      get(appCtx)
    }
  }

  suspend fun get(ctx: Context): Map<String, String> {
    val now = System.currentTimeMillis()
    if (cachedMap.isNotEmpty() && now - lastLoadedAtMs < TTL_MS) {
      return cachedMap
    }
    return mutex.withLock {
      val currentNow = System.currentTimeMillis()
      if (cachedMap.isNotEmpty() && currentNow - lastLoadedAtMs < TTL_MS) {
        return@withLock cachedMap
      }
      val pm = ctx.applicationContext.packageManager
      val launcherIntent = Intent(Intent.ACTION_MAIN).apply {
        addCategory(Intent.CATEGORY_LAUNCHER)
      }
      val resolveInfos = try {
        pm.queryIntentActivities(launcherIntent, 0)
      } catch (_: Throwable) {
        emptyList()
      }
      val built = HashMap<String, String>(resolveInfos.size)
      for (info in resolveInfos) {
        val pkg = info.activityInfo?.packageName ?: continue
        val label = info.loadLabel(pm)?.toString()?.trim()?.lowercase() ?: continue
        if (label.isNotEmpty() && !built.containsKey(label)) {
          built[label] = pkg
        }
      }
      cachedMap = built
      lastLoadedAtMs = System.currentTimeMillis()
      built
    }
  }

  fun invalidate() {
    lastLoadedAtMs = 0L
  }
}
