package com.Lia.assistant.voice

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class EchoGuardController(
  private val scope: CoroutineScope,
  private val tailMs: Long = ECHO_TAIL_MS,
  private val watchdogMs: Long = WATCHDOG_MS,
) {
  private val lock = Any()
  private var activePlaybacks = 0
  @Volatile
  private var micMuted = false
  private var tailJob: Job? = null
  private var watchdogJob: Job? = null

  fun notifyPlaybackStarted() {
    synchronized(lock) {
      activePlaybacks += 1
      micMuted = true
      tailJob?.cancel()
      tailJob = null
      watchdogJob?.cancel()
      watchdogJob = scope.launch {
        delay(watchdogMs)
        synchronized(lock) {
          activePlaybacks = 0
          micMuted = false
          tailJob?.cancel()
          tailJob = null
          watchdogJob = null
        }
      }
    }
  }

  fun notifyPlaybackStopped() {
    synchronized(lock) {
      if (activePlaybacks > 0) {
        activePlaybacks -= 1
      }
      if (activePlaybacks == 0 && micMuted) {
        tailJob?.cancel()
        tailJob = scope.launch {
          delay(tailMs)
          synchronized(lock) {
            if (activePlaybacks == 0) {
              micMuted = false
              watchdogJob?.cancel()
              watchdogJob = null
            }
          }
        }
      }
    }
  }

  fun isMicMuted(): Boolean = micMuted

  fun activeCount(): Int = synchronized(lock) { activePlaybacks }

  fun reset() {
    synchronized(lock) {
      activePlaybacks = 0
      micMuted = false
      tailJob?.cancel()
      tailJob = null
      watchdogJob?.cancel()
      watchdogJob = null
    }
  }

  companion object {
    const val ECHO_TAIL_MS = 450L
    const val WATCHDOG_MS = 60_000L
  }
}

object EchoGuard {
  private val defaultScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
  private val controller = EchoGuardController(defaultScope)

  fun notifyPlaybackStarted() = controller.notifyPlaybackStarted()

  fun notifyPlaybackStopped() = controller.notifyPlaybackStopped()

  fun isMicMuted(): Boolean = controller.isMicMuted()

  fun reset() = controller.reset()
}
