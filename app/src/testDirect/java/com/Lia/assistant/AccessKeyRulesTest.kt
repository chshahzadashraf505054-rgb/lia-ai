package com.Lia.assistant

import com.Lia.assistant.license.AccessKeyRules
import com.Lia.assistant.license.LicenseRuleInput
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AccessKeyRulesTest {
  @Test
  fun missingKeyBlockedExpiredAndActiveAreEvaluatedCorrectly() {
    val now = 1_700_000_000_000L

    val noKey = AccessKeyRules.evaluate(
      LicenseRuleInput(plan = "Pro", expiresAtMs = null, blocked = false, hasKey = false),
      now,
    )
    assertFalse(noKey.active)

    val blocked = AccessKeyRules.evaluate(
      LicenseRuleInput(plan = "Pro", expiresAtMs = now + 100_000L, blocked = true, hasKey = true),
      now,
    )
    assertFalse(blocked.active)
    assertTrue(blocked.blocked)

    val expired = AccessKeyRules.evaluate(
      LicenseRuleInput(plan = "Pro", expiresAtMs = now - 10L, blocked = false, hasKey = true),
      now,
    )
    assertFalse(expired.active)
    assertTrue(expired.expired)

    val active = AccessKeyRules.evaluate(
      LicenseRuleInput(plan = "Pro", expiresAtMs = now + 86_400_000L, blocked = false, hasKey = true),
      now,
    )
    assertTrue(active.active)
    assertTrue(active.statusText.contains("Pro"))
  }
}
