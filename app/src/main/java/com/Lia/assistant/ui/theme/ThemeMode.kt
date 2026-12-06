package com.Lia.assistant.ui.theme

enum class ThemeMode(val displayName: String) {
  DARK("Dark"),
  LIGHT("Light"),
  SYSTEM("System");

  companion object {
    val DEFAULT = DARK
    fun fromName(raw: String?): ThemeMode =
      entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: DEFAULT
  }
}
