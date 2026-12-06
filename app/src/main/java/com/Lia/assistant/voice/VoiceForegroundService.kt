package com.Lia.assistant.voice

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.Lia.assistant.MainActivity
import com.Lia.assistant.R
import com.Lia.assistant.data.AssistantBrand
import com.Lia.assistant.data.NovaPreferences
import com.Lia.assistant.ui.fx.OverlayEdgeGlowController

class VoiceForegroundService : Service() {
  override fun onBind(intent: Intent?): IBinder? = null

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    if (intent?.action == ACTION_STOP) {
      VoiceSessionManager.stop()
      OverlayEdgeGlowController.hide(this)
      stopForeground(STOP_FOREGROUND_REMOVE)
      stopSelf()
      return START_NOT_STICKY
    }

    val name = NovaPreferences.getString(
      this,
      NovaPreferences.Keys.ASSISTANT_NAME,
      AssistantBrand.NAME,
    ).ifBlank { AssistantBrand.NAME }

    ensureChannel(name)
    val notification = buildNotification(name)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
    } else {
      startForeground(NOTIFICATION_ID, notification)
    }

    VoiceSessionManager.start(applicationContext)
    OverlayEdgeGlowController.show(applicationContext)
    return START_STICKY
  }

  override fun onDestroy() {
    OverlayEdgeGlowController.hide(this)
    super.onDestroy()
  }

  private fun ensureChannel(assistantName: String) {
    val nm = getSystemService(NotificationManager::class.java) ?: return
    val channel = NotificationChannel(
      CHANNEL_ID,
      "$assistantName voice session",
      NotificationManager.IMPORTANCE_LOW,
    ).apply {
      description = "Active voice conversation with $assistantName"
      setShowBadge(false)
    }
    nm.createNotificationChannel(channel)
  }

  private fun buildNotification(assistantName: String): Notification {
    val openIntent = Intent(this, MainActivity::class.java).apply {
      addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
    }
    val openPending = PendingIntent.getActivity(
      this,
      1,
      openIntent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    val stopIntent = Intent(this, VoiceForegroundService::class.java).apply {
      action = ACTION_STOP
    }
    val stopPending = PendingIntent.getService(
      this,
      2,
      stopIntent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    return NotificationCompat.Builder(this, CHANNEL_ID)
      .setSmallIcon(R.mipmap.ic_launcher)
      .setContentTitle("$assistantName is listening")
      .setContentText("Tap to return to voice mode")
      .setContentIntent(openPending)
      .setOngoing(true)
      .addAction(0, "Stop", stopPending)
      .build()
  }

  companion object {
    const val CHANNEL_ID = "lia_voice_session"
    const val NOTIFICATION_ID = 4101
    const val ACTION_STOP = "com.Lia.assistant.action.STOP_VOICE_SESSION"

    fun start(ctx: Context) {
      val intent = Intent(ctx, VoiceForegroundService::class.java)
      ctx.startForegroundService(intent)
    }

    fun stop(ctx: Context) {
      val intent = Intent(ctx, VoiceForegroundService::class.java).apply {
        action = ACTION_STOP
      }
      ctx.startService(intent)
    }
  }
}
