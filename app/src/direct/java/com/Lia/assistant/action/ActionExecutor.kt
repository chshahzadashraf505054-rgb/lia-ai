package com.Lia.assistant.action

import android.content.Context
import com.Lia.assistant.license.AccessKeyManager
import kotlinx.coroutines.delay
import org.json.JSONArray
import org.json.JSONObject

object ActionExecutor {
  suspend fun execute(ctx: Context, name: String, args: JSONObject): JSONObject {
    if (!AccessKeyManager.isAllowed(ctx)) {
      return JSONObject()
        .put("status", "license_required")
        .put("message", AccessKeyManager.blockedReason(ctx))
    }

    return when (name) {
      "open_app" -> handleOpenApp(ctx, args)
      "call_contact" -> handleCallContact(ctx, args)
      "message_contact" -> handleMessageContact(ctx, args)
      "read_screen" -> handleReadScreen(ctx)
      "tap_text" -> handleTapText(ctx, args)
      "type_text" -> handleTypeText(ctx, args)
      "scroll_screen" -> handleScrollScreen(ctx, args)
      "go_back" -> handleGlobalNav(ctx, back = true)
      "go_home" -> handleGlobalNav(ctx, back = false)
      "execute_social_media_task",
      "social_media_task_control",
      "execute_whatsapp_task",
      "whatsapp_task_control" -> DirectAgentBridge.handleTool(ctx, name, args)
      else -> JSONObject().put("error", "Unknown tool: $name")
    }
  }

  private suspend fun handleOpenApp(ctx: Context, args: JSONObject): JSONObject {
    val appName = args.optString("app_name", "").trim()
    if (appName.isEmpty()) return JSONObject().put("status", "missing_app_name")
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

  private suspend fun handleMessageContact(ctx: Context, args: JSONObject): JSONObject {
    val query = args.optString("contact", "").trim()
    val message = args.optString("message", "").trim()
    val channel = args.optString("channel", "sms").trim().lowercase()
    if (query.isEmpty()) return JSONObject().put("status", "missing_contact")

    return when (val resolved = ContactResolver.lookup(ctx, query)) {
      is ContactResult.NoPermission -> JSONObject().put("status", "no_contacts_permission")
      is ContactResult.NotFound -> JSONObject().put("status", "contact_not_found").put("contact", query)
      is ContactResult.Found -> {
        val isWhatsApp = channel == "whatsapp" || channel == "wa"
        val opened = if (isWhatsApp) {
          CommIntents.openWhatsAppComposer(ctx, resolved.number, message)
        } else {
          CommIntents.openSmsComposer(ctx, resolved.number, message)
        }
        if (!opened) {
          return JSONObject().put("status", "failed").put("contact", resolved.name)
        }

        val service = NovaAccessibilityService.instance
        if (!NovaAccessibilityService.isEnabled(ctx) || service == null) {
          return JSONObject().put("status", "composer_opened").put("contact", resolved.name)
        }

        repeat(12) {
          delay(400L)
          if (isWhatsApp) {
            service.tapText("Continue to chat")
          }
          if (service.tapText("Send")) {
            return JSONObject().put("status", "sent").put("contact", resolved.name)
          }
        }
        JSONObject().put("status", "composer_opened_send_not_found").put("contact", resolved.name)
      }
    }
  }

  private fun requireService(ctx: Context): NovaAccessibilityService? {
    if (!NovaAccessibilityService.isEnabled(ctx)) return null
    return NovaAccessibilityService.instance
  }

  private fun handleReadScreen(ctx: Context): JSONObject {
    val service = requireService(ctx)
      ?: return JSONObject().put("status", "accessibility_not_enabled")
    val lines = service.readScreen(maxElements = 40, maxLabelLength = 40)
    return JSONObject()
      .put("status", "ok")
      .put("elements", JSONArray(lines))
  }

  private fun handleTapText(ctx: Context, args: JSONObject): JSONObject {
    val service = requireService(ctx)
      ?: return JSONObject().put("status", "accessibility_not_enabled")
    val text = args.optString("text", "").trim()
    val tapped = service.tapText(text)
    return JSONObject().put("status", if (tapped) "tapped" else "element_not_found")
  }

  private fun handleTypeText(ctx: Context, args: JSONObject): JSONObject {
    val service = requireService(ctx)
      ?: return JSONObject().put("status", "accessibility_not_enabled")
    val text = args.optString("text", "")
    val typed = service.typeText(text)
    return JSONObject().put("status", if (typed) "typed" else "no_focused_field")
  }

  private fun handleScrollScreen(ctx: Context, args: JSONObject): JSONObject {
    val service = requireService(ctx)
      ?: return JSONObject().put("status", "accessibility_not_enabled")
    val dir = args.optString("direction", "down")
    val scrolled = service.scrollScreen(dir)
    return JSONObject().put("status", if (scrolled) "scrolled" else "nothing_scrollable")
  }

  private fun handleGlobalNav(ctx: Context, back: Boolean): JSONObject {
    val service = requireService(ctx)
      ?: return JSONObject().put("status", "accessibility_not_enabled")
    val ok = if (back) service.goBackAction() else service.goHomeAction()
    return JSONObject().put("status", if (ok) "done" else "failed")
  }
}

object DirectAgentBridge {
  @Volatile
  var delegate: (suspend (Context, String, JSONObject) -> JSONObject)? = null

  suspend fun handleTool(ctx: Context, name: String, args: JSONObject): JSONObject {
    val handler = delegate ?: return JSONObject().put("status", "agent_initializing")
    return handler(ctx, name, args)
  }
}
