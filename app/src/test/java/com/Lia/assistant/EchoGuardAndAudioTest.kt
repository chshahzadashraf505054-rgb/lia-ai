package com.Lia.assistant

import com.Lia.assistant.voice.EchoGuardController
import com.Lia.assistant.voice.PcmRms
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class EchoGuardAndAudioTest {
  @Test
  fun echoGuardWaitsForCounterZeroAndTailThenUnmutes() = runTest {
    val guard = EchoGuardController(scope = this, tailMs = 450L, watchdogMs = 60_000L)
    assertFalse(guard.isMicMuted())

    guard.notifyPlaybackStarted()
    guard.notifyPlaybackStarted()
    assertTrue(guard.isMicMuted())
    assertEquals(2, guard.activeCount())

    guard.notifyPlaybackStopped()
    advanceTimeBy(500L)
    runCurrent()
    assertTrue(guard.isMicMuted()) // 1 playback still active

    guard.notifyPlaybackStopped()
    advanceTimeBy(449L)
    runCurrent()
    assertTrue(guard.isMicMuted()) // still inside 450ms tail

    advanceTimeBy(2L)
    runCurrent()
    assertFalse(guard.isMicMuted())
  }

  @Test
  fun echoGuardWatchdogUnmutesIfStoppedNeverCalled() = runTest {
    val guard = EchoGuardController(scope = this, tailMs = 450L, watchdogMs = 60_000L)
    guard.notifyPlaybackStarted()
    assertTrue(guard.isMicMuted())

    advanceTimeBy(60_001L)
    runCurrent()
    assertFalse(guard.isMicMuted())
    assertEquals(0, guard.activeCount())
  }

  @Test
  fun pcmRmsCalculatesSilenceAndNormalizedSignal() {
    assertEquals(0f, PcmRms.rms(ByteArray(0)), 0.0001f)
    assertEquals(0f, PcmRms.rms(ByteArray(200)), 0.0001f)

    // 16-bit LE constant amplitude 16384 (0x00, 0x40) => ~0.5f RMS
    val buf = ByteArray(100)
    for (i in buf.indices step 2) {
      buf[i] = 0x00
      buf[i + 1] = 0x40
    }
    assertEquals(0.5f, PcmRms.rms(buf), 0.01f)
  }
}
