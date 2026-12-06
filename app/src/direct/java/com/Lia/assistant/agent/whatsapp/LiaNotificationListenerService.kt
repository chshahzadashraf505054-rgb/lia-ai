package com.Lia.assistant.agent.whatsapp

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import java.util.Collections

data class UnreadWhatsAppMessage(
  val sender: String,
  val preview: String,
  val timestampMs: Long,
  val packageName: String,
)

object UnreadWhatsAppStore {
  private val messages = Collections.synchronizedList(mutableListOf<UnreadWhatsAppMessage>())

  fun record(msg: UnreadWhatsAppMessage) {
    messages.add(0, msg)
    if (messages.size > 30) {
      messages.removeAt(messages.lastIndex)
    }
  }

  fun listUnread(): List<UnreadWhatsAppMessage> = synchronized(messages) {
    messages.toList()
  }

  fun clear() {
    messages.clear()
  }
}

class LiaNotificationListenerService : NotificationListenerService() {
  override fun onNotificationPosted(sbn: StatusBarNotification?) {
    val item = sbn ?: return
    val pkg = item.packageName ?: return
    if (pkg != "com.whatsapp" && pkg != "com.whatsapp.w4b") return
    val extras = item.notification?.extras ?: return
    val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
    val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
    if (title.isNotEmpty() && text.isNotEmpty()) {
      UnreadWhatsAppStore.record(
        UnreadWhatsAppMessage(
          sender = title,
          preview = text,
          timestampMs = item.postTime,
          packageName = pkg,
        ),
      )
    }
  }
}
