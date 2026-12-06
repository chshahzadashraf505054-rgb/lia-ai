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
          params = mapOf("app_name" to "Human-readable name of the app."),
          required = listOf("app_name"),
        ),
      )
      put(
        functionDecl(
          name = "call_contact",
          description = "Call a contact by name or phone number.",
          params = mapOf("contact" to "Contact name or phone number."),
          required = listOf("contact"),
        ),
      )
      put(
        functionDecl(
          name = "message_contact",
          description = "Send an SMS or WhatsApp message to a contact.",
          params = mapOf(
            "contact" to "Contact name or phone number.",
            "message" to "Message text to send.",
            "channel" to "Messaging channel: sms or whatsapp.",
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
      put(
        functionDecl(
          name = "read_screen",
          description = "Read visible UI elements on the current screen via AccessibilityService.",
          params = emptyMap(),
        ),
      )
      put(
        functionDecl(
          name = "tap_text",
          description = "Tap an on-screen element matching the given visible label.",
          params = mapOf("text" to "Visible label or content description to tap."),
          required = listOf("text"),
        ),
      )
      put(
        functionDecl(
          name = "type_text",
          description = "Type text into the currently focused or editable input field.",
          params = mapOf("text" to "Text to type."),
          required = listOf("text"),
        ),
      )
      put(
        functionDecl(
          name = "scroll_screen",
          description = "Scroll the current scrollable screen area.",
          params = mapOf("direction" to "Scroll direction: up, down, left, or right."),
          required = listOf("direction"),
        ),
      )
      put(
        functionDecl(
          name = "go_back",
          description = "Press the Android system Back action.",
          params = emptyMap(),
        ),
      )
      put(
        functionDecl(
          name = "go_home",
          description = "Return to the Android Home screen.",
          params = emptyMap(),
        ),
      )
      put(
        functionDecl(
          name = "execute_social_media_task",
          description = "Start an Instagram or Facebook UI automation task. Always pause for explicit user confirmation before publishing.",
          params = mapOf(
            "platform" to "INSTAGRAM or FACEBOOK",
            "action" to "CREATE_POST, CREATE_REEL, CREATE_STORY, or TEXT_POST",
            "media_uri" to "Content URI shared to Lia (optional for TEXT_POST).",
            "caption" to "Post caption or text.",
            "mode" to "PUBLISH or DRAFT",
            "target_account" to "Optional target account handle.",
          ),
          required = listOf("platform", "action", "mode"),
        ),
      )
      put(
        functionDecl(
          name = "social_media_task_control",
          description = "Control an active social media task. IMPORTANT: only call confirm after the user explicitly said yes.",
          params = mapOf(
            "command" to "CONFIRM, REJECT, RESUME, CANCEL, or STATUS",
            "task_id" to "Identifier of the social task.",
          ),
          required = listOf("command", "task_id"),
        ),
      )
      put(
        functionDecl(
          name = "execute_whatsapp_task",
          description = "Execute a WhatsApp task such as reading unread notifications, sending a message, reading a chat, searching, muting, unmuting, or marking read.",
          params = mapOf(
            "action" to "READ_UNREAD, SEND_MESSAGE, READ_CHAT, SEARCH_CHAT, MUTE_CHAT, UNMUTE_CHAT, or MARK_READ",
            "contact" to "Contact name or phone number.",
            "message" to "Message body or search query.",
          ),
          required = listOf("action"),
        ),
      )
      put(
        functionDecl(
          name = "whatsapp_task_control",
          description = "Control or query a pending WhatsApp task. Only call CONFIRM after the user explicitly said yes.",
          params = mapOf(
            "command" to "CONFIRM, REJECT, RESUME, CANCEL, or STATUS",
            "task_id" to "Identifier of the WhatsApp task.",
          ),
          required = listOf("command", "task_id"),
        ),
      )
    }
  }
}
