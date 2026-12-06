package com.Lia.assistant

import com.Lia.assistant.action.AppLabelMatcher
import com.Lia.assistant.action.ContactCandidate
import com.Lia.assistant.action.ContactMatchRanker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ActionsMatchingTest {
  @Test
  fun appLabelMatcherMatchesExactPrefixAndWords() {
    val apps = mapOf(
      "youtube" to "com.google.android.youtube",
      "youtube music" to "com.google.android.apps.youtube.music",
      "whatsapp" to "com.whatsapp",
      "chrome" to "com.android.chrome",
    )
    assertEquals("com.google.android.youtube", AppLabelMatcher.findPackage("YouTube", apps))
    assertEquals("com.google.android.apps.youtube.music", AppLabelMatcher.findPackage("you mus", apps))
    assertEquals("com.whatsapp", AppLabelMatcher.findPackage("Whats", apps))
    assertEquals("com.android.chrome", AppLabelMatcher.findPackage("chrome", apps))
    assertNull(AppLabelMatcher.findPackage("nonexistent", apps))
  }

  @Test
  fun contactMatchRankerRanksExactBeforePrefixBeforeContains() {
    val candidates = listOf(
      ContactCandidate("My Rahul Work", "+919900000003"),
      ContactCandidate("Rahul Sharma", "+919900000002"),
      ContactCandidate("Rahul", "+919900000001"),
    )
    val best = ContactMatchRanker.rankBest("rahul", candidates)
    assertEquals("Rahul", best?.displayName)

    val prefixBest = ContactMatchRanker.rankBest(
      "rahul",
      listOf(
        ContactCandidate("Uncle Rahul", "2"),
        ContactCandidate("Rahul Verma", "1"),
      ),
    )
    assertEquals("Rahul Verma", prefixBest?.displayName)
  }

  @Test
  fun contactMatchRankerDetectsAndNormalizesPhoneNumbers() {
    assertTrue(ContactMatchRanker.looksLikePhoneNumber("+91 98765 43210"))
    assertFalse(ContactMatchRanker.looksLikePhoneNumber("Rahul"))
    assertFalse(ContactMatchRanker.looksLikePhoneNumber("123"))
    assertEquals("+919876543210", ContactMatchRanker.normalizePhoneDigits("+91 98765-43210"))
  }
}
