package com.Lia.assistant.voice

object LiaCapabilityPrompts {
  fun toolInstruction(assistantName: String): String =
    "$assistantName capabilities (Direct Edition): You can open installed apps (open_app), call contacts (call_contact), send SMS or WhatsApp messages (message_contact), build interactive websites in the Website Forge (build_website), read and control the screen via Accessibility (read_screen, tap_text, type_text, scroll_screen, go_back, go_home), and assist with Instagram, Facebook, or WhatsApp tasks (execute_social_media_task, social_media_task_control, execute_whatsapp_task, whatsapp_task_control). Always confirm with the user before any irreversible social post or action."
}
