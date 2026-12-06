package com.Lia.assistant.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.Lia.assistant.voice.VoiceSessionManager
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.assistantSettingsDataStore: DataStore<Preferences> by
  preferencesDataStore(name = "assistant_settings")

object SettingsFallback {
  fun resolvePersonality(dsValue: String?, prefValue: String?): Personality {
    val chosen = dsValue?.takeIf { it.isNotBlank() } ?: prefValue?.takeIf { it.isNotBlank() }
    return Personality.fromName(chosen)
  }

  fun resolveLanguage(dsValue: String?, prefValue: String?): LanguagePreference {
    val chosen = dsValue?.takeIf { it.isNotBlank() } ?: prefValue?.takeIf { it.isNotBlank() }
    return LanguagePreference.fromName(chosen)
  }

  fun resolveAssistantName(dsValue: String?, prefValue: String?): String {
    val chosen = dsValue?.trim()?.takeIf { it.isNotEmpty() }
      ?: prefValue?.trim()?.takeIf { it.isNotEmpty() }
    return chosen ?: AssistantBrand.NAME
  }

  fun resolveVoiceName(dsValue: String?, prefValue: String?): String {
    val chosen = dsValue?.trim()?.takeIf { it.isNotEmpty() }
      ?: prefValue?.trim()?.takeIf { it.isNotEmpty() }
    return chosen ?: "Aoede"
  }
}

object PersonalityRepository {
  private val KEY_PERSONALITY = stringPreferencesKey("personality")
  private val KEY_LANGUAGE = stringPreferencesKey("language")
  private val KEY_ASSISTANT_NAME = stringPreferencesKey("assistant_name")
  private val KEY_VOICE_NAME = stringPreferencesKey("voice_name")

  fun personalityFlow(ctx: Context): Flow<Personality> {
    val appCtx = ctx.applicationContext
    return appCtx.assistantSettingsDataStore.data.map { prefs ->
      SettingsFallback.resolvePersonality(
        dsValue = prefs[KEY_PERSONALITY],
        prefValue = NovaPreferences.getString(appCtx, NovaPreferences.Keys.PERSONALITY),
      )
    }
  }

  fun languageFlow(ctx: Context): Flow<LanguagePreference> {
    val appCtx = ctx.applicationContext
    return appCtx.assistantSettingsDataStore.data.map { prefs ->
      SettingsFallback.resolveLanguage(
        dsValue = prefs[KEY_LANGUAGE],
        prefValue = NovaPreferences.getString(appCtx, NovaPreferences.Keys.LANGUAGE),
      )
    }
  }

  fun assistantNameFlow(ctx: Context): Flow<String> {
    val appCtx = ctx.applicationContext
    return appCtx.assistantSettingsDataStore.data.map { prefs ->
      SettingsFallback.resolveAssistantName(
        dsValue = prefs[KEY_ASSISTANT_NAME],
        prefValue = NovaPreferences.getString(appCtx, NovaPreferences.Keys.ASSISTANT_NAME),
      )
    }
  }

  fun voiceNameFlow(ctx: Context): Flow<String> {
    val appCtx = ctx.applicationContext
    return appCtx.assistantSettingsDataStore.data.map { prefs ->
      SettingsFallback.resolveVoiceName(
        dsValue = prefs[KEY_VOICE_NAME],
        prefValue = NovaPreferences.getString(appCtx, NovaPreferences.Keys.VOICE_NAME),
      )
    }
  }

  suspend fun getPersonality(ctx: Context): Personality = personalityFlow(ctx).first()

  suspend fun getLanguage(ctx: Context): LanguagePreference = languageFlow(ctx).first()

  suspend fun getAssistantName(ctx: Context): String = assistantNameFlow(ctx).first()

  suspend fun getVoiceName(ctx: Context): String = voiceNameFlow(ctx).first()

  suspend fun setPersonality(ctx: Context, personality: Personality) {
    val appCtx = ctx.applicationContext
    appCtx.assistantSettingsDataStore.edit { it[KEY_PERSONALITY] = personality.name }
    NovaPreferences.putString(appCtx, NovaPreferences.Keys.PERSONALITY, personality.name)
    VoiceSessionManager.refreshInstructions(appCtx)
  }

  suspend fun setLanguage(ctx: Context, language: LanguagePreference) {
    val appCtx = ctx.applicationContext
    appCtx.assistantSettingsDataStore.edit { it[KEY_LANGUAGE] = language.name }
    NovaPreferences.putString(appCtx, NovaPreferences.Keys.LANGUAGE, language.name)
    VoiceSessionManager.refreshInstructions(appCtx)
  }

  suspend fun setAssistantName(ctx: Context, name: String) {
    val appCtx = ctx.applicationContext
    val sanitized = name.trim().ifEmpty { AssistantBrand.NAME }
    appCtx.assistantSettingsDataStore.edit { it[KEY_ASSISTANT_NAME] = sanitized }
    NovaPreferences.putString(appCtx, NovaPreferences.Keys.ASSISTANT_NAME, sanitized)
    VoiceSessionManager.refreshInstructions(appCtx)
  }

  suspend fun setVoiceName(ctx: Context, voiceName: String) {
    val appCtx = ctx.applicationContext
    val sanitized = voiceName.trim().ifEmpty { "Aoede" }
    appCtx.assistantSettingsDataStore.edit { it[KEY_VOICE_NAME] = sanitized }
    NovaPreferences.putString(appCtx, NovaPreferences.Keys.VOICE_NAME, sanitized)
    VoiceSessionManager.refreshInstructions(appCtx)
  }
}
