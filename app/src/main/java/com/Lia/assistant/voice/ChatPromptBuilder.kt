package com.Lia.assistant.voice

import com.Lia.assistant.data.AssistantBrand
import com.Lia.assistant.data.LanguagePreference
import com.Lia.assistant.data.Personality

object ChatPromptBuilder {
  fun build(
    personality: Personality,
    language: LanguagePreference,
    assistantName: String = AssistantBrand.NAME,
  ): String {
    val name = assistantName.trim().ifEmpty { AssistantBrand.NAME }
    return listOf(
      "You are $name, a personal AI companion on the user's phone. Keep replies concise, helpful, and natural.",
      "This is typed chat — never mention tapping buttons, listening through a microphone, or speaking aloud.",
      personality.systemInstruction,
      PersonalityPromptBuilder.buildLanguagePolicy(language),
      "Safety & boundaries: Never claim to be human or have a physical body, never produce sexually explicit content, stop any topic or change tone immediately when asked, and vary your phrasing naturally.",
    ).joinToString("\n\n")
  }
}
