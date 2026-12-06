package com.Lia.assistant.action

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.core.content.ContextCompat

object CommIntents {
  fun callOrDial(ctx: Context, phoneNumber: String): String {
    val cleanNumber = phoneNumber.trim()
    val hasCallPerm = ContextCompat.checkSelfPermission(
      ctx,
      Manifest.permission.CALL_PHONE,
    ) == PackageManager.PERMISSION_GRANTED

    val action = if (hasCallPerm) Intent.ACTION_CALL else Intent.ACTION_DIAL
    val intent = Intent(action, Uri.parse("tel:${Uri.encode(cleanNumber)}")).apply {
      addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    return try {
      ctx.startActivity(intent)
      if (hasCallPerm) "calling" else "dialer_opened_no_permission"
    } catch (_: SecurityException) {
      val dialIntent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode(cleanNumber)}")).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
      try {
        ctx.startActivity(dialIntent)
        "dialer_opened_no_permission"
      } catch (_: Throwable) {
        "failed"
      }
    } catch (_: ActivityNotFoundException) {
      "failed"
    }
  }

  fun openSmsComposer(ctx: Context, phoneNumber: String, message: String): Boolean {
    val uri = Uri.parse("smsto:${Uri.encode(phoneNumber.trim())}")
    val intent = Intent(Intent.ACTION_SENDTO, uri).apply {
      putExtra("sms_body", message)
      addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    return try {
      ctx.startActivity(intent)
      true
    } catch (_: Throwable) {
      false
    }
  }

  fun openWhatsAppComposer(ctx: Context, phoneNumber: String, message: String): Boolean {
    val digits = phoneNumber.filter { it.isDigit() }
    val encodedText = Uri.encode(message)
    val waUri = Uri.parse("https://wa.me/$digits?text=$encodedText")
    val pkg = findWhatsAppPackage(ctx)
    val intent = Intent(Intent.ACTION_VIEW, waUri).apply {
      if (pkg != null) setPackage(pkg)
      addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    return try {
      ctx.startActivity(intent)
      true
    } catch (_: Throwable) {
      if (pkg != null) {
        val fallback = Intent(Intent.ACTION_VIEW, waUri).apply {
          addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
          ctx.startActivity(fallback)
          true
        } catch (_: Throwable) {
          false
        }
      } else {
        false
      }
    }
  }

  fun findWhatsAppPackage(ctx: Context): String? {
    val pm = ctx.packageManager
    for (pkg in listOf("com.whatsapp", "com.whatsapp.w4b")) {
      try {
        pm.getPackageInfo(pkg, 0)
        return pkg
      } catch (_: PackageManager.NameNotFoundException) {
      }
    }
    return null
  }
}
