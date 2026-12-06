package com.Lia.assistant.data

import android.content.Context

object ApiKeyStore {
  private const val PREFS_NAME = "nova_prefs"
  private const val KEY_GEMINI_API = "gemini_api_key"

  fun getKey(ctx: Context): String {
    val prefs = ctx.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    return prefs.getString(KEY_GEMINI_API, "")?.trim().orEmpty()
  }

  fun saveKey(ctx: Context, key: String) {
    val prefs = ctx.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    prefs.edit().putString(KEY_GEMINI_API, key.trim()).apply()
  }

  fun hasKey(ctx: Context): Boolean = getKey(ctx).isNotBlank()
}
