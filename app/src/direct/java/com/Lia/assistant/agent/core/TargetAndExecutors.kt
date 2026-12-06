package com.Lia.assistant.agent.core

object TargetResolver {
  fun resolve(obs: ScreenObservation, spec: TargetSpec): UiElement? {
    val filtered = obs.elements.filter { el ->
      if (spec.editableOnly && !el.editable) return@filter false
      if (spec.clickableOnly && !el.clickable) return@filter false
      true
    }

    spec.viewIdContains?.let { vid ->
      val match = filtered.firstOrNull { it.viewId.contains(vid, ignoreCase = true) }
      if (match != null) return match
    }

    spec.textEquals?.let { exact ->
      val match = filtered.firstOrNull {
        it.text.trim().equals(exact, ignoreCase = true) ||
          it.contentDescription.trim().equals(exact, ignoreCase = true)
      }
      if (match != null) return match
    }

    spec.contentDescContains?.let { desc ->
      val match = filtered.firstOrNull { it.contentDescription.contains(desc, ignoreCase = true) }
      if (match != null) return match
    }

    spec.textContains?.let { sub ->
      val match = filtered.firstOrNull {
        it.text.contains(sub, ignoreCase = true) ||
          it.contentDescription.contains(sub, ignoreCase = true)
      }
      if (match != null) return match
    }

    if (spec.editableOnly &&
      spec.textEquals == null &&
      spec.textContains == null &&
      spec.contentDescContains == null &&
      spec.viewIdContains == null
    ) {
      return filtered.firstOrNull { it.focused } ?: filtered.firstOrNull()
    }

    return null
  }
}

object BlockerDetector {
  fun detect(obs: ScreenObservation): Blocker? {
    val pkg = obs.packageName.lowercase()
    if (pkg.contains("permissioncontroller")) {
      return Blocker.PERMISSION_PROMPT
    }

    val combined = obs.elements.joinToString(" | ") {
      "${it.text} ${it.contentDescription} ${it.viewId}".lowercase()
    }

    return when {
      combined.contains("captcha") ||
        combined.contains("not a robot") ||
        combined.contains("verify you're human") -> Blocker.CAPTCHA

      combined.contains("two-factor") ||
        combined.contains("2fa") ||
        combined.contains("enter confirmation code") ||
        combined.contains("otp") -> Blocker.TWO_FACTOR

      combined.contains("security check") ||
        combined.contains("suspicious activity") ||
        combined.contains("account temporarily locked") -> Blocker.SECURITY_CHECK

      (combined.contains("log in") || combined.contains("sign in")) &&
        combined.contains("password") -> Blocker.LOGIN

      else -> null
    }
  }
}

class UiActionExecutor(
  private val driver: ScreenDriver,
  private val observer: ScreenObserver,
) {
  fun tapTarget(
    obs: ScreenObservation,
    spec: TargetSpec,
    expectation: ActionExpectation? = null,
  ): ActionResult {
    if (!observer.isFresh(obs)) {
      return ActionResult.Failed(FailureReason.STALE_OBSERVATION, "Observation outdated before tap")
    }
    BlockerDetector.detect(obs)?.let { blocker ->
      return ActionResult.Blocked(blocker, "Blocked by $blocker")
    }

    val element = TargetResolver.resolve(obs, spec)
      ?: return ActionResult.Failed(FailureReason.ELEMENT_NOT_FOUND, "Target not found: $spec")

    val outcome = driver.clickElement(obs, element)
    return when (outcome.status) {
      DriverStatus.STALE -> ActionResult.Failed(FailureReason.STALE_OBSERVATION, outcome.detail)
      DriverStatus.NOT_FOUND -> ActionResult.Failed(FailureReason.ELEMENT_NOT_FOUND, outcome.detail)
      DriverStatus.UNSUPPORTED -> ActionResult.Failed(FailureReason.UNSUPPORTED, outcome.detail)
      DriverStatus.FAILED -> ActionResult.Failed(FailureReason.ACTION_FAILED, outcome.detail)
      DriverStatus.OK -> {
        val after = observer.observe()
        if (after != null) {
          BlockerDetector.detect(after)?.let { blocker ->
            return ActionResult.Blocked(blocker, "Post-action blocker: $blocker")
          }
          if (expectation != null && !verifyExpectation(after, expectation)) {
            return ActionResult.Failed(FailureReason.VERIFICATION_FAILED, "Post-tap expectation unmet")
          }
        }
        ActionResult.Success(outcome.method ?: ActionMethod.ACCESSIBILITY_CLICK, after)
      }
    }
  }

  private fun verifyExpectation(obs: ScreenObservation, exp: ActionExpectation): Boolean {
    exp.packageChangedTo?.let { pkg ->
      if (!obs.packageName.equals(pkg, ignoreCase = true)) return false
    }
    exp.targetGone?.let { goneSpec ->
      if (TargetResolver.resolve(obs, goneSpec) != null) return false
    }
    exp.textPresent?.let { expectedText ->
      val found = obs.elements.any {
        it.text.contains(expectedText, ignoreCase = true) ||
          it.contentDescription.contains(expectedText, ignoreCase = true)
      }
      if (!found) return false
    }
    return true
  }
}

class TextInputExecutor(
  private val driver: ScreenDriver,
  private val observer: ScreenObserver,
) {
  fun enterText(
    obs: ScreenObservation,
    spec: TargetSpec,
    text: String,
  ): ActionResult {
    if (!observer.isFresh(obs)) {
      return ActionResult.Failed(FailureReason.STALE_OBSERVATION, "Observation outdated before typing")
    }
    BlockerDetector.detect(obs)?.let { blocker ->
      return ActionResult.Blocked(blocker, "Blocked by $blocker")
    }

    val element = TargetResolver.resolve(obs, spec)
      ?: return ActionResult.Failed(FailureReason.ELEMENT_NOT_FOUND, "Input field not found")

    val outcome = driver.setText(obs, element, text)
    return when (outcome.status) {
      DriverStatus.STALE -> ActionResult.Failed(FailureReason.STALE_OBSERVATION)
      DriverStatus.NOT_FOUND -> ActionResult.Failed(FailureReason.ELEMENT_NOT_FOUND)
      DriverStatus.UNSUPPORTED -> ActionResult.Failed(FailureReason.UNSUPPORTED)
      DriverStatus.FAILED -> ActionResult.Failed(FailureReason.ACTION_FAILED)
      DriverStatus.OK -> {
        val after = observer.observe()
        if (after != null && text.isNotBlank()) {
          val verified = after.elements.any {
            it.text.contains(text, ignoreCase = true)
          }
          if (!verified) {
            return ActionResult.Failed(FailureReason.VERIFICATION_FAILED, "Typed text not reflected in UI")
          }
        }
        ActionResult.Success(ActionMethod.SET_TEXT, after)
      }
    }
  }
}
