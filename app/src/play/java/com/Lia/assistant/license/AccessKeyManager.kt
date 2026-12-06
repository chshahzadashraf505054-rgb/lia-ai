package com.Lia.assistant.license

import android.content.Context
import androidx.compose.runtime.Composable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class LicenseInfo(
  val active: Boolean = true,
  val plan: String = "Google Play",
  val expiresAt: Long? = null,
  val statusText: String = "Active",
  val blocked: Boolean = false,
  val hasRememberedKey: Boolean = false,
)

object AccessKeyManager {
  private val _info = MutableStateFlow(LicenseInfo())
  val info: StateFlow<LicenseInfo> = _info.asStateFlow()

  fun refreshInfo(ctx: Context) = Unit

  fun isAllowed(ctx: Context): Boolean = true

  fun blockedReason(ctx: Context): String = ""

  suspend fun activate(ctx: Context, key: String): Boolean = true

  suspend fun liveCheck(ctx: Context): Boolean = true
}

@Composable
fun AccessKeyBanner(onOpenProfile: () -> Unit) = Unit

@Composable
fun AccessKeySection() = Unit
