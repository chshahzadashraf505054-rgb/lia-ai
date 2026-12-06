package com.Lia.assistant.voice

import com.Lia.assistant.action.functionDecl
import org.json.JSONArray

object LiaToolCatalog {
  fun declarations(): JSONArray {
    return JSONArray().apply {
      put(
        functionDecl(
          name = "open_app",
          description = "Open an installed app on the user's phone by app name.",
          params = mapOf("app_name" to "Human-readable name of the app, e.g. YouTube, Spotify, Settings."),
          required = listOf("app_name"),
        ),
      )
      put(
        functionDecl(
          name = "call_contact",
          description = "Call a contact by name or phone number.",
          params = mapOf("contact" to "Contact name or phone number to call."),
          required = listOf("contact"),
        ),
      )
      put(
        functionDecl(
          name = "message_contact",
          description = "Prepare an SMS or WhatsApp message composer for the user to review and tap Send.",
          params = mapOf(
            "contact" to "Contact name or phone number.",
            "message" to "Message text to prefill.",
            "channel" to "Messaging channel: sms or whatsapp (defaults to sms).",
          ),
          required = listOf("contact", "message"),
        ),
      )
      put(
        functionDecl(
          name = "build_website",
          description = "Open the 3D Website Forge and generate an interactive website for the user's request.",
          params = mapOf("prompt" to "Detailed description of the website to build."),
          required = listOf("prompt"),
        ),
      )
    }
  }
}
