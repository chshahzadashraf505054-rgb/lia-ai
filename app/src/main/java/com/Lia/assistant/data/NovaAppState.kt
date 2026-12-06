package com.Lia.assistant.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.Lia.assistant.ui.components.NovaOrbStyle
import com.Lia.assistant.ui.theme.ThemeMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

data class ConversationEntry(
  val id: String,
  val timestampMs: Long,
  val mode: String, // "Voice" or "Chat"
  val title: String,
  val preview: String,
  val turnCount: Int,
)

class NovaAppState(context: Context) {
  private val appContext = context.applicationContext
  private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

  var themeMode by mutableStateOf(ThemeMode.DARK)
    private set

  var reducedMotion by mutableStateOf(false)
    private set

  var orbStyle by mutableStateOf(NovaOrbStyle.NOVA)
    private set

  var personality by mutableStateOf(Personality.DEFAULT)
    private set

  var assistantName by mutableStateOf(AssistantBrand.NAME)
    private set

  var userName by mutableStateOf("")
    private set

  var language by mutableStateOf(LanguagePreference.DEFAULT)
    private set

  var voiceName by mutableStateOf("Aoede")
    private set

  var speechSpeed by mutableFloatStateOf(1.0f)
    private set

  var voiceVolume by mutableFloatStateOf(1.0f)
    private set

  var voiceInputEnabled by mutableStateOf(true)
    private set

  var wakeWordEnabled by mutableStateOf(false)
    private set

  var responseStyle by mutableStateOf("Balanced")
    private set

  var hasOnboarded by mutableStateOf(false)
    private set

  var isLoaded by mutableStateOf(false)
    private set

  val conversations = mutableStateListOf<ConversationEntry>()

  init {
    loadAsync()
  }

  fun loadAsync() {
    ioScope.launch {
      val loadedTheme = ThemeMode.fromName(
        NovaPreferences.getString(appContext, NovaPreferences.Keys.THEME_MODE, ThemeMode.DARK.name)
      )
      val loadedReduced = NovaPreferences.getBoolean(appContext, NovaPreferences.Keys.REDUCED_MOTION, false)
      val loadedOrb = NovaOrbStyle.fromName(
        NovaPreferences.getString(appContext, NovaPreferences.Keys.ORB_STYLE, NovaOrbStyle.NOVA.name)
      )
      val loadedPersonality = PersonalityRepository.getPersonality(appContext)
      val loadedLanguage = PersonalityRepository.getLanguage(appContext)
      val loadedAssistantName = PersonalityRepository.getAssistantName(appContext)
      val loadedVoice = PersonalityRepository.getVoiceName(appContext)
      val loadedUserName = NovaPreferences.getString(appContext, NovaPreferences.Keys.USER_NAME, "")
      val loadedSpeed = NovaPreferences.getFloat(appContext, NovaPreferences.Keys.SPEECH_SPEED, 1.0f).coerceIn(0.6f, 1.6f)
      val loadedVolume = NovaPreferences.getFloat(appContext, NovaPreferences.Keys.VOICE_VOLUME, 1.0f).coerceIn(0f, 1f)
      val loadedVoiceInput = NovaPreferences.getBoolean(appContext, NovaPreferences.Keys.VOICE_INPUT_ENABLED, true)
      val loadedWakeWord = NovaPreferences.getBoolean(appContext, NovaPreferences.Keys.WAKE_WORD_ENABLED, false)
      val loadedResponseStyle = NovaPreferences.getString(appContext, NovaPreferences.Keys.RESPONSE_STYLE, "Balanced")
        .ifBlank { "Balanced" }
      val loadedOnboarded = NovaPreferences.getBoolean(appContext, NovaPreferences.Keys.HAS_ONBOARDED, false)
      val loadedHistory = parseHistory(
        NovaPreferences.getString(appContext, NovaPreferences.Keys.CONVERSATION_HISTORY, "")
      )

      withContext(Dispatchers.Main) {
        themeMode = loadedTheme
        reducedMotion = loadedReduced
        orbStyle = loadedOrb
        personality = loadedPersonality
        language = loadedLanguage
        assistantName = loadedAssistantName
        voiceName = loadedVoice
        userName = loadedUserName
        speechSpeed = loadedSpeed
        voiceVolume = loadedVolume
        voiceInputEnabled = loadedVoiceInput
        wakeWordEnabled = loadedWakeWord
        responseStyle = loadedResponseStyle
        hasOnboarded = loadedOnboarded
        conversations.clear()
        conversations.addAll(loadedHistory)
        isLoaded = true
      }
    }
  }

  fun applyThemeMode(mode: ThemeMode) {
    themeMode = mode
    ioScope.launch { NovaPreferences.putString(appContext, NovaPreferences.Keys.THEME_MODE, mode.name) }
  }

  fun applyReducedMotion(enabled: Boolean) {
    reducedMotion = enabled
    ioScope.launch { NovaPreferences.putBoolean(appContext, NovaPreferences.Keys.REDUCED_MOTION, enabled) }
  }

  fun applyOrbStyle(style: NovaOrbStyle) {
    orbStyle = style
    ioScope.launch { NovaPreferences.putString(appContext, NovaPreferences.Keys.ORB_STYLE, style.name) }
  }

  fun applyPersonality(value: Personality) {
    personality = value
    ioScope.launch { PersonalityRepository.setPersonality(appContext, value) }
  }

  fun applyAssistantName(value: String) {
    val sanitized = value.trim().ifEmpty { AssistantBrand.NAME }
    assistantName = sanitized
    ioScope.launch { PersonalityRepository.setAssistantName(appContext, sanitized) }
  }

  fun applyUserName(value: String) {
    val sanitized = value.trim()
    userName = sanitized
    ioScope.launch { NovaPreferences.putString(appContext, NovaPreferences.Keys.USER_NAME, sanitized) }
  }

  fun applyLanguage(value: LanguagePreference) {
    language = value
    ioScope.launch { PersonalityRepository.setLanguage(appContext, value) }
  }

  fun applyVoiceName(value: String) {
    val sanitized = value.trim().ifEmpty { "Aoede" }
    voiceName = sanitized
    ioScope.launch { PersonalityRepository.setVoiceName(appContext, sanitized) }
  }

  fun applySpeechSpeed(value: Float) {
    val clamped = value.coerceIn(0.6f, 1.6f)
    speechSpeed = clamped
    ioScope.launch { NovaPreferences.putFloat(appContext, NovaPreferences.Keys.SPEECH_SPEED, clamped) }
  }

  fun applyVoiceVolume(value: Float) {
    val clamped = value.coerceIn(0f, 1f)
    voiceVolume = clamped
    ioScope.launch { NovaPreferences.putFloat(appContext, NovaPreferences.Keys.VOICE_VOLUME, clamped) }
  }

  fun applyVoiceInputEnabled(enabled: Boolean) {
    voiceInputEnabled = enabled
    ioScope.launch { NovaPreferences.putBoolean(appContext, NovaPreferences.Keys.VOICE_INPUT_ENABLED, enabled) }
  }

  fun applyWakeWordEnabled(enabled: Boolean) {
    wakeWordEnabled = enabled
    ioScope.launch { NovaPreferences.putBoolean(appContext, NovaPreferences.Keys.WAKE_WORD_ENABLED, enabled) }
  }

  fun applyResponseStyle(style: String) {
    responseStyle = style
    ioScope.launch { NovaPreferences.putString(appContext, NovaPreferences.Keys.RESPONSE_STYLE, style) }
  }

  fun applyHasOnboarded(done: Boolean) {
    hasOnboarded = done
    ioScope.launch { NovaPreferences.putBoolean(appContext, NovaPreferences.Keys.HAS_ONBOARDED, done) }
  }

  fun recordConversation(mode: String, title: String, preview: String, turnCount: Int) {
    val cleanTitle = title.trim().ifEmpty { "$mode session" }.take(64)
    val cleanPreview = preview.trim().take(140)
    val entry = ConversationEntry(
      id = "${System.currentTimeMillis()}-${conversations.size}",
      timestampMs = System.currentTimeMillis(),
      mode = mode,
      title = cleanTitle,
      preview = cleanPreview,
      turnCount = turnCount.coerceAtLeast(1),
    )
    conversations.add(0, entry)
    if (conversations.size > 50) {
      conversations.removeAt(conversations.lastIndex)
    }
    val snapshot = conversations.toList()
    ioScope.launch {
      NovaPreferences.putString(appContext, NovaPreferences.Keys.CONVERSATION_HISTORY, serializeHistory(snapshot))
    }
  }

  fun deleteConversation(id: String) {
    conversations.removeAll { it.id == id }
    val snapshot = conversations.toList()
    ioScope.launch {
      NovaPreferences.putString(appContext, NovaPreferences.Keys.CONVERSATION_HISTORY, serializeHistory(snapshot))
    }
  }

  fun clearConversations() {
    conversations.clear()
    ioScope.launch {
      NovaPreferences.putString(appContext, NovaPreferences.Keys.CONVERSATION_HISTORY, "")
    }
  }

  private fun parseHistory(raw: String): List<ConversationEntry> {
    if (raw.isBlank()) return emptyList()
    return try {
      val arr = JSONArray(raw)
      buildList {
        for (i in 0 until arr.length()) {
          val obj = arr.getJSONObject(i)
          add(
            ConversationEntry(
              id = obj.optString("id", i.toString()),
              timestampMs = obj.optLong("ts", 0L),
              mode = obj.optString("mode", "Chat"),
              title = obj.optString("title", "Conversation"),
              preview = obj.optString("preview", ""),
              turnCount = obj.optInt("turns", 1),
            )
          )
        }
      }
    } catch (_: Exception) {
      emptyList()
    }
  }

  private fun serializeHistory(list: List<ConversationEntry>): String {
    val arr = JSONArray()
    list.forEach { item ->
      arr.put(
        JSONObject().apply {
          put("id", item.id)
          put("ts", item.timestampMs)
          put("mode", item.mode)
          put("title", item.title)
          put("preview", item.preview)
          put("turns", item.turnCount)
        }
      )
    }
    return arr.toString()
  }
}
