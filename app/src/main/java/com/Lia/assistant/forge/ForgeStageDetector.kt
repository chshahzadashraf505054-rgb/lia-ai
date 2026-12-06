package com.Lia.assistant.forge

object ForgeStageDetector {
  private val SECTION_OPEN = Regex("<section\\b", RegexOption.IGNORE_CASE)

  fun detect(partialHtml: String): ForgeStage {
    val lower = partialHtml.lowercase()
    if (lower.contains("</html>")) {
      return ForgeStage.FINALIZING
    }

    val hasBody = lower.contains("<body")
    if (!hasBody) {
      return ForgeStage.INITIALIZING
    }

    val afterBody = lower.substringAfter("<body")
    val hasCanvasOrMotion = afterBody.contains("<canvas") ||
      afterBody.contains("three") ||
      afterBody.contains("gsap") ||
      afterBody.contains("scrolltrigger") ||
      afterBody.contains("<script")
    val sectionCount = SECTION_OPEN.findAll(afterBody).count()
    val hasStyling = lower.contains("<style") ||
      lower.contains("tailwindcss") ||
      lower.contains("--bg") ||
      afterBody.contains("class=")

    return when {
      hasCanvasOrMotion -> ForgeStage.MOTION
      sectionCount >= 2 || afterBody.length >= 4500 -> ForgeStage.SECTIONS
      hasStyling && (afterBody.contains("<header") || afterBody.contains("<nav") || afterBody.contains("<section")) -> ForgeStage.STYLING
      afterBody.contains("<header") || afterBody.contains("<nav") || afterBody.contains("<main") || afterBody.contains("<section") -> ForgeStage.STRUCTURE
      else -> ForgeStage.INITIALIZING
    }
  }
}
