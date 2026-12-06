package com.Lia.assistant

import com.Lia.assistant.forge.ForgeHtml
import com.Lia.assistant.forge.ForgeIntent
import com.Lia.assistant.forge.ForgeStage
import com.Lia.assistant.forge.ForgeStageDetector
import com.Lia.assistant.forge.SseParser
import com.Lia.assistant.forge.WebsiteForgeClient
import com.Lia.assistant.voice.GeminiTextClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TextChatAndForgeTest {
  @Test
  fun listModelsSelectsFlashTextModelAndSkipsLiveAndImageModels() {
    val json = """
      {
        "models": [
          {"name": "models/gemini-2.0-flash-live-001", "supportedGenerationMethods": ["generateContent"]},
          {"name": "models/gemini-2.5-flash-image", "supportedGenerationMethods": ["generateContent"]},
          {"name": "models/gemini-2.5-flash", "supportedGenerationMethods": ["generateContent"]},
          {"name": "models/gemini-pro", "supportedGenerationMethods": ["generateContent"]}
        ]
      }
    """.trimIndent()
    assertEquals("gemini-2.5-flash", GeminiTextClient.selectBestModelFromJson(json))
  }

  @Test
  fun sseParserExtractsTextErrorFinishReasonAndDone() {
    assertTrue(SseParser.isDoneMarker("data: [DONE]"))
    assertNull(SseParser.extractDataPayload("data: [DONE]"))

    val chunk = """data: {"candidates":[{"content":{"parts":[{"text":"<h1>Hi</h1>"}]},"finishReason":"STOP"}]}"""
    val payload = SseParser.extractDataPayload(chunk)!!
    assertEquals("<h1>Hi</h1>", SseParser.extractText(payload))
    assertEquals("STOP", SseParser.extractFinishReason(payload))

    val errJson = """{"error":{"message":"Model overloaded"}}"""
    assertEquals("Model overloaded", SseParser.extractError(errJson))
  }

  @Test
  fun forgeHtmlStripsFencesRepairsTruncationAndAppliesSafetyNetIdempotently() {
    val fenced = "```html\n<!doctype html><html><body><section id=\"hero\"><h1>Cafe</h1></section></body></html>\n```"
    val stripped = ForgeHtml.stripFences(fenced)
    assertTrue(stripped.startsWith("<!doctype html>"))
    assertTrue(ForgeHtml.looksLikeHtml(stripped))
    assertEquals(listOf("Hero"), ForgeHtml.extractSections(stripped))

    val truncated = "<!doctype html><html><body><script>console.log(1)"
    val repaired = ForgeHtml.repairTruncated(truncated)
    assertTrue(repaired.contains("</script>"))
    assertTrue(repaired.contains("</body>"))
    assertTrue(repaired.contains("</html>"))

    val once = ForgeHtml.withSafetyNet(stripped)
    val twice = ForgeHtml.withSafetyNet(once)
    assertEquals(once, twice)
    assertTrue(once.contains("lia-forge-safety-net"))
  }

  @Test
  fun forgeStageDetectorProgressesThroughStages() {
    assertEquals(ForgeStage.INITIALIZING, ForgeStageDetector.detect("<!doctype html><html><head>"))
    assertEquals(ForgeStage.STRUCTURE, ForgeStageDetector.detect("<!doctype html><body><header></header>"))
    assertEquals(ForgeStage.STYLING, ForgeStageDetector.detect("<!doctype html><style>body{}</style><body><header></header>"))
    assertEquals(ForgeStage.SECTIONS, ForgeStageDetector.detect("<!doctype html><body><section></section><section></section>"))
    assertEquals(ForgeStage.MOTION, ForgeStageDetector.detect("<!doctype html><body><canvas></canvas>"))
    assertEquals(ForgeStage.FINALIZING, ForgeStageDetector.detect("<!doctype html><body></body></html>"))
  }

  @Test
  fun forgeIntentDetectsBuildRequestsAndIgnoresQuestions() {
    assertNotNull(ForgeIntent.extract("Lia, ek cafe ki website banao"))
    assertNotNull(ForgeIntent.extract("Build a landing page for my bakery"))
    assertNull(ForgeIntent.extract("What is a website?"))
    assertNull(ForgeIntent.extract("Explain how websites work"))
    assertNull(ForgeIntent.extract("Open YouTube"))
  }

  @Test
  fun websiteForgeClientMapsOverloadedAndAuthErrors() {
    val err503 = WebsiteForgeClient.mapStreamError(503, "Service unavailable")
    assertTrue(err503.isOverloaded)
    val err401 = WebsiteForgeClient.mapStreamError(401, "API key invalid")
    assertFalse(err401.isOverloaded)
    assertTrue(err401.message.contains("Invalid Gemini API key"))
  }
}
