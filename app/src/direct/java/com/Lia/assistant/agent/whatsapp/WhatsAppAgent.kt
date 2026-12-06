package com.Lia.assistant.agent.whatsapp

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.ContactsContract
import androidx.core.content.ContextCompat
import com.Lia.assistant.action.AppLauncher
import com.Lia.assistant.action.CommIntents
import com.Lia.assistant.action.DirectAgentBridge
import com.Lia.assistant.action.NovaAccessibilityService
import com.Lia.assistant.agent.core.AccessibilityScreenDriver
import com.Lia.assistant.agent.core.ActionResult
import com.Lia.assistant.agent.core.ScreenObserver
import com.Lia.assistant.agent.core.ScrollDirection
import com.Lia.assistant.agent.core.TargetSpec
import com.Lia.assistant.agent.core.TextInputExecutor
import com.Lia.assistant.agent.core.UiActionExecutor
import com.Lia.assistant.agent.social.ControlCommand
import com.Lia.assistant.agent.social.MediaResolver
import com.Lia.assistant.agent.social.SocialMediaAgent
import com.Lia.assistant.agent.social.SocialTaskRequest
import com.Lia.assistant.voice.ConversationMemory
import com.Lia.assistant.voice.TurnRole
import kotlinx.coroutines.delay
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

enum class WhatsAppAction {
  READ_UNREAD,
  SEND_MESSAGE,
  READ_CHAT,
  SEARCH_CHAT,
  MUTE_CHAT,
  UNMUTE_CHAT,
  MARK_READ,
}

data class PendingWhatsAppTask(
  val taskId: String,
  val action: WhatsAppAction,
  val contactName: String,
  val phoneNumber: String,
  val message: String,
)

object WhatsAppContactLookup {
  sealed interface LookupResult {
    data class Single(val name: String, val number: String) : LookupResult
    data class Ambiguous(val names: List<String>) : LookupResult
    data object NotFound : LookupResult
    data object NoPermission : LookupResult
  }

  fun checkAmbiguity(query: String, matches: List<Pair<String, String>>): LookupResult {
    if (matches.isEmpty()) return LookupResult.NotFound
    val q = query.trim().lowercase()
    val exact = matches.filter { it.first.trim().lowercase() == q }
    if (exact.size == 1) return LookupResult.Single(exact[0].first, exact[0].second)
    if (exact.size > 1) return LookupResult.Ambiguous(exact.map { it.first }.distinct())
    val distinctNumbers = matches.map { it.second.filter { c -> c.isDigit() } }.distinct()
    if (distinctNumbers.size > 1) {
      return LookupResult.Ambiguous(matches.map { it.first }.distinct())
    }
    return LookupResult.Single(matches[0].first, matches[0].second)
  }

  fun resolve(ctx: Context, query: String): LookupResult {
    val clean = query.trim()
    if (clean.isEmpty()) return LookupResult.NotFound
    if (clean.count { it.isDigit() } >= 5 && clean.all { it.isDigit() || it in "+-(). " }) {
      return LookupResult.Single(clean, clean)
    }
    if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) {
      return LookupResult.NoPermission
    }
    val matches = mutableListOf<Pair<String, String>>()
    ctx.contentResolver.query(
      ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
      arrayOf(
        ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
        ContactsContract.CommonDataKinds.Phone.NUMBER,
      ),
      "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} LIKE ?",
      arrayOf("%$clean%"),
      null,
    )?.use { c ->
      val nIdx = c.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
      val pIdx = c.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
      while (c.moveToNext() && matches.size < 6) {
        val n = if (nIdx >= 0) c.getString(nIdx).orEmpty() else ""
        val p = if (pIdx >= 0) c.getString(pIdx).orEmpty() else ""
        if (n.isNotBlank() && p.isNotBlank()) {
          matches += n to p
        }
      }
    }
    return checkAmbiguity(clean, matches)
  }
}

object WhatsAppAgent {
  private val pendingTasks = ConcurrentHashMap<String, PendingWhatsAppTask>()

  init {
    DirectAgentBridge.delegate = { ctx, name, args ->
      handleTool(ctx, name, args)
    }
  }

  fun ensureInitialized() = Unit

  suspend fun handleTool(ctx: Context, name: String, args: JSONObject): JSONObject {
    return when (name) {
      "execute_social_media_task" -> handleSocialStart(ctx, args)
      "social_media_task_control" -> handleSocialControl(args)
      "execute_whatsapp_task" -> handleWhatsAppExecute(ctx, args)
      "whatsapp_task_control" -> handleWhatsAppControl(ctx, args)
      else -> JSONObject().put("error", "Unknown tool: $name")
    }
  }

  private fun handleSocialStart(ctx: Context, args: JSONObject): JSONObject {
    if (!NovaAccessibilityService.isEnabled(ctx)) {
      return JSONObject().put("status", "accessibility_not_enabled")
    }
    return when (val parsed = SocialTaskRequest.parse(args)) {
      is SocialTaskRequest.Companion.ParseResult.Invalid -> {
        JSONObject().put("status", "invalid_request").put("error", parsed.error)
      }
      is SocialTaskRequest.Companion.ParseResult.Valid -> {
        val driver = AccessibilityScreenDriver()
        val report = SocialMediaAgent.startTask(
          request = parsed.request,
          driver = driver,
          appOpener = { pkg -> AppLauncher.launch(ctx, pkg) },
        )
        JSONObject()
          .put("task_id", report.taskId)
          .put("status", report.status.name)
          .put("state", report.state.name)
          .put("message", report.message)
      }
    }
  }

  private fun handleSocialControl(args: JSONObject): JSONObject {
    val taskId = args.optString("task_id", "").trim()
    val cmdRaw = args.optString("command", "").trim().uppercase()
    val cmd = ControlCommand.entries.firstOrNull { it.name == cmdRaw }
      ?: return JSONObject().put("status", "invalid_command")

    val explicitYes = hasRecentUserAffirmation()
    val report = SocialMediaAgent.controlTask(taskId, cmd, userExplicitlySaidYes = explicitYes)
      ?: return JSONObject().put("status", "task_not_found")

    return JSONObject()
      .put("task_id", report.taskId)
      .put("status", report.status.name)
      .put("state", report.state.name)
      .put("message", report.message)
  }

  private suspend fun handleWhatsAppExecute(ctx: Context, args: JSONObject): JSONObject {
    val actionRaw = args.optString("action", "").trim().uppercase()
    val action = WhatsAppAction.entries.firstOrNull { it.name == actionRaw }
      ?: return JSONObject().put("status", "unsupported_action")

    if (action == WhatsAppAction.READ_UNREAD) {
      val unread = UnreadWhatsAppStore.listUnread()
      val arr = JSONArray()
      unread.forEach { msg ->
        arr.put(
          JSONObject()
            .put("sender", msg.sender)
            .put("preview", msg.preview)
            .put("timestamp", msg.timestampMs),
        )
      }
      return JSONObject().put("status", "ok").put("unread", arr)
    }

    if (!NovaAccessibilityService.isEnabled(ctx)) {
      return JSONObject().put("status", "accessibility_not_enabled")
    }

    val contact = args.optString("contact", "").trim()
    val message = args.optString("message", "").trim()
    val driver = AccessibilityScreenDriver()
    val observer = ScreenObserver(driver)
    val uiExec = UiActionExecutor(driver, observer)
    val textExec = TextInputExecutor(driver, observer)

    when (action) {
      WhatsAppAction.SEND_MESSAGE -> {
        if (contact.isEmpty() || message.isEmpty()) {
          return JSONObject().put("status", "missing_contact_or_message")
        }
        return when (val lookup = WhatsAppContactLookup.resolve(ctx, contact)) {
          WhatsAppContactLookup.LookupResult.NoPermission -> JSONObject().put("status", "no_contacts_permission")
          WhatsAppContactLookup.LookupResult.NotFound -> JSONObject().put("status", "contact_not_found")
          is WhatsAppContactLookup.LookupResult.Ambiguous -> JSONObject()
            .put("status", "contact_ambiguous")
            .put("candidates", JSONArray(lookup.names))
          is WhatsAppContactLookup.LookupResult.Single -> {
            val taskId = "wa_${UUID.randomUUID().toString().take(8)}"
            pendingTasks[taskId] = PendingWhatsAppTask(
              taskId = taskId,
              action = action,
              contactName = lookup.name,
              phoneNumber = lookup.number,
              message = message,
            )
            JSONObject()
              .put("task_id", taskId)
              .put("status", "WAITING_FOR_CONFIRMATION")
              .put("message", "Ask the user to confirm sending '$message' to ${lookup.name} on WhatsApp.")
          }
        }
      }
      WhatsAppAction.SEARCH_CHAT -> {
        val pkg = CommIntents.findWhatsAppPackage(ctx) ?: return JSONObject().put("status", "whatsapp_not_installed")
        AppLauncher.launch(ctx, pkg)
        delay(500L)
        val obs = observer.observe() ?: return JSONObject().put("status", "observe_failed")
        uiExec.tapTarget(obs, TargetSpec(contentDescContains = "Search"))
        delay(300L)
        val obs2 = observer.observe() ?: return JSONObject().put("status", "observe_failed")
        val res = textExec.enterText(obs2, TargetSpec(editableOnly = true), message.ifBlank { contact })
        return JSONObject().put("status", if (res is ActionResult.Success) "searched" else "failed")
      }
      WhatsAppAction.READ_CHAT -> {
        val lines = NovaAccessibilityService.instance?.readScreen(40, 60) ?: emptyList()
        return JSONObject().put("status", "ok").put("lines", JSONArray(lines))
      }
      WhatsAppAction.MUTE_CHAT, WhatsAppAction.UNMUTE_CHAT, WhatsAppAction.MARK_READ -> {
        val obs = observer.observe() ?: return JSONObject().put("status", "observe_failed")
        val label = when (action) {
          WhatsAppAction.MUTE_CHAT -> "Mute"
          WhatsAppAction.UNMUTE_CHAT -> "Unmute"
          else -> "Mark as read"
        }
        val res = uiExec.tapTarget(obs, TargetSpec(textContains = label))
        return JSONObject().put("status", if (res is ActionResult.Success) "done" else "element_not_found")
      }
      WhatsAppAction.READ_UNREAD -> return JSONObject().put("status", "ok")
    }
  }

  private suspend fun handleWhatsAppControl(ctx: Context, args: JSONObject): JSONObject {
    val taskId = args.optString("task_id", "").trim()
    val cmdRaw = args.optString("command", "").trim().uppercase()
    val task = pendingTasks[taskId] ?: return JSONObject().put("status", "task_not_found")
    return when (cmdRaw) {
      "CANCEL", "REJECT" -> {
        pendingTasks.remove(taskId)
        JSONObject().put("status", "CANCELLED")
      }
      "STATUS" -> JSONObject().put("status", "WAITING_FOR_CONFIRMATION").put("contact", task.contactName)
      "CONFIRM" -> {
        if (!hasRecentUserAffirmation()) {
          return JSONObject().put("status", "confirm_requires_explicit_user_yes")
        }
        pendingTasks.remove(taskId)
        val opened = CommIntents.openWhatsAppComposer(ctx, task.phoneNumber, task.message)
        if (!opened) return JSONObject().put("status", "failed")
        val service = NovaAccessibilityService.instance
        if (service != null && NovaAccessibilityService.isEnabled(ctx)) {
          repeat(10) {
            delay(400L)
            service.tapText("Continue to chat")
            if (service.tapText("Send")) {
              return JSONObject().put("status", "sent").put("contact", task.contactName)
            }
          }
        }
        JSONObject().put("status", "composer_opened").put("contact", task.contactName)
      }
      else -> JSONObject().put("status", "invalid_command")
    }
  }

  private fun hasRecentUserAffirmation(): Boolean {
    val lastUser = ConversationMemory.shared.snapshot()
      .lastOrNull { it.role == TurnRole.USER }?.text?.lowercase()?.trim()
      ?: return false
    val affirmatives = listOf("yes", "yeah", "yep", "haan", "ha", "kar do", "bhej do", "post", "confirm", "ok", "okay", "sure", "theek hai")
    return affirmatives.any { lastUser.contains(it) }
  }
}
