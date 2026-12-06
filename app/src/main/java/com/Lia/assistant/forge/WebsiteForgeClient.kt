package com.Lia.assistant.forge

import android.util.Log
import com.Lia.assistant.voice.GeminiTextClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.coroutineContext

sealed interface ForgeStreamOutcome {
  data class Success(val html: String, val finishReason: String?) : ForgeStreamOutcome
  data class Error(val message: String, val isOverloaded: Boolean = false) : ForgeStreamOutcome
}

object WebsiteForgeClient {
  private const val TAG = "WebsiteForgeClient"
  private const val BASE_URL = "https://generativelanguage.googleapis.com/v1beta"
  private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()

  private val sseClient = GeminiTextClient.httpClient.newBuilder()
    .readTimeout(180, TimeUnit.SECONDS)
    .build()

  internal fun mapStreamError(httpCode: Int?, rawReason: String): ForgeStreamOutcome.Error {
    val lower = rawReason.lowercase()
    val overloaded = httpCode == 503 ||
      lower.contains("unavailable") ||
      lower.contains("overloaded") ||
      lower.contains("resource_exhausted")
    val msg = when {
      overloaded -> "Gemini is overloaded right now. Retrying or try again shortly."
      httpCode == 401 || httpCode == 403 -> "Invalid Gemini API key. Check Settings."
      httpCode == 429 -> "Rate limit reached. Wait a moment before forging again."
      httpCode != null -> "Forge failed (HTTP $httpCode): $rawReason"
      else -> rawReason.ifBlank { "Couldn't reach Gemini to stream the website." }
    }
    return ForgeStreamOutcome.Error(msg, isOverloaded = overloaded)
  }

  suspend fun streamHtml(
    apiKey: String,
    promptText: String,
    onChunk: (accumulatedRaw: String) -> Unit,
  ): ForgeStreamOutcome = withContext(Dispatchers.IO) {
    val cleanKey = apiKey.trim()
    if (cleanKey.isEmpty()) {
      return@withContext ForgeStreamOutcome.Error("Add your Gemini API key in Settings first.")
    }

    val model = GeminiTextClient.resolveModel(cleanKey)
      ?: return@withContext ForgeStreamOutcome.Error("Could not resolve a Gemini model. Check your key and network.")

    val generationConfig = JSONObject().apply {
      put("temperature", 0.7)
      if (model.contains("2.5")) {
        put("thinkingConfig", JSONObject().put("thinkingBudget", 0))
      }
    }

    val payload = JSONObject().apply {
      put(
        "contents",
        JSONArray().put(
          JSONObject().apply {
            put("role", "user")
            put("parts", JSONArray().put(JSONObject().put("text", promptText)))
          },
        ),
      )
      put("generationConfig", generationConfig)
    }

    val request = Request.Builder()
      .url("$BASE_URL/models/$model:streamGenerateContent?alt=sse")
      .addHeader("x-goog-api-key", cleanKey)
      .post(payload.toString().toRequestBody(JSON_MEDIA))
      .build()

    val call = sseClient.newCall(request)
    val buffer = StringBuilder()
    var lastFinishReason: String? = null

    try {
      call.execute().use { response ->
        if (!response.isSuccessful) {
          val errBody = response.body?.string().orEmpty()
          val reason = GeminiTextClient.extractErrorMessage(errBody)
          Log.w(TAG, "Forge SSE HTTP ${response.code}: $reason")
          return@withContext mapStreamError(response.code, reason)
        }

        val source = response.body?.source()
          ?: return@withContext ForgeStreamOutcome.Error("Empty stream body from Gemini.")

        while (!source.exhausted()) {
          coroutineContext.ensureActive()
          val line = source.readUtf8Line() ?: break
          if (SseParser.isDoneMarker(line)) break
          val data = SseParser.extractDataPayload(line) ?: continue

          SseParser.extractError(data)?.let { sseErr ->
            Log.w(TAG, "Forge SSE error event: $sseErr")
            return@withContext mapStreamError(null, sseErr)
          }

          SseParser.extractFinishReason(data)?.let { reason ->
            lastFinishReason = reason
            if (reason != "STOP") {
              Log.w(TAG, "Forge finishReason: $reason")
            }
          }

          SseParser.extractText(data)?.let { piece ->
            buffer.append(piece)
            onChunk(buffer.toString())
          }
        }
      }

      ForgeStreamOutcome.Success(buffer.toString(), lastFinishReason)
    } catch (ce: CancellationException) {
      call.cancel()
      throw ce
    } catch (_: IOException) {
      call.cancel()
      ForgeStreamOutcome.Error("Couldn't reach Gemini while streaming. Check your internet connection.")
    }
  }
}
