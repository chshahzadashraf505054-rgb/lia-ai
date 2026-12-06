package com.Lia.assistant.forge

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File

class WebsiteFileProvider : FileProvider() {
  companion object {
    fun uriFor(ctx: Context, file: File): Uri =
      getUriForFile(ctx, "${ctx.packageName}.websites.fileprovider", file)
  }
}
