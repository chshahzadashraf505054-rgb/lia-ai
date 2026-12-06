package com.Lia.assistant.voice

import com.Lia.assistant.data.AssistantBrand
import com.Lia.assistant.data.LanguagePreference
import com.Lia.assistant.data.Personality

object PersonalityPromptBuilder {
  fun build(
    personality: Personality,
    language: LanguagePreference,
    detectedLanguage: DetectedLanguage,
    recap: String?,
    assistantName: String = AssistantBrand.NAME,
  ): String {
    val name = assistantName.trim().ifEmpty { AssistantBrand.NAME }
    val parts = mutableListOf<String>()

    parts += "You are $name, a persistent personal voice assistant living on the user's phone. Keep replies short and conversational, like spoken conversation."

    val capability = LiaCapabilityPrompts.toolInstruction(name).trim()
    if (capability.isNotEmpty()) {
      parts += capability
    }

    parts += personality.systemInstruction

    parts += buildLanguagePolicy(language, detectedLanguage)

    parts += "Safety & boundaries: Never claim to be human or have a physical body, never produce sexually explicit content, stop any topic or change tone immediately when asked, and vary your phrasing naturally."

    if (!recap.isNullOrBlank()) {
      parts += "This is a continuing conversation — do not greet again. Recap:\n$recap"
    }

    return parts.joinToString("\n\n")
  }

  fun buildLanguagePolicy(
    language: LanguagePreference,
    detectedLanguage: DetectedLanguage = DetectedLanguage.UNKNOWN,
  ): String = when (language) {
    LanguagePreference.AUTO -> {
      val hint = when (detectedLanguage) {
        DetectedLanguage.HINDI -> " The user's recent turn was Hindi (Devanagari); reply in natural Hindi."
        DetectedLanguage.HINGLISH -> " The user's recent turn was Hinglish; reply in natural Hinglish."
        DetectedLanguage.ENGLISH -> " The user's recent turn was English; reply in natural English."
        DetectedLanguage.UNKNOWN -> ""
      }
      "Language policy (Auto): Match the user's language turn by turn across Hindi (Devanagari), Hinglish (Romanized Hindi + English), and English. Never translate or repeat back what they just said.$hint"
    }
    LanguagePreference.HINDI ->
      "Language policy (Hindi): Always reply in natural conversational Hindi using Devanagari script."
    LanguagePreference.HINGLISH ->
      "Language policy (Hinglish): Always reply in natural everyday Hinglish (conversational Hindi written in Roman script mixed naturally with English words)."
    LanguagePreference.ENGLISH ->
      "Language policy (English): Always reply in clear, natural English."
  }
}
