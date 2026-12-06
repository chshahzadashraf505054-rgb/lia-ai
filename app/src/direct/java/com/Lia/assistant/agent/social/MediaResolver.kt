package com.Lia.assistant.agent.social

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import java.util.Collections

object MediaResolver {
  private val sharedUris = Collections.synchronizedSet(LinkedHashSet<String>())

  fun registerSharedUri(uri: String) {
    val clean = uri.trim()
    if (clean.startsWith("content://")) {
      sharedUris.add(clean)
    }
  }

  fun isValidSharedUri(uri: String): Boolean {
    val clean = uri.trim()
    return clean.startsWith("content://") && sharedUris.contains(clean)
  }

  fun latestSharedUri(): String? = synchronized(sharedUris) {
    sharedUris.lastOrNull()
  }

  fun clearForTests() {
    sharedUris.clear()
  }
}

class ShareToLiaActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    val uri: Uri? = if (intent?.action == Intent.ACTION_SEND) {
      @Suppress("DEPRECATION")
      intent.getParcelableExtra(Intent.EXTRA_STREAM)
    } else {
      null
    }
    uri?.toString()?.let { MediaResolver.registerSharedUri(it) }
    finish()
  }
}
