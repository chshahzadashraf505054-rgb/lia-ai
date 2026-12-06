package com.Lia.assistant

import com.Lia.assistant.data.LanguagePreference
import com.Lia.assistant.data.Personality
import com.Lia.assistant.voice.ConversationMemory
import com.Lia.assistant.voice.DetectedLanguage
import com.Lia.assistant.voice.LanguageDetector
import com.Lia.assistant.voice.PersonalityPromptBuilder
import com.Lia.assistant.voice.TurnRole
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PersonalityAndBrainTest {
  @Test
  fun allTenPersonalitiesAndFourLanguagesBuildNonEmptyPromptsWithSafetyAndName() {
    assertEquals(10, Personality.entries.size)
    assertEquals(4, LanguagePreference.entries.size)

    for (personality in Personality.entries) {
      for (language in LanguagePreference.entries) {
        val prompt = PersonalityPromptBuilder.build(
          personality = personality,
          language = language,
          detectedLanguage = DetectedLanguage.HINGLISH,
          recap = null,
          assistantName = "Zara",
        )
        assertTrue(prompt.contains("Zara"))
        assertTrue(prompt.contains(personality.systemInstruction))
        assertTrue(prompt.contains("Safety & boundaries"))
        assertFalse(prompt.contains("do not greet again"))
      }
    }
  }

  @Test
  fun recapIsIncludedOnlyWhenNonBlank() {
    val withRecap = PersonalityPromptBuilder.build(
      personality = Personality.FRIENDLY,
      language = LanguagePreference.AUTO,
      detectedLanguage = DetectedLanguage.ENGLISH,
      recap = "User: hello\nYou: hi!",
      assistantName = "Lia",
    )
    assertTrue(withRecap.contains("do not greet again"))
    assertTrue(withRecap.contains("User: hello"))
  }

  @Test
  fun languageDetectorIdentifiesHindiHinglishEnglishAndBlank() {
    assertEquals(DetectedLanguage.HINDI, LanguageDetector.detect("नमस्ते, आज मौसम कैसा है?"))
    assertEquals(DetectedLanguage.HINGLISH, LanguageDetector.detect("kya haal hai yaar"))
    assertEquals(DetectedLanguage.ENGLISH, LanguageDetector.detect("what's the weather today"))
    assertEquals(DetectedLanguage.UNKNOWN, LanguageDetector.detect("   "))
  }

  @Test
  fun conversationMemoryCapsTurnsAndCharacters() {
    val mem = ConversationMemory(maxTurns = 12, maxRecapChars = 1600)
    assertNull(mem.recap())

    // Same-role adjacent turns merge
    mem.addTurn(TurnRole.USER, "Hello")
    mem.addTurn(TurnRole.USER, "there")
    assertEquals(1, mem.snapshot().size)
    assertEquals("Hello there", mem.snapshot().first().text)

    mem.clear()
    // 14 distinct alternating turns => capped at 12
    for (i in 1..14) {
      val role = if (i % 2 == 1) TurnRole.USER else TurnRole.ASSISTANT
      mem.addTurn(role, "Turn number $i " + "x".repeat(200))
    }
    assertEquals(12, mem.snapshot().size)
    val recap = mem.recap()!!
    assertTrue(recap.length <= 1600)
  }
}
