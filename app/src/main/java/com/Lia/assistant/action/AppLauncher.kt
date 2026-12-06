package com.Lia.assistant.action

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import kotlin.math.abs

object AppLabelMatcher {
  private val TOKEN_SPLIT = Regex("[\\s_\\-./]+")

  fun findPackage(query: String, labelToPackage: Map<String, String>): String? {
    val q = query.trim().lowercase()
    if (q.isEmpty() || labelToPackage.isEmpty()) return null

    labelToPackage[q]?.let { return it }

    val queryWords = q.split(TOKEN_SPLIT).filter { it.isNotBlank() }
    val candidates = labelToPackage.entries.filter { (key, _) ->
      if (key.length < 3) return@filter false
      if (key.startsWith(q) || q.startsWith(key)) return@filter true
      if (queryWords.isEmpty()) return@filter false
      val keyWords = key.split(TOKEN_SPLIT).filter { it.isNotBlank() }
      keyWords.isNotEmpty() && queryWords.all { qw ->
        keyWords.any { kw -> kw.startsWith(qw) }
      }
    }

    if (candidates.isEmpty()) return null

    val best = candidates.minWithOrNull(
      compareBy<Map.Entry<String, String>>(
        { abs(it.key.length - q.length) },
        { it.key.length },
        { it.key },
      ),
    )
    return best?.value
  }
}

object AppLauncher {
  suspend fun findApp(ctx: Context, query: String): String? {
    val map = InstalledAppLabelCache.get(ctx)
    return AppLabelMatcher.findPackage(query, map)
  }

  fun launch(ctx: Context, packageName: String): Boolean {
    val launchIntent = ctx.packageManager.getLaunchIntentForPackage(packageName) ?: return false
    launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    return try {
      ctx.startActivity(launchIntent)
      true
    } catch (_: ActivityNotFoundException) {
      false
    } catch (_: SecurityException) {
      false
    }
  }
}
