package com.Lia.assistant

import com.Lia.assistant.voice.LiaCapabilityPrompts
import com.Lia.assistant.voice.LiaToolCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class PlayFlavorPolicyTest {
  @Test
  fun playFlavorToolCatalogExcludesAccessibilitySocialAndWhatsAppAutomation() {
    val decls = LiaToolCatalog.declarations()
    val names = (0 until decls.length()).map { decls.getJSONObject(it).getString("name") }.toSet()

    assertEquals(
      setOf("open_app", "call_contact", "message_contact", "build_website"),
      names,
    )
    assertFalse("read_screen" in names)
    assertFalse("tap_text" in names)
    assertFalse("execute_social_media_task" in names)
    assertFalse("execute_whatsapp_task" in names)
  }

  @Test
  fun playCapabilityPromptNeverClaimsScreenControlOrAutoSend() {
    val prompt = LiaCapabilityPrompts.toolInstruction("Lia").lowercase()
    assertFalse(prompt.contains("read_screen"))
    assertFalse(prompt.contains("accessibility"))
  }
}
