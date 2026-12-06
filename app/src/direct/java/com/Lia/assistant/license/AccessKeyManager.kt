package com.Lia.assistant.license

import android.annotation.SuppressLint
import android.content.Context
import android.provider.Settings
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Key
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.Lia.assistant.ui.components.NovaButton
import com.Lia.assistant.ui.components.NovaButtonStyle
import com.Lia.assistant.ui.components.NovaGlassCard
import com.Lia.assistant.ui.components.NovaSectionHeader
import com.Lia.assistant.ui.components.NovaTextField
import com.Lia.assistant.ui.theme.LocalNovaColors
import com.Lia.assistant.ui.theme.NovaSpacing
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

data class LicenseInfo(
  val active: Boolean = false,
  val plan: String = "",
  val expiresAt: Long? = null,
  val statusText: String = "Access key required",
  val blocked: Boolean = false,
  val hasRememberedKey: Boolean = false,
)

object AccessKeyManager {
  private const val PREFS_NAME = "lia_access_key"
  private const val KEY_CODE = "key"
  private const val KEY_PLAN = "plan"
  private const val KEY_EXPIRES_AT = "expires_at"
  private const val KEY_ACTIVE = "active"
  private const val KEY_BLOCKED = "blocked"
  private const val KEY_LAST_CHECK = "last_remote_check"
  private const val CONFIG_ASSET = "lia_licensing_config.json"
  private const val LIVE_CHECK_INTERVAL_MS = 3L * 60L * 60L * 1000L

  private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()
  private val http = OkHttpClient.Builder()
    .connectTimeout(12, TimeUnit.SECONDS)
    .readTimeout(15, TimeUnit.SECONDS)
    .build()

  private val _info = MutableStateFlow(LicenseInfo())
  val info: StateFlow<LicenseInfo> = _info.asStateFlow()

  private fun prefs(ctx: Context) =
    ctx.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

  fun refreshInfo(ctx: Context): LicenseInfo {
    val p = prefs(ctx)
    val savedKey = p.getString(KEY_CODE, "").orEmpty().trim()
    val plan = p.getString(KEY_PLAN, "").orEmpty()
    val expRaw = p.getLong(KEY_EXPIRES_AT, -1L)
    val expiresAt = if (expRaw > 0L) expRaw else null
    val blocked = p.getBoolean(KEY_BLOCKED, false)
    val configured = readEndpoint(ctx) != null

    val eval = AccessKeyRules.evaluate(
      input = LicenseRuleInput(
        plan = plan,
        expiresAtMs = expiresAt,
        blocked = blocked,
        hasKey = savedKey.isNotEmpty(),
      ),
      nowMs = System.currentTimeMillis(),
    )

    val statusText = if (!configured && savedKey.isEmpty()) {
      "Licensing not configured"
    } else {
      eval.statusText
    }

    val next = LicenseInfo(
      active = eval.active && p.getBoolean(KEY_ACTIVE, eval.active),
      plan = plan,
      expiresAt = expiresAt,
      statusText = statusText,
      blocked = eval.blocked,
      hasRememberedKey = savedKey.isNotEmpty(),
    )
    _info.value = next
    return next
  }

  fun isAllowed(ctx: Context): Boolean = refreshInfo(ctx).active

  fun blockedReason(ctx: Context): String {
    val current = refreshInfo(ctx)
    return when {
      current.blocked -> "Your access key has been blocked. Contact support or enter a new key in Profile."
      !current.hasRememberedKey -> "Enter a valid Direct Edition access key in Profile before using voice or screen tools."
      !current.active -> "Your access key is inactive (${current.statusText}). Update it in Profile."
      else -> ""
    }
  }

  suspend fun activate(ctx: Context, rawKey: String): Boolean = withContext(Dispatchers.IO) {
    val appCtx = ctx.applicationContext
    val key = rawKey.trim()
    if (key.isEmpty()) {
      _info.value = _info.value.copy(statusText = "Enter an access key first")
      return@withContext false
    }
    val endpoint = readEndpoint(appCtx)
    if (endpoint == null) {
      _info.value = refreshInfo(appCtx).copy(statusText = "Licensing not configured")
      return@withContext false
    }

    val payload = JSONObject().apply {
      put("key", key)
      put("device_id", deviceIdHash(appCtx))
      put("action", "activate")
    }
    val req = Request.Builder()
      .url(endpoint)
      .post(payload.toString().toRequestBody(JSON_MEDIA))
      .build()

    try {
      http.newCall(req).execute().use { resp ->
        val body = resp.body?.string().orEmpty()
        if (!resp.isSuccessful) {
          _info.value = refreshInfo(appCtx).copy(statusText = "Activation failed (HTTP ${resp.code})")
          return@withContext false
        }
        val json = JSONObject(body)
        val active = json.optBoolean("active", false)
        val blocked = json.optBoolean("blocked", false)
        val plan = json.optString("plan", "Direct")
        val expiresAt = json.optLong("expires_at", -1L).takeIf { it > 0L }

        prefs(appCtx).edit()
          .putString(KEY_CODE, key)
          .putString(KEY_PLAN, plan)
          .putLong(KEY_EXPIRES_AT, expiresAt ?: -1L)
          .putBoolean(KEY_ACTIVE, active && !blocked)
          .putBoolean(KEY_BLOCKED, blocked)
          .putLong(KEY_LAST_CHECK, System.currentTimeMillis())
          .apply()

        refreshInfo(appCtx)
        active && !blocked
      }
    } catch (_: IOException) {
      _info.value = refreshInfo(appCtx).copy(statusText = "Network error during activation")
      false
    } catch (_: Exception) {
      _info.value = refreshInfo(appCtx).copy(statusText = "Invalid licensing server response")
      false
    }
  }

  suspend fun liveCheck(ctx: Context): Boolean = withContext(Dispatchers.IO) {
    val appCtx = ctx.applicationContext
    val p = prefs(appCtx)
    val savedKey = p.getString(KEY_CODE, "").orEmpty().trim()
    if (savedKey.isEmpty()) {
      refreshInfo(appCtx)
      return@withContext false
    }

    val lastCheck = p.getLong(KEY_LAST_CHECK, 0L)
    val now = System.currentTimeMillis()
    if (now - lastCheck < LIVE_CHECK_INTERVAL_MS) {
      return@withContext refreshInfo(appCtx).active
    }

    val endpoint = readEndpoint(appCtx)
    if (endpoint == null) {
      // Fail open to local rules if backend config is absent
      return@withContext refreshInfo(appCtx).active
    }

    val payload = JSONObject().apply {
      put("key", savedKey)
      put("device_id", deviceIdHash(appCtx))
      put("action", "check")
    }
    val req = Request.Builder()
      .url(endpoint)
      .post(payload.toString().toRequestBody(JSON_MEDIA))
      .build()

    try {
      http.newCall(req).execute().use { resp ->
        if (!resp.isSuccessful) {
          return@withContext refreshInfo(appCtx).active
        }
        val json = JSONObject(resp.body?.string().orEmpty())
        val blocked = json.optBoolean("blocked", false)
        val active = json.optBoolean("active", true) && !blocked
        val plan = json.optString("plan", p.getString(KEY_PLAN, "Direct").orEmpty())
        val expiresAt = json.optLong("expires_at", -1L)

        p.edit()
          .putBoolean(KEY_BLOCKED, blocked)
          .putBoolean(KEY_ACTIVE, active)
          .putString(KEY_PLAN, plan)
          .putLong(KEY_EXPIRES_AT, expiresAt)
          .putLong(KEY_LAST_CHECK, now)
          .apply()

        refreshInfo(appCtx).active
      }
    } catch (_: IOException) {
      // Fail open on network errors
      refreshInfo(appCtx).active
    } catch (_: Exception) {
      refreshInfo(appCtx).active
    }
  }

  private fun readEndpoint(ctx: Context): String? {
    return try {
      ctx.assets.open(CONFIG_ASSET).bufferedReader().use { reader ->
        val json = JSONObject(reader.readText())
        json.optString("endpoint", "").trim().takeIf { it.startsWith("https://") }
      }
    } catch (_: Exception) {
      null
    }
  }

  @SuppressLint("HardwareIds")
  private fun deviceIdHash(ctx: Context): String {
    val raw = Settings.Secure.getString(ctx.contentResolver, Settings.Secure.ANDROID_ID).orEmpty()
    val bytes = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray())
    return bytes.joinToString("") { "%02x".format(it) }.take(32)
  }
}

@Composable
fun AccessKeyBanner(onOpenProfile: () -> Unit) {
  val ctx = LocalContext.current
  val colors = LocalNovaColors.current
  val info by AccessKeyManager.info.collectAsStateWithLifecycle()

  remember(ctx) { AccessKeyManager.refreshInfo(ctx) }
  if (info.active) return

  NovaGlassCard(
    borderColor = if (info.blocked) colors.error else colors.warning,
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = NovaSpacing.lg)
      .clickable(onClick = onOpenProfile),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Icon(
        imageVector = Icons.Default.Key,
        contentDescription = "Access Key",
        tint = if (info.blocked) colors.error else colors.warning,
      )
      Spacer(Modifier.width(NovaSpacing.md))
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = "Direct Edition License",
          style = MaterialTheme.typography.titleMedium,
          color = colors.textPrimary,
        )
        Text(
          text = info.statusText,
          style = MaterialTheme.typography.bodySmall,
          color = if (info.blocked) colors.error else colors.textSecondary,
        )
      }
      Text(
        text = "Activate",
        style = MaterialTheme.typography.labelLarge,
        color = colors.accent,
      )
    }
  }
}

@Composable
fun AccessKeySection() {
  val ctx = LocalContext.current
  val colors = LocalNovaColors.current
  val scope = rememberCoroutineScope()
  val info by AccessKeyManager.info.collectAsStateWithLifecycle()
  var keyInput by remember { mutableStateOf("") }
  var busy by remember { mutableStateOf(false) }

  remember(ctx) { AccessKeyManager.refreshInfo(ctx) }

  Column(verticalArrangement = Arrangement.spacedBy(NovaSpacing.sm)) {
    NovaSectionHeader("Access Key (Direct Edition)")
    NovaGlassCard(
      borderColor = if (info.active) colors.lagoon.copy(alpha = 0.5f) else colors.warning.copy(alpha = 0.6f),
    ) {
      Text(
        text = "Status: ${info.statusText}",
        style = MaterialTheme.typography.titleMedium,
        color = if (info.active) colors.lagoon else if (info.blocked) colors.error else colors.warning,
      )
      Spacer(Modifier.height(NovaSpacing.md))
      NovaTextField(
        value = keyInput,
        onValueChange = { keyInput = it },
        label = "Access Key",
        placeholder = "Enter your access key",
      )
      Spacer(Modifier.height(NovaSpacing.md))
      NovaButton(
        text = if (busy) "Activating..." else "Activate Key",
        onClick = {
          if (!busy) {
            busy = true
            scope.launch {
              AccessKeyManager.activate(ctx, keyInput)
              busy = false
            }
          }
        },
        enabled = !busy && keyInput.isNotBlank(),
        style = NovaButtonStyle.PRIMARY,
        modifier = Modifier.fillMaxWidth(),
      )
    }
  }
}
