package com.Lia.assistant.voice

import android.util.Base64
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class GeminiLiveClient(
  private val apiKey: String,
  private val listener: Listener,
) {
  interface Listener {
    fun onSetupComplete()
    fun onAudioChunk(bytes: ByteArray)
    fun onInputTranscript(text: String)
    fun onOutputTranscript(text: String)
    fun onToolCall(id: String, name: String, args: JSONObject)
    fun onTurnComplete()
    fun onInterrupted()
    fun onError(message: String)
    fun onClosed()
  }

  private val client = OkHttpClient.Builder()
    .readTimeout(0, TimeUnit.MILLISECONDS)
    .connectTimeout(20, TimeUnit.SECONDS)
    .pingInterval(20, TimeUnit.SECONDS)
    .build()

  private val deduplicator = ToolCallDeduplicator()

  @Volatile
  private var webSocket: WebSocket? = null

  @Volatile
  private var closedByClient = false

  fun connect(systemInstruction: String, voiceName: String = "Aoede") {
    closedByClient = false
    deduplicator.clear()
    val url = WS_URL_PREFIX + apiKey
    val request = Request.Builder().url(url).build()

    webSocket = client.newWebSocket(
      request,
      object : WebSocketListener() {
        override fun onOpen(webSocket: WebSocket, response: Response) {
          val setupPayload = buildSetupJson(systemInstruction, voiceName)
          webSocket.send(setupPayload.toString())
        }

        override fun onMessage(webSocket: WebSocket, text: String) {
          handleServerMessage(text)
        }

        override fun onMessage(webSocket: WebSocket, bytes: ByteString) {
          handleServerMessage(bytes.utf8())
        }

        override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
          webSocket.close(1000, null)
        }

        override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
          if (!closedByClient) {
            listener.onClosed()
          }
        }

        override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
          if (!closedByClient) {
            val code = response?.code
            val msg = if (code != null) {
              "Live connection failed (HTTP $code)"
            } else {
              t.message ?: "Live connection error"
            }
            listener.onError(msg)
          }
        }
      },
    )
  }

  fun sendAudio(pcmBytes: ByteArray) {
    val ws = webSocket ?: return
    if (pcmBytes.isEmpty()) return
    val encoded = Base64.encodeToString(pcmBytes, Base64.NO_WRAP)
    val payload = JSONObject().apply {
      put(
        "realtimeInput",
        JSONObject().apply {
          put(
            "audio",
            JSONObject().apply {
              put("mimeType", "audio/pcm;rate=16000")
              put("data", encoded)
            },
          )
        },
      )
    }
    ws.send(payload.toString())
  }

  fun sendToolResponse(id: String, name: String, resultJson: JSONObject) {
    val ws = webSocket ?: return
    val payload = JSONObject().apply {
      put(
        "toolResponse",
        JSONObject().apply {
          put(
            "functionResponses",
            JSONArray().apply {
              put(
                JSONObject().apply {
                  put("id", id)
                  put("name", name)
                  put("response", resultJson)
                },
              )
            },
          )
        },
      )
    }
    ws.send(payload.toString())
  }

  fun disconnect() {
    closedByClient = true
    webSocket?.close(1000, "Session stopped")
    webSocket = null
  }

  private fun buildSetupJson(systemInstruction: String, voiceName: String): JSONObject {
    val declarations = LiaToolCatalog.declarations()
    return JSONObject().apply {
      put(
        "setup",
        JSONObject().apply {
          put("model", MODEL)
          put(
            "generationConfig",
            JSONObject().apply {
              put("responseModalities", JSONArray().put("AUDIO"))
              put(
                "speechConfig",
                JSONObject().apply {
                  put(
                    "voiceConfig",
                    JSONObject().apply {
                      put(
                        "prebuiltVoiceConfig",
                        JSONObject().apply {
                          put("voiceName", voiceName)
                        },
                      )
                    },
                  )
                },
              )
            },
          )
          put(
            "systemInstruction",
            JSONObject().apply {
              put(
                "parts",
                JSONArray().put(
                  JSONObject().apply {
                    put("text", systemInstruction)
                  },
                ),
              )
            },
          )
          put("inputAudioTranscription", JSONObject())
          put("outputAudioTranscription", JSONObject())
          if (declarations.length() > 0) {
            put(
              "tools",
              JSONArray().put(
                JSONObject().apply {
                  put("functionDeclarations", declarations)
                },
              ),
            )
          }
        },
      )
    }
  }

  internal fun handleServerMessage(rawJson: String) {
    val root = try {
      JSONObject(rawJson)
    } catch (_: Exception) {
      return
    }

    if (root.has("sessionResumptionUpdate") || root.has("goAway")) {
      return
    }

    if (root.has("setupComplete")) {
      listener.onSetupComplete()
    }

    val toolCall = root.optJSONObject("toolCall")
    if (toolCall != null) {
      val calls = toolCall.optJSONArray("functionCalls")
      if (calls != null) {
        for (i in 0 until calls.length()) {
          val call = calls.optJSONObject(i) ?: continue
          val id = call.optString("id", "")
          val name = call.optString("name", "")
          val args = call.optJSONObject("args") ?: JSONObject()
          if (name.isNotBlank() && deduplicator.shouldProcess(id)) {
            listener.onToolCall(id, name, args)
          }
        }
      }
    }

    val serverContent = root.optJSONObject("serverContent") ?: return

    val modelTurn = serverContent.optJSONObject("modelTurn")
    if (modelTurn != null) {
      val parts = modelTurn.optJSONArray("parts")
      if (parts != null) {
        for (i in 0 until parts.length()) {
          val part = parts.optJSONObject(i) ?: continue
          val inlineData = part.optJSONObject("inlineData") ?: continue
          val mimeType = inlineData.optString("mimeType", "")
          if (mimeType.startsWith("audio/pcm", ignoreCase = true)) {
            val data = inlineData.optString("data", "")
            if (data.isNotEmpty()) {
              val decoded = try {
                Base64.decode(data, Base64.DEFAULT)
              } catch (_: IllegalArgumentException) {
                ByteArray(0)
              }
              if (decoded.isNotEmpty()) {
                listener.onAudioChunk(decoded)
              }
            }
          }
        }
      }
    }

    val inputTranscript = serverContent.optJSONObject("inputTranscription")?.optString("text", "")
    if (!inputTranscript.isNullOrBlank()) {
      listener.onInputTranscript(inputTranscript)
    }

    val outputTranscript = serverContent.optJSONObject("outputTranscription")?.optString("text", "")
    if (!outputTranscript.isNullOrBlank()) {
      listener.onOutputTranscript(outputTranscript)
    }

    if (serverContent.optBoolean("interrupted", false)) {
      listener.onInterrupted()
    }

    if (serverContent.optBoolean("turnComplete", false)) {
      listener.onTurnComplete()
    }
  }

  companion object {
    const val MODEL = "models/gemini-3.1-flash-live-preview"
    private const val WS_URL_PREFIX =
      "wss://generativelanguage.googleapis.com/ws/google.ai.generativelanguage.v1beta.GenerativeService.BidiGenerateContent?key="
  }
}
