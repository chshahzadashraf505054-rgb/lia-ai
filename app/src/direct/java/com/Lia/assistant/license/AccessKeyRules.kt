package com.Lia.assistant.license

data class LicenseRuleInput(
  val plan: String,
  val expiresAtMs: Long?,
  val blocked: Boolean,
  val hasKey: Boolean,
)

data class LicenseEvaluation(
  val active: Boolean,
  val expired: Boolean,
  val blocked: Boolean,
  val statusText: String,
)

object AccessKeyRules {
  fun evaluate(input: LicenseRuleInput, nowMs: Long): LicenseEvaluation {
    if (!input.hasKey) {
      return LicenseEvaluation(
        active = false,
        expired = false,
        blocked = false,
        statusText = "Access key required",
      )
    }
    if (input.blocked) {
      return LicenseEvaluation(
        active = false,
        expired = false,
        blocked = true,
        statusText = "Access key blocked by administrator",
      )
    }
    if (input.expiresAtMs != null && input.expiresAtMs <= nowMs) {
      return LicenseEvaluation(
        active = false,
        expired = true,
        blocked = false,
        statusText = "Access key expired",
      )
    }
    val planName = input.plan.trim().ifEmpty { "Direct" }
    return LicenseEvaluation(
      active = true,
      expired = false,
      blocked = false,
      statusText = "Active ($planName)",
    )
  }
}
