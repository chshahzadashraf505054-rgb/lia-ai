package com.Lia.assistant

import com.Lia.assistant.voice.VoiceLatencyTrackerEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VoiceLatencyTrackerTest {
  @Test
  fun tracksInOrderTimestampsAndIgnoresOutOfOrderMarks() {
    var clock = 1000L
    val tracker = VoiceLatencyTrackerEngine { clock }

    // Calling first byte before mic speech end is ignored
    tracker.markFirstResponseByte()
    assertNull(tracker.snapshot.value.ttfbMs)

    tracker.markMicSpeechEnd()
    clock = 1250L
    tracker.markFirstResponseByte()
    clock = 1310L
    tracker.markFirstAudioPlayed()
    clock = 2000L
    tracker.markTurnComplete()

    val snap = tracker.snapshot.value
    assertEquals(250L, snap.ttfbMs)
    assertEquals(310L, snap.audioStartMs)
    assertEquals(1000L, snap.turnDurationMs)

    tracker.incrementReconnect()
    tracker.incrementReconnect()
    assertEquals(2, tracker.reconnectCount.value)
    tracker.reset()
    assertEquals(0, tracker.reconnectCount.value)
    assertNull(tracker.snapshot.value.micSpeechEndMs)
  }
}
