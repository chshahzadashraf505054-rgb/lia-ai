package com.Lia.assistant.agent.core

enum class ExecPhase {
  OBSERVE,
  RESOLVE,
  VALIDATE,
  EXECUTE,
  WAIT,
  VERIFY,
  CONFIRM,
  USER_INTERVENTION,
}

enum class ActionMethod {
  ACCESSIBILITY_CLICK,
  GESTURE_ON_ELEMENT_BOUNDS,
  VISION_TAP,
  SET_TEXT,
}

enum class Blocker {
  LOGIN,
  CAPTCHA,
  TWO_FACTOR,
  SECURITY_CHECK,
  PERMISSION_PROMPT,
}

enum class FailureReason {
  ELEMENT_NOT_FOUND,
  STALE_OBSERVATION,
  ACTION_FAILED,
  VERIFICATION_FAILED,
  TIMEOUT,
  UNSUPPORTED,
  INVALID_REQUEST,
  USER_REJECTED,
  CONTACT_AMBIGUOUS,
  NO_PERMISSION,
}

data class UiBounds(
  val left: Int,
  val top: Int,
  val right: Int,
  val bottom: Int,
) {
  val centerX: Float get() = (left + right) / 2f
  val centerY: Float get() = (top + bottom) / 2f
  val isEmpty: Boolean get() = right <= left || bottom <= top
}

data class UiElement(
  val id: String,
  val className: String = "",
  val text: String = "",
  val contentDescription: String = "",
  val viewId: String = "",
  val bounds: UiBounds = UiBounds(0, 0, 0, 0),
  val clickable: Boolean = false,
  val editable: Boolean = false,
  val scrollable: Boolean = false,
  val focused: Boolean = false,
) {
  val label: String get() = text.ifBlank { contentDescription }.trim()
}

data class ScreenObservation(
  val observationId: Long,
  val packageName: String,
  val windowClass: String,
  val elements: List<UiElement>,
  val screenWidth: Int,
  val screenHeight: Int,
  val windowStamp: Long,
)

data class CapturedScreen(
  val packageName: String,
  val windowClass: String,
  val elements: List<UiElement>,
  val screenWidth: Int,
  val screenHeight: Int,
  val windowStamp: Long,
)

data class TargetSpec(
  val textEquals: String? = null,
  val textContains: String? = null,
  val contentDescContains: String? = null,
  val viewIdContains: String? = null,
  val editableOnly: Boolean = false,
  val clickableOnly: Boolean = false,
)

data class ActionExpectation(
  val targetGone: TargetSpec? = null,
  val textPresent: String? = null,
  val packageChangedTo: String? = null,
)

sealed interface ActionResult {
  data class Success(
    val method: ActionMethod,
    val observation: ScreenObservation? = null,
  ) : ActionResult

  data class Failed(
    val reason: FailureReason,
    val detail: String = "",
  ) : ActionResult

  data class Blocked(
    val blocker: Blocker,
    val detail: String = "",
  ) : ActionResult
}
