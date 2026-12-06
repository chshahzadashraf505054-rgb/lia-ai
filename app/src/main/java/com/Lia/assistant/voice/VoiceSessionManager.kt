package com.Lia.assistant.voice

import android.content.Context
import com.Lia.assistant.action.ActionExecutor
import com.Lia.assistant.action.InstalledAppLabelCache
import com.Lia.assistant.data.ApiKeyStore
import com.Lia.assistant.data.AssistantBrand
import com.Lia.assistant.data.LanguagePreference
import com.Lia.assistant.data.NovaPreferences
import com.Lia.assistant.data.Personality
import com.Lia.assistant.data.PersonalityRepository
import com.Lia.assistant.forge.ForgeController
import com.Lia.assistant.license.AccessKeyManager
import com.Lia.assistant.ui.components.NovaOrbState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONObject
import java.util.concurrent.atomic.AtomicLong

object VoiceSessionManager {
  private const val MAX_RECONNECT_ATTEMPTS = 5
  private const val RECONNECT_DELAY_MS = 1200L
  private const val PLAYBACK_SILENCE_WATCHDOG_MS = 300L
  private const val VAD_THRESHOLD = 0.025f

  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private val connectMutex = Mutex()
  private val reconnectMutex = Mutex()
  private val epoch = AtomicLong(0L)

  private val _state = MutableStateFlow(NovaOrbState.IDLE)
  val state: StateFlow<NovaOrbState> = _state.asStateFlow()

  private val _amplitude = MutableStateFlow(0f)
  val amplitude: StateFlow<Float> = _amplitude.asStateFlow()

  private val _muted = MutableStateFlow(false)
  val muted: StateFlow<Boolean> = _muted.asStateFlow()

  private val _statusText = MutableStateFlow("Tap to talk")
  val statusText: StateFlow<String> = _statusText.asStateFlow()

  private val _isActive = MutableStateFlow(false)
  val isActive: StateFlow<Boolean> = _isActive.asStateFlow()

  private val _lastError = MutableStateFlow<String?>(null)
  val lastError: StateFlow<String?> = _lastError.asStateFlow()

  private val _currentPersonality = MutableStateFlow(Personality.DEFAULT)
  val currentPersonality: StateFlow<Personality> = _currentPersonality.asStateFlow()

  private val _currentLanguage = MutableStateFlow(LanguagePreference.DEFAULT)
  val currentLanguage: StateFlow<LanguagePreference> = _currentLanguage.asStateFlow()

  private val _detectedLanguage = MutableStateFlow(DetectedLanguage.UNKNOWN)
  val detectedLanguage: StateFlow<DetectedLanguage> = _detectedLanguage.asStateFlow()

  private val _vadActive = MutableStateFlow(false)
  val vadActive: StateFlow<Boolean> = _vadActive.asStateFlow()

  @Volatile
  private var liveClient: GeminiLiveClient? = null

  @Volatile
  private var audioIO: LiveAudioIO? = null

  @Volatile
  private var micStarted = false

  @Volatile
  private var playbackTurnActive = false

  @Volatile
  private var assistantDisplayName = AssistantBrand.NAME

  private var playbackWatchdogJob: Job? = null
  private var reconnectJob: Job? = null
  private var reconnectAttempts = 0
  private var lastWasSpeaking = false

  fun start(ctx: Context) {
    val appCtx = ctx.applicationContext
    if (_isActive.value) return

    if (!AccessKeyManager.isAllowed(appCtx)) {
      _state.value = NovaOrbState.ERROR
      _lastError.value = AccessKeyManager.blockedReason(appCtx)
      _statusText.value = AccessKeyManager.blockedReason(appCtx)
      _isActive.value = false
      return
    }

    if (!ApiKeyStore.hasKey(appCtx)) {
      _state.value = NovaOrbState.ERROR
      _lastError.value = "Add your Gemini API key in Settings to use Voice Mode."
      _statusText.value = "Gemini API key required"
      _isActive.value = false
      return
    }

    ConversationMemory.shared.clear()
    VoiceLatencyTracker.reset()
    EchoGuard.reset()
    InstalledAppLabelCache.prewarm(appCtx)

    reconnectAttempts = 0
    _lastError.value = null
    _muted.value = false
    _amplitude.value = 0f
    _vadActive.value = false
    _detectedLanguage.value = DetectedLanguage.UNKNOWN
    _isActive.value = true
    _state.value = NovaOrbState.CONNECTING
    _statusText.value = "Connecting..."
    micStarted = false
    playbackTurnActive = false

    val volume = NovaPreferences.getFloat(appCtx, NovaPreferences.Keys.VOICE_VOLUME, 1.0f)
    val io = LiveAudioIO(
      onMicChunk = { bytes ->
        if (_isActive.value && !_muted.value && !EchoGuard.isMicMuted()) {
          liveClient?.sendAudio(bytes)
        }
      },
      onMicAmplitude = { rms ->
        if (!_muted.value && !EchoGuard.isMicMuted()) {
          val speakingNow = rms >= VAD_THRESHOLD
          _vadActive.value = speakingNow
          if (speakingNow) {
            if (!lastWasSpeaking) {
              VoiceLatencyTracker.startNewTurn()
            }
            if (_state.value == NovaOrbState.LISTENING) {
              _amplitude.value = rms
            }
          } else if (lastWasSpeaking) {
            VoiceLatencyTracker.markMicSpeechEnd()
            if (_state.value == NovaOrbState.LISTENING) {
              _amplitude.value = 0f
            }
          }
          lastWasSpeaking = speakingNow
        } else {
          _vadActive.value = false
        }
      },
    ).apply {
      setVolume(volume)
    }
    audioIO = io

    scope.launch {
      connectSession(appCtx, isResuming = false)
    }
  }

  private suspend fun connectSession(ctx: Context, isResuming: Boolean) {
    connectMutex.withLock {
      if (!_isActive.value) return
      val apiKey = ApiKeyStore.getKey(ctx)
      if (apiKey.isBlank()) {
        _state.value = NovaOrbState.ERROR
        _lastError.value = "Add your Gemini API key in Settings to use Voice Mode."
        _statusText.value = "Gemini API key required"
        _isActive.value = false
        return
      }

      val myEpoch = epoch.incrementAndGet()
      liveClient?.disconnect()
      liveClient = null

      val personality = PersonalityRepository.getPersonality(ctx)
      val language = PersonalityRepository.getLanguage(ctx)
      val name = PersonalityRepository.getAssistantName(ctx)
      val uiVoice = PersonalityRepository.getVoiceName(ctx)
      val geminiVoice = mapVoiceName(uiVoice)

      assistantDisplayName = name
      _currentPersonality.value = personality
      _currentLanguage.value = language
      _state.value = NovaOrbState.CONNECTING
      _statusText.value = if (isResuming) "Reconnecting $name..." else "Connecting to $name..."

      val recap = if (isResuming) ConversationMemory.shared.recap() else null
      val instruction = PersonalityPromptBuilder.build(
        personality = personality,
        language = language,
        detectedLanguage = _detectedLanguage.value,
        recap = recap,
        assistantName = name,
      )

      val client = GeminiLiveClient(
        apiKey = apiKey,
        listener = createListener(ctx, myEpoch),
      )
      liveClient = client
      client.connect(systemInstruction = instruction, voiceName = geminiVoice)
    }
  }

  private fun createListener(ctx: Context, myEpoch: Long): GeminiLiveClient.Listener {
    return object : GeminiLiveClient.Listener {
      override fun onSetupComplete() {
        if (epoch.get() != myEpoch || !_isActive.value) return
        reconnectAttempts = 0
        _lastError.value = null
        _state.value = NovaOrbState.LISTENING
        _statusText.value = "$assistantDisplayName is listening..."
        if (!micStarted) {
          micStarted = audioIO?.startCapture() == true
          if (!micStarted) {
            _lastError.value = "Microphone permission or hardware unavailable."
          }
        }
      }

      override fun onAudioChunk(bytes: ByteArray) {
        if (epoch.get() != myEpoch || !_isActive.value) return
        VoiceLatencyTracker.markFirstResponseByte()
        if (!playbackTurnActive) {
          playbackTurnActive = true
          EchoGuard.notifyPlaybackStarted()
          VoiceLatencyTracker.markFirstAudioPlayed()
        }
        val rms = audioIO?.playChunk(bytes) ?: 0f
        _state.value = NovaOrbState.SPEAKING
        _statusText.value = "$assistantDisplayName is speaking..."
        _amplitude.value = rms.coerceIn(0.08f, 1f)
        armPlaybackWatchdog(myEpoch)
      }

      override fun onInputTranscript(text: String) {
        if (epoch.get() != myEpoch || !_isActive.value) return
        ConversationMemory.shared.addTurn(TurnRole.USER, text)
        val detected = LanguageDetector.detect(text)
        if (detected != DetectedLanguage.UNKNOWN) {
          _detectedLanguage.value = detected
        }
      }

      override fun onOutputTranscript(text: String) {
        if (epoch.get() != myEpoch || !_isActive.value) return
        ConversationMemory.shared.addTurn(TurnRole.ASSISTANT, text)
      }

      override fun onToolCall(id: String, name: String, args: JSONObject) {
        if (epoch.get() != myEpoch || !_isActive.value) return
        _state.value = NovaOrbState.THINKING
        _statusText.value = "$assistantDisplayName is acting..."

        if (name == "build_website") {
          val prompt = args.optString("prompt", "").trim()
          val result = ForgeController.start(ctx, prompt)
          val responseJson = JSONObject().apply {
            put("result", if (result is ForgeController.StartOutcome.Started) "forge_started" else result.spokenMessage)
          }
          if (epoch.get() == myEpoch) {
            liveClient?.sendToolResponse(id, name, responseJson)
          }
          return
        }

        scope.launch {
          val result = ActionExecutor.execute(ctx, name, args)
          if (epoch.get() == myEpoch && _isActive.value) {
            liveClient?.sendToolResponse(id, name, result)
          }
        }
      }

      override fun onTurnComplete() {
        if (epoch.get() != myEpoch || !_isActive.value) return
        endPlaybackTurn()
        VoiceLatencyTracker.markTurnComplete()
      }

      override fun onInterrupted() {
        if (epoch.get() != myEpoch || !_isActive.value) return
        audioIO?.flushPlayback()
        endPlaybackTurn()
      }

      override fun onError(message: String) {
        if (epoch.get() != myEpoch || !_isActive.value) return
        endPlaybackTurn()
        scheduleReconnect(ctx, message)
      }

      override fun onClosed() {
        if (epoch.get() != myEpoch || !_isActive.value) return
        endPlaybackTurn()
        scheduleReconnect(ctx, "Connection closed")
      }
    }
  }

  private fun armPlaybackWatchdog(myEpoch: Long) {
    playbackWatchdogJob?.cancel()
    playbackWatchdogJob = scope.launch {
      delay(PLAYBACK_SILENCE_WATCHDOG_MS)
      if (epoch.get() == myEpoch && _isActive.value && playbackTurnActive) {
        endPlaybackTurn()
      }
    }
  }

  private fun endPlaybackTurn() {
    playbackWatchdogJob?.cancel()
    playbackWatchdogJob = null
    if (playbackTurnActive) {
      playbackTurnActive = false
      EchoGuard.notifyPlaybackStopped()
    }
    if (_isActive.value) {
      _state.value = NovaOrbState.LISTENING
      _statusText.value = "$assistantDisplayName is listening..."
      _amplitude.value = 0f
    }
  }

  private fun scheduleReconnect(ctx: Context, reason: String) {
    scope.launch {
      reconnectMutex.withLock {
        if (!_isActive.value) return@withLock
        if (reconnectJob?.isActive == true) return@withLock
        reconnectJob = scope.launch {
          reconnectAttempts += 1
          if (reconnectAttempts > MAX_RECONNECT_ATTEMPTS) {
            _state.value = NovaOrbState.ERROR
            _lastError.value = "Connection lost - tap Stop and reopen Voice Mode"
            _statusText.value = "Connection lost - tap Stop and reopen Voice Mode"
            _isActive.value = false
            cleanupConnections()
            return@launch
          }
          VoiceLatencyTracker.incrementReconnect()
          _state.value = NovaOrbState.CONNECTING
          _statusText.value = "Reconnecting ($reconnectAttempts/$MAX_RECONNECT_ATTEMPTS)..."
          _lastError.value = reason
          delay(RECONNECT_DELAY_MS)
          if (_isActive.value) {
            connectSession(ctx, isResuming = true)
          }
        }
      }
    }
  }

  fun refreshInstructions(ctx: Context) {
    if (!_isActive.value) return
    val appCtx = ctx.applicationContext
    scope.launch {
      if (_isActive.value) {
        connectSession(appCtx, isResuming = true)
      }
    }
  }

  fun toggleMute() {
    val next = !_muted.value
    _muted.value = next
    if (next) {
      _vadActive.value = false
      if (_state.value == NovaOrbState.LISTENING) {
        _amplitude.value = 0f
      }
      _statusText.value = "Microphone muted"
    } else if (_isActive.value) {
      _statusText.value = "$assistantDisplayName is listening..."
    }
  }

  fun stop() {
    epoch.incrementAndGet()
    _isActive.value = false
    reconnectJob?.cancel()
    reconnectJob = null
    playbackWatchdogJob?.cancel()
    playbackWatchdogJob = null
    playbackTurnActive = false
    micStarted = false
    lastWasSpeaking = false
    cleanupConnections()
    EchoGuard.reset()
    ConversationMemory.shared.clear()
    _amplitude.value = 0f
    _vadActive.value = false
    _muted.value = false
    _state.value = NovaOrbState.IDLE
    _statusText.value = "Tap to talk"
  }

  private fun cleanupConnections() {
    try {
      liveClient?.disconnect()
    } catch (_: Throwable) {
    }
    liveClient = null
    try {
      audioIO?.release()
    } catch (_: Throwable) {
    }
    audioIO = null
  }

  fun mapVoiceName(uiVoice: String): String {
    return when (uiVoice.trim().lowercase()) {
      "aoede", "aria", "nova" -> "Aoede"
      "kore", "luna" -> "Kore"
      "puck", "echo" -> "Puck"
      "charon", "sol" -> "Charon"
      "fenrir" -> "Fenrir"
      else -> "Aoede"
    }
  }
}
