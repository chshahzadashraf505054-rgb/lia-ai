package com.Lia.assistant.voice

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class VoiceLatencySnapshot(
  val micSpeechEndMs: Long? = null,
  val firstResponseByteMs: Long? = null,
  val firstAudioPlayedMs: Long? = null,
  val turnCompleteMs: Long? = null,
  val ttfbMs: Long? = null,
  val audioStartMs: Long? = null,
  val turnDurationMs: Long? = null,
)

class VoiceLatencyTrackerEngine(
  private val clockMs: () -> Long = { System.nanoTime() / 1_000_000L },
) {
  private val lock = Any()
  private val _snapshot = MutableStateFlow(VoiceLatencySnapshot())
  val snapshot: StateFlow<VoiceLatencySnapshot> = _snapshot.asStateFlow()

  private val _reconnectCount = MutableStateFlow(0)
  val reconnectCount: StateFlow<Int> = _reconnectCount.asStateFlow()

  private var micSpeechEnd: Long? = null
  private var firstResponseByte: Long? = null
  private var firstAudioPlayed: Long? = null
  private var turnComplete: Long? = null

  fun startNewTurn() {
    synchronized(lock) {
      micSpeechEnd = null
      firstResponseByte = null
      firstAudioPlayed = null
      turnComplete = null
      _snapshot.value = VoiceLatencySnapshot()
    }
  }

  fun markMicSpeechEnd() {
    val now = clockMs()
    synchronized(lock) {
      if (micSpeechEnd != null) return
      micSpeechEnd = now
      firstResponseByte = null
      firstAudioPlayed = null
      turnComplete = null
      emitLocked()
    }
  }

  fun markFirstResponseByte() {
    val now = clockMs()
    synchronized(lock) {
      val start = micSpeechEnd ?: return
      if (firstResponseByte != null || turnComplete != null || now < start) return
      firstResponseByte = now
      emitLocked()
    }
  }

  fun markFirstAudioPlayed() {
    val now = clockMs()
    synchronized(lock) {
      val resp = firstResponseByte ?: return
      if (firstAudioPlayed != null || turnComplete != null || now < resp) return
      firstAudioPlayed = now
      emitLocked()
    }
  }

  fun markTurnComplete() {
    val now = clockMs()
    synchronized(lock) {
      val start = micSpeechEnd ?: return
      if (turnComplete != null) return
      val lastMark = firstAudioPlayed ?: firstResponseByte ?: start
      if (now < lastMark) return
      turnComplete = now
      emitLocked()
    }
  }

  fun incrementReconnect() {
    synchronized(lock) {
      _reconnectCount.value = _reconnectCount.value + 1
    }
  }

  fun resetReconnects() {
    synchronized(lock) {
      _reconnectCount.value = 0
    }
  }

  fun reset() {
    synchronized(lock) {
      micSpeechEnd = null
      firstResponseByte = null
      firstAudioPlayed = null
      turnComplete = null
      _snapshot.value = VoiceLatencySnapshot()
      _reconnectCount.value = 0
    }
  }

  private fun emitLocked() {
    val start = micSpeechEnd
    val resp = firstResponseByte
    val audio = firstAudioPlayed
    val done = turnComplete
    _snapshot.value = VoiceLatencySnapshot(
      micSpeechEndMs = start,
      firstResponseByteMs = resp,
      firstAudioPlayedMs = audio,
      turnCompleteMs = done,
      ttfbMs = if (start != null && resp != null) resp - start else null,
      audioStartMs = if (start != null && audio != null) audio - start else null,
      turnDurationMs = if (start != null && done != null) done - start else null,
    )
  }
}

object VoiceLatencyTracker {
  private val engine = VoiceLatencyTrackerEngine()
  val snapshot: StateFlow<VoiceLatencySnapshot> = engine.snapshot
  val reconnectCount: StateFlow<Int> = engine.reconnectCount

  fun startNewTurn() = engine.startNewTurn()
  fun markMicSpeechEnd() = engine.markMicSpeechEnd()
  fun markFirstResponseByte() = engine.markFirstResponseByte()
  fun markFirstAudioPlayed() = engine.markFirstAudioPlayed()
  fun markTurnComplete() = engine.markTurnComplete()
  fun incrementReconnect() = engine.incrementReconnect()
  fun resetReconnects() = engine.resetReconnects()
  fun reset() = engine.reset()
}
