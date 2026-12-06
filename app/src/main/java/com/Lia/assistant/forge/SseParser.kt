package com.Lia.assistant.forge

import org.json.JSONObject

object SseParser {
  fun isDoneMarker(line: String): Boolean = line.trim() == "data: [DONE]"

  fun extractDataPayload(line: String): String? {
    val trimmed = line.trim()
    if (!trimmed.startsWith("data:")) return null
    val payload = trimmed.removePrefix("data:").trim()
    if (payload.isEmpty() || payload == "[DONE]") return null
    return payload
  }

  fun extractText(payloadJson: String): String? {
    val root = try {
      JSONObject(payloadJson)
    } catch (_: Exception) {
      return null
    }
    val candidates = root.optJSONArray("candidates") ?: return null
    val first = candidates.optJSONObject(0) ?: return null
    val content = first.optJSONObject("content") ?: return null
    val parts = content.optJSONArray("parts") ?: return null
    val sb = StringBuilder()
    for (i in 0 until parts.length()) {
      val part = parts.optJSONObject(i) ?: continue
      val text = part.optString("text", "")
      if (text.isNotEmpty()) {
        sb.append(text)
      }
    }
    return sb.toString().takeIf { it.isNotEmpty() }
  }

  fun extractError(payloadJson: String): String? {
    val root = try {
      JSONObject(payloadJson)
    } catch (_: Exception) {
      return null
    }
    val err = root.optJSONObject("error") ?: return null
    return err.optString("message", "").takeIf { it.isNotBlank() }
      ?: err.optString("status", "").takeIf { it.isNotBlank() }
      ?: "Stream error"
  }

  fun extractFinishReason(payloadJson: String): String? {
    val root = try {
      JSONObject(payloadJson)
    } catch (_: Exception) {
      return null
    }
    val candidates = root.optJSONArray("candidates") ?: return null
    val first = candidates.optJSONObject(0) ?: return null
    return first.optString("finishReason", "").takeIf { it.isNotBlank() }
  }
}
