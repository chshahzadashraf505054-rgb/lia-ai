package com.Lia.assistant.voice

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

data class ChatTurn(
  val isUser: Boolean,
  val text: String,
)

sealed interface ChatReplyResult {
  data class Success(val text: String) : ChatReplyResult
  data class Error(val message: String) : ChatReplyResult
}

object GeminiTextClient {
  private const val TAG = "GeminiTextClient"
  private const val BASE_URL = "https://generativelanguage.googleapis.com/v1beta"
  private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()

  internal val httpClient: OkHttpClient = OkHttpClient.Builder()
    .connectTimeout(20, TimeUnit.SECONDS)
    .readTimeout(60, TimeUnit.SECONDS)
    .writeTimeout(30, TimeUnit.SECONDS)
    .build()

  @Volatile
  private var cachedModel: String? = null

  internal fun clearCachedModel() {
    cachedModel = null
  }

  internal fun selectBestModelFromJson(rawJson: String): String? {
    val root = try {
      JSONObject(rawJson)
    } catch (_: Exception) {
      return null
    }
    val models = root.optJSONArray("models") ?: return null
    var firstGenerateContent: String? = null

    for (i in 0 until models.length()) {
      val item = models.optJSONObject(i) ?: continue
      val rawName = item.optString("name", "").trim()
      if (rawName.isEmpty()) continue
      val methods = item.optJSONArray("supportedGenerationMethods") ?: continue
      var supportsGenerate = false
      for (m in 0 until methods.length()) {
        if (methods.optString(m) == "generateContent") {
          supportsGenerate = true
          break
        }
      }
      if (!supportsGenerate) continue

      val normalized = rawName.removePrefix("models/")
      if (firstGenerateContent == null) {
        firstGenerateContent = normalized
      }
      val lower = normalized.lowercase()
      if (lower.contains("flash") &&
        !lower.contains("live") &&
        !lower.contains("image") &&
        !lower.contains("tts")
      ) {
        return normalized
      }
    }
    return firstGenerateContent
  }

  internal suspend fun resolveModel(apiKey: String): String? = withContext(Dispatchers.IO) {
    cachedModel?.let { return@withContext it }
    val cleanKey = apiKey.trim()
    if (cleanKey.isEmpty()) return@withContext null

    val req = Request.Builder()
      .url("$BASE_URL/models")
      .addHeader("x-goog-api-key", cleanKey)
      .get()
      .build()

    try {
      httpClient.newCall(req).execute().use { resp ->
        val body = resp.body?.string().orEmpty()
        if (!resp.isSuccessful) {
          val reason = extractErrorMessage(body)
          Log.w(TAG, "ListModels failed: HTTP ${resp.code} ($reason)")
          return@withContext null
        }
        val selected = selectBestModelFromJson(body)
        if (selected != null) {
          cachedModel = selected
        }
        return@withContext selected
      }
    } catch (e: IOException) {
      Log.w(TAG, "ListModels network failure: ${e.javaClass.simpleName}")
      return@withContext null
    }
  }

  suspend fun reply(
    apiKey: String,
    systemInstruction: String,
    history: List<ChatTurn>,
  ): ChatReplyResult = withContext(Dispatchers.IO) {
    val cleanKey = apiKey.trim()
    if (cleanKey.isEmpty()) {
      return@withContext ChatReplyResult.Error("Add your Gemini API key in Settings to chat.")
    }
    if (history.isEmpty()) {
      return@withContext ChatReplyResult.Error("Type a message first.")
    }

    val model = resolveModel(cleanKey)
      ?: return@withContext ChatReplyResult.Error("Couldn't reach Gemini models. Check your API key and connection.")

    val contentsArray = JSONArray()
    for (turn in history) {
      val cleanText = turn.text.trim()
      if (cleanText.isEmpty()) continue
      contentsArray.put(
        JSONObject().apply {
          put("role", if (turn.isUser) "user" else "model")
          put(
            "parts",
            JSONArray().put(JSONObject().put("text", cleanText)),
          )
        },
      )
    }

    if (contentsArray.length() == 0) {
      return@withContext ChatReplyResult.Error("Type a message first.")
    }

    val payload = JSONObject().apply {
      if (systemInstruction.isNotBlank()) {
        put(
          "systemInstruction",
          JSONObject().apply {
            put("parts", JSONArray().put(JSONObject().put("text", systemInstruction)))
          },
        )
      }
      put("contents", contentsArray)
    }

    val request = Request.Builder()
      .url("$BASE_URL/models/$model:generateContent")
      .addHeader("x-goog-api-key", cleanKey)
      .post(payload.toString().toRequestBody(JSON_MEDIA))
      .build()

    try {
      httpClient.newCall(request).execute().use { response ->
        val rawBody = response.body?.string().orEmpty()
        if (!response.isSuccessful) {
          val reason = extractErrorMessage(rawBody)
          Log.w(TAG, "generateContent HTTP ${response.code}: $reason")
          return@withContext ChatReplyResult.Error(mapHttpError(response.code, reason))
        }

        val replyText = extractCandidateText(rawBody)
        if (replyText.isNullOrBlank()) {
          return@withContext ChatReplyResult.Error("Gemini returned an empty or filtered reply.")
        }
        ChatReplyResult.Success(replyText)
      }
    } catch (_: IOException) {
      ChatReplyResult.Error("Couldn't reach Gemini. Check your internet connection.")
    }
  }

  internal fun extractCandidateText(rawJson: String): String? {
    val root = try {
      JSONObject(rawJson)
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
    return sb.toString().trim().takeIf { it.isNotEmpty() }
  }

  internal fun extractErrorMessage(rawJson: String): String {
    return try {
      val err = JSONObject(rawJson).optJSONObject("error")
      err?.optString("message", "")?.takeIf { it.isNotBlank() }
        ?: err?.optString("status", "")?.takeIf { it.isNotBlank() }
        ?: "Request failed"
    } catch (_: Exception) {
      "Request failed"
    }
  }

  private fun mapHttpError(code: Int, reason: String): String = when (code) {
    400 -> "Gemini rejected the request: $reason"
    401, 403 -> "Invalid or unauthorized Gemini API key. Check Settings."
    404 -> {
      cachedModel = null
      "Gemini model unavailable ($reason). Try sending again."
    }
    429 -> "Gemini rate limit reached. Please wait a moment and try again."
    503 -> "Gemini is temporarily overloaded. Try again in a few seconds."
    else -> "Gemini error (HTTP $code): $reason"
  }
}
