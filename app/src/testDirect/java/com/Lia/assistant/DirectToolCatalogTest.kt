package com.Lia.assistant

import com.Lia.assistant.voice.LiaToolCatalog
import org.junit.Assert.assertTrue
import org.junit.Test

class DirectToolCatalogTest {
  @Test
  fun directFlavorExposesScreenControlSocialAndWhatsAppTools() {
    val decls = LiaToolCatalog.declarations()
    val names = (0 until decls.length()).map { decls.getJSONObject(it).getString("name") }.toSet()

    assertTrue("open_app" in names)
    assertTrue("call_contact" in names)
    assertTrue("message_contact" in names)
    assertTrue("build_website" in names)
    assertTrue("read_screen" in names)
    assertTrue("tap_text" in names)
    assertTrue("execute_social_media_task" in names)
    assertTrue("execute_whatsapp_task" in names)
  }
}
