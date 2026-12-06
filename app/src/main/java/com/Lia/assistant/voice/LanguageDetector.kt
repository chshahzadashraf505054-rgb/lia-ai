package com.Lia.assistant.voice

enum class DetectedLanguage(val displayName: String) {
  HINDI("Hindi"),
  HINGLISH("Hinglish"),
  ENGLISH("English"),
  UNKNOWN("Detecting"),
}

object LanguageDetector {
  private val WORD_SPLIT_REGEX = Regex("[^a-zA-Z']+")

  private val HINGLISH_MARKERS = setOf(
    "hai", "hain", "ho", "hun", "hoon", "kya", "kyun", "kyon", "kyunki",
    "kaise", "kaisa", "kaisi", "nahi", "nhi", "haan", "han", "mujhe", "mujhko",
    "tumhe", "tumko", "aap", "aapko", "tum", "mera", "meri", "mere", "tera",
    "teri", "tere", "yaar", "bhai", "dost", "accha", "achha", "theek", "thik",
    "matlab", "karna", "karo", "karta", "karti", "karte", "raha", "rahi", "rahe",
    "chahiye", "batao", "bata", "suno", "dekho", "abhi", "phir", "fir", "lekin",
    "magar", "bahut", "bohot", "thoda", "thodi", "kuch", "sab", "wala", "wali",
    "wale", "kaun", "kahan", "kidhar", "kab", "agar", "toh", "bhi", "sirf",
    "bas", "arrey", "arre", "chalo", "chal", "ruk", "ruko", "bolo", "bol",
    "samjha", "samjhe", "pata", "kaam", "khana", "paani", "chai", "ghar",
    "subah", "raat", "din", "kal", "aaj", "ek", "banado", "banao", "bana",
    "kholo", "bhejo", "sunao", "likho", "padho", "samjhao", "naam", "haal",
  )

  fun detect(text: String): DetectedLanguage {
    if (text.isBlank()) return DetectedLanguage.UNKNOWN

    for (ch in text) {
      if (ch in '\u0900'..'\u097F') {
        return DetectedLanguage.HINDI
      }
    }

    val words = text.lowercase()
      .split(WORD_SPLIT_REGEX)
      .filter { it.isNotBlank() }

    if (words.isEmpty()) return DetectedLanguage.UNKNOWN

    val hits = words.count { it in HINGLISH_MARKERS }
    return if (words.size <= 4) {
      if (hits >= 1) DetectedLanguage.HINGLISH else DetectedLanguage.ENGLISH
    } else {
      val ratio = hits.toDouble() / words.size.toDouble()
      if (hits >= 2 || ratio >= 0.15) DetectedLanguage.HINGLISH else DetectedLanguage.ENGLISH
    }
  }
}
