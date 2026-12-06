package com.Lia.assistant

import com.Lia.assistant.data.AssistantBrand
import com.Lia.assistant.data.LanguagePreference
import com.Lia.assistant.data.Personality
import com.Lia.assistant.data.SettingsFallback
import org.junit.Assert.assertEquals
import org.junit.Test

class SettingsFallbackTest {
  @Test
  fun personalityUsesDataStoreFirstThenPrefsThenDefault() {
    assertEquals(Personality.DEVELOPER, SettingsFallback.resolvePersonality("DEVELOPER", "FUNNY"))
    assertEquals(Personality.FUNNY, SettingsFallback.resolvePersonality(null, "FUNNY"))
    assertEquals(Personality.FUNNY, SettingsFallback.resolvePersonality("  ", "FUNNY"))
    assertEquals(Personality.DEFAULT, SettingsFallback.resolvePersonality(null, null))
  }

  @Test
  fun languageUsesDataStoreFirstThenPrefsThenDefault() {
    assertEquals(LanguagePreference.HINGLISH, SettingsFallback.resolveLanguage("HINGLISH", "HINDI"))
    assertEquals(LanguagePreference.HINDI, SettingsFallback.resolveLanguage(null, "HINDI"))
    assertEquals(LanguagePreference.DEFAULT, SettingsFallback.resolveLanguage("", ""))
  }

  @Test
  fun assistantNameAndVoiceFallbackCleanly() {
    assertEquals("Noor", SettingsFallback.resolveAssistantName(" Noor ", "Lia"))
    assertEquals("Aria", SettingsFallback.resolveAssistantName("   ", "Aria"))
    assertEquals(AssistantBrand.NAME, SettingsFallback.resolveAssistantName(null, ""))

    assertEquals("Kore", SettingsFallback.resolveVoiceName("Kore", "Puck"))
    assertEquals("Puck", SettingsFallback.resolveVoiceName(null, "Puck"))
    assertEquals("Aoede", SettingsFallback.resolveVoiceName("", null))
  }
}
