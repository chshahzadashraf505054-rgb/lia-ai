package com.Lia.assistant

import android.content.Context
import com.Lia.assistant.agent.whatsapp.WhatsAppAgent

object FlavorRuntime {
  fun init(ctx: Context) {
    WhatsAppAgent.ensureInitialized()
  }
}
