package com.Lia.assistant.data

enum class LanguagePreference(val displayName: String, val description: String) {
  AUTO("Auto", "Follows whatever you speak"),
  HINDI("Hindi", "Replies in natural Hindi (Devanagari)"),
  HINGLISH("Hinglish", "Replies in conversational Hindi + English"),
  ENGLISH("English", "Replies in clear English");

  companion object {
    val DEFAULT = AUTO

    fun fromName(raw: String?): LanguagePreference =
      entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: DEFAULT
  }
}
