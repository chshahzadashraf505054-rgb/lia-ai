package com.Lia.assistant.ui.screens.forge

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.view.ViewGroup
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.Lia.assistant.forge.ForgeController
import com.Lia.assistant.forge.ForgePhase
import com.Lia.assistant.forge.ForgeUiState
import kotlinx.coroutines.delay

@Composable
fun GeneratedSiteView(
  state: ForgeUiState,
  onSitePainted: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val ctx = LocalContext.current
  val currentOnSitePainted by rememberUpdatedState(onSitePainted)

  val isLowRam = remember(ctx) {
    val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
    am?.isLowRamDevice == true
  }

  var webViewRef by remember { mutableStateOf<WebView?>(null) }
  var lastPartialLength by remember { mutableIntStateOf(0) }
  var lastPartialRefreshMs by remember { mutableLongStateOf(0L) }
  var loadedFinalBuildId by remember { mutableLongStateOf(-1L) }
  var paintNotifiedForBuildId by remember { mutableLongStateOf(-1L) }

  AndroidView(
    modifier = modifier,
    factory = { context ->
      WebView(context).apply {
        layoutParams = ViewGroup.LayoutParams(
          ViewGroup.LayoutParams.MATCH_PARENT,
          ViewGroup.LayoutParams.MATCH_PARENT,
        )

        // Sandboxed preview: JS on, NO JavascriptInterface, no file/content/geo access, no mixed content
        settings.apply {
          javaScriptEnabled = true
          domStorageEnabled = true
          allowFileAccess = false
          allowContentAccess = false
          @Suppress("DEPRECATION")
          allowFileAccessFromFileURLs = false
          @Suppress("DEPRECATION")
          allowUniversalAccessFromFileURLs = false
          mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
          setGeolocationEnabled(false)
          useWideViewPort = true
          loadWithOverviewMode = true
        }

        webViewClient = object : WebViewClient() {
          override fun shouldOverrideUrlLoading(
            view: WebView?,
            request: WebResourceRequest?,
          ): Boolean {
            val uri = request?.url ?: return false
            val scheme = uri.scheme?.lowercase().orEmpty()
            if (scheme == "http" || scheme == "https" || scheme == "mailto" || scheme == "tel") {
              try {
                context.startActivity(
                  Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
              } catch (_: Exception) {
              }
              return true
            }
            return false
          }

          override fun onPageFinished(view: WebView?, url: String?) {
            super.onPageFinished(view, url)
            if (state.phase == ForgePhase.DONE && paintNotifiedForBuildId != state.buildId) {
              val bId = state.buildId
              view?.postVisualStateCallback(
                bId,
                object : WebView.VisualStateCallback() {
                  override fun onComplete(requestId: Long) {
                    if (paintNotifiedForBuildId != bId) {
                      paintNotifiedForBuildId = bId
                      currentOnSitePainted()
                    }
                  }
                },
              )
            }
          }
        }

        webViewRef = this
      }
    },
  )

  DisposableEffect(Unit) {
    onDispose {
      val wv = webViewRef
      webViewRef = null
      wv?.stopLoading()
      wv?.destroy()
    }
  }

  // Partial live pre-warm while building (skipped on low-RAM devices)
  LaunchedEffect(state.buildId, state.phase, state.metrics.chars, isLowRam) {
    val wv = webViewRef ?: return@LaunchedEffect
    if (state.phase == ForgePhase.BUILDING && !isLowRam) {
      val now = System.currentTimeMillis()
      val partial = ForgeController.partialHtml()
      if (partial.length >= 4096 &&
        partial.length - lastPartialLength >= 4096 &&
        now - lastPartialRefreshMs >= 1500L
      ) {
        lastPartialLength = partial.length
        lastPartialRefreshMs = now
        wv.loadDataWithBaseURL("https://localhost/", partial, "text/html", "utf-8", null)
      }
    }
  }

  // Load final HTML when DONE & guarantee paint callback within 2.5 s max
  LaunchedEffect(state.buildId, state.phase, state.file) {
    val wv = webViewRef ?: return@LaunchedEffect
    if (state.phase == ForgePhase.DONE && loadedFinalBuildId != state.buildId) {
      loadedFinalBuildId = state.buildId
      lastPartialLength = 0
      val html = state.file?.let { f ->
        if (f.exists()) runCatching { f.readText() }.getOrNull() else null
      } ?: ForgeController.partialHtml()

      if (html.isNotBlank()) {
        wv.loadDataWithBaseURL("https://localhost/", html, "text/html", "utf-8", null)
      }
      val expectedId = state.buildId
      delay(2500L)
      if (paintNotifiedForBuildId != expectedId) {
        paintNotifiedForBuildId = expectedId
        currentOnSitePainted()
      }
    }
  }
}
