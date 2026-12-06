package com.Lia.assistant.action

import android.content.Context
import org.json.JSONObject

object ActionExecutor {
  suspend fun execute(ctx: Context, name: String, args: JSONObject): JSONObject {
    return when (name) {
      "open_app" -> handleOpenApp(ctx, args)
      "call_contact" -> handleCallContact(ctx, args)
      "message_contact" -> handleMessageContact(ctx, args)
      else -> JSONObject().put("error", "Unknown tool: $name")
    }
  }

  private suspend fun handleOpenApp(ctx: Context, args: JSONObject): JSONObject {
    val appName = args.optString("app_name", "").trim()
    if (appName.isEmpty()) {
      return JSONObject().put("status", "missing_app_name")
    }
    val pkg = AppLauncher.findApp(ctx, appName)
      ?: return JSONObject().put("status", "app_not_found").put("app_name", appName)
    val launched = AppLauncher.launch(ctx, pkg)
    return JSONObject()
      .put("status", if (launched) "opened" else "launch_failed")
      .put("package", pkg)
  }

  private fun handleCallContact(ctx: Context, args: JSONObject): JSONObject {
    val query = args.optString("contact", "").trim()
    if (query.isEmpty()) return JSONObject().put("status", "missing_contact")
    return when (val resolved = ContactResolver.lookup(ctx, query)) {
      is ContactResult.NoPermission -> JSONObject().put("status", "no_contacts_permission")
      is ContactResult.NotFound -> JSONObject().put("status", "contact_not_found").put("contact", query)
      is ContactResult.Found -> {
        val status = CommIntents.callOrDial(ctx, resolved.number)
        JSONObject().put("status", status).put("contact", resolved.name)
      }
    }
  }

  private fun handleMessageContact(ctx: Context, args: JSONObject): JSONObject {
    val query = args.optString("contact", "").trim()
    val message = args.optString("message", "").trim()
    val channel = args.optString("channel", "sms").trim().lowercase()
    if (query.isEmpty()) return JSONObject().put("status", "missing_contact")

    return when (val resolved = ContactResolver.lookup(ctx, query)) {
      is ContactResult.NoPermission -> JSONObject().put("status", "no_contacts_permission")
      is ContactResult.NotFound -> JSONObject().put("status", "contact_not_found").put("contact", query)
      is ContactResult.Found -> {
        val opened = if (channel == "whatsapp" || channel == "wa") {
          CommIntents.openWhatsAppComposer(ctx, resolved.number, message)
        } else {
          CommIntents.openSmsComposer(ctx, resolved.number, message)
        }
        JSONObject()
          .put("status", if (opened) "composer_opened" else "failed")
          .put("contact", resolved.name)
      }
    }
  }
}
