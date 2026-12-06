package com.Lia.assistant.agent.social

import com.Lia.assistant.agent.core.Blocker
import com.Lia.assistant.agent.core.TargetSpec
import org.json.JSONObject

enum class Platform(val packageName: String) {
  INSTAGRAM("com.instagram.android"),
  FACEBOOK("com.facebook.katana"),
}

enum class SocialAction {
  CREATE_POST,
  CREATE_REEL,
  CREATE_STORY,
  TEXT_POST,
}

enum class TaskMode {
  PUBLISH,
  DRAFT,
}

enum class TaskStatus {
  RUNNING,
  WAITING_FOR_CONFIRMATION,
  WAITING_FOR_USER,
  COMPLETED,
  SUBMITTED_UNVERIFIED,
  FAILED,
  CANCELLED,
}

enum class ControlCommand {
  CONFIRM,
  REJECT,
  RESUME,
  CANCEL,
  STATUS,
}

data class PlanStep(
  val id: String,
  val label: String,
  val target: TargetSpec? = null,
  val textInput: String? = null,
  val irreversible: Boolean = false,
)

data class TaskReport(
  val taskId: String,
  val status: TaskStatus,
  val state: AgentState,
  val message: String,
  val blocker: Blocker? = null,
  val history: List<AgentState> = emptyList(),
)

data class SocialTaskRequest(
  val platform: Platform,
  val action: SocialAction,
  val mediaUri: String?,
  val caption: String,
  val mode: TaskMode,
  val targetAccount: String?,
) {
  companion object {
    sealed interface ParseResult {
      data class Valid(val request: SocialTaskRequest) : ParseResult
      data class Invalid(val error: String) : ParseResult
    }

    fun parse(args: JSONObject): ParseResult {
      val platformRaw = args.optString("platform", "").trim().uppercase()
      val platform = Platform.entries.firstOrNull { it.name == platformRaw }
        ?: return ParseResult.Invalid("Unsupported or missing platform: '$platformRaw'")

      val actionRaw = args.optString("action", "").trim().uppercase()
      val action = SocialAction.entries.firstOrNull { it.name == actionRaw }
        ?: return ParseResult.Invalid("Unsupported or missing action: '$actionRaw'")

      val modeRaw = args.optString("mode", "").trim().uppercase()
      val mode = TaskMode.entries.firstOrNull { it.name == modeRaw }
        ?: return ParseResult.Invalid("Unsupported or missing mode: '$modeRaw'")

      val mediaUri = args.optString("media_uri", "").trim().takeIf { it.isNotEmpty() }
      val caption = args.optString("caption", "").trim()
      val targetAccount = args.optString("target_account", "").trim().takeIf { it.isNotEmpty() }

      if (action == SocialAction.TEXT_POST && platform != Platform.FACEBOOK) {
        return ParseResult.Invalid("TEXT_POST is only supported on FACEBOOK")
      }
      if (action == SocialAction.TEXT_POST && caption.isBlank()) {
        return ParseResult.Invalid("TEXT_POST requires a non-empty caption")
      }
      if (action != SocialAction.TEXT_POST && mediaUri == null) {
        return ParseResult.Invalid("$action requires a shared content:// media_uri")
      }
      if (mediaUri != null && !MediaResolver.isValidSharedUri(mediaUri)) {
        return ParseResult.Invalid("media_uri must be a content:// URI shared to Lia via ShareToLiaActivity")
      }

      return ParseResult.Valid(
        SocialTaskRequest(
          platform = platform,
          action = action,
          mediaUri = mediaUri,
          caption = caption,
          mode = mode,
          targetAccount = targetAccount,
        ),
      )
    }
  }
}
