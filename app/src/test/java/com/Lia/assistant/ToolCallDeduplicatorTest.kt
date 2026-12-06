package com.Lia.assistant

import com.Lia.assistant.voice.ToolCallDeduplicator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ToolCallDeduplicatorTest {
  @Test
  fun duplicatesAreRejectedAndCapacityIsBounded() {
    val dedup = ToolCallDeduplicator(maxEntries = 3)
    assertTrue(dedup.shouldProcess("c1"))
    assertFalse(dedup.shouldProcess("c1"))
    assertTrue(dedup.shouldProcess("c2"))
    assertTrue(dedup.shouldProcess("c3"))
    assertEquals(3, dedup.size())

    // Evicts oldest ("c1") once maxEntries=3 is reached
    assertTrue(dedup.shouldProcess("c4"))
    assertEquals(3, dedup.size())
    assertTrue(dedup.shouldProcess("c1"))

    // Blank call IDs always allowed
    assertTrue(dedup.shouldProcess("   "))
    dedup.clear()
    assertEquals(0, dedup.size())
  }
}
