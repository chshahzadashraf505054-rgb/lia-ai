package com.Lia.assistant.voice

object LiaCapabilityPrompts {
  fun toolInstruction(assistantName: String): String =
    "$assistantName capabilities (Google Play Edition): You can open installed apps (open_app), start phone calls (call_contact), open SMS or WhatsApp message composers for the user to send (message_contact), and build interactive websites in the Website Forge (build_website). Note: In this Google Play edition, you cannot read or control the device screen, cannot tap Send automatically, and cannot post to social media apps—never claim that you can."
}
