package com.Lia.assistant.forge

object ForgeIntent {
  private val SUBJECT_WORDS = listOf(
    "website", "web site", "web page", "webpage", "landing page",
    "web app", "webapp", "portfolio site", "homepage", "home page", "site",
  )

  private val BUILD_VERBS = listOf(
    "build", "create", "make", "generate", "design", "craft", "spin up",
    "bana", "banao", "bana do", "banado", "likho", "taiyar",
  )

  private val QUESTION_STARTERS = listOf(
    "what is", "what are", "why ", "how does", "how do", "how to",
    "explain ", "tell me about", "kya hai", "kyun ", "kaise hota", "matlab ",
  )

  fun extract(rawText: String): String? {
    val text = rawText.trim()
    if (text.length < 6) return null
    val lower = text.lowercase()

    if (QUESTION_STARTERS.any { lower.startsWith(it) }) {
      return null
    }
    if (lower.endsWith("?") && !BUILD_VERBS.any { lower.contains(it) }) {
      return null
    }
    if (lower.endsWith("?") && lower.startsWith("can you tell") || lower.startsWith("do you know")) {
      return null
    }

    val hasSubject = SUBJECT_WORDS.any { subject ->
      Regex("\\b${Regex.escape(subject)}\\b").containsMatchIn(lower)
    }
    if (!hasSubject) return null

    val hasVerb = BUILD_VERBS.any { verb ->
      Regex("\\b${Regex.escape(verb)}\\b").containsMatchIn(lower)
    }
    if (!hasVerb) return null

    return text
  }
}
