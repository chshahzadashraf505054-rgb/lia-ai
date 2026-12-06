package com.Lia.assistant.ui.screens.forge

import android.app.ActivityManager
import android.content.Context
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.webkit.WebViewAssetLoader
import com.Lia.assistant.forge.ForgePhase
import com.Lia.assistant.forge.ForgeUiState
import com.Lia.assistant.ui.theme.LocalNovaColors
import com.Lia.assistant.ui.theme.LocalNovaReducedMotion
import kotlinx.coroutines.delay
import org.json.JSONArray
import org.json.JSONObject

private class ForgeJsBridge(
  private val onReadyCb: () -> Unit,
  private val onRevealFinishedCb: () -> Unit,
  private val onWebGLFailedCb: (String) -> Unit,
  private val onPauseCb: () -> Unit,
  private val onResumeCb: () -> Unit,
) {
  @JavascriptInterface
  fun onReady() {
    onReadyCb()
  }

  @JavascriptInterface
  fun onRevealFinished() {
    onRevealFinishedCb()
  }

  @JavascriptInterface
  fun onWebGLFailed(reason: String) {
    onWebGLFailedCb(reason)
  }

  @JavascriptInterface
  fun onPause() {
    onPauseCb()
  }

  @JavascriptInterface
  fun onResume() {
    onResumeCb()
  }
}

@Composable
fun ForgeWebGlScene(
  state: ForgeUiState,
  triggerReveal: Boolean,
  onRevealFinished: () -> Unit,
  onWebGLFailed: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val ctx = LocalContext.current
  val colors = LocalNovaColors.current
  val reducedMotion = LocalNovaReducedMotion.current
  val lifecycleOwner = LocalLifecycleOwner.current

  val currentOnRevealFinished by rememberUpdatedState(onRevealFinished)
  val currentOnWebGLFailed by rememberUpdatedState(onWebGLFailed)

  var sceneReady by remember { mutableStateOf(false) }
  var webViewRef by remember { mutableStateOf<WebView?>(null) }
  var lastSentKey by remember { mutableStateOf("") }
  var revealSent by remember { mutableStateOf(false) }
  var failureSent by remember { mutableStateOf(false) }

  val isLowRam = remember(ctx) {
    val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
    am?.isLowRamDevice == true
  }

  val assetLoader = remember(ctx) {
    WebViewAssetLoader.Builder()
      .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(ctx))
      .build()
  }

  val bgArgb = colors.background.toArgb()

  // NOTE: AndroidView MUST NOT be wrapped in AnimatedVisibility or graphicsLayer.
  AndroidView(
    modifier = modifier,
    factory = { context ->
      WebView(context).apply {
        layoutParams = ViewGroup.LayoutParams(
          ViewGroup.LayoutParams.MATCH_PARENT,
          ViewGroup.LayoutParams.MATCH_PARENT,
        )
        setBackgroundColor(bgArgb)

        settings.apply {
          javaScriptEnabled = true
          domStorageEnabled = false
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

        val bridge = ForgeJsBridge(
          onReadyCb = {
            post {
              sceneReady = true
              evaluateJavascript("window.Forge && window.Forge.setReducedMotion(${reducedMotion});", null)
            }
          },
          onRevealFinishedCb = {
            post { currentOnRevealFinished() }
          },
          onWebGLFailedCb = {
            post { currentOnWebGLFailed() }
          },
          onPauseCb = {
            post { onPause() }
          },
          onResumeCb = {
            post { onResume() }
          },
        )
        addJavascriptInterface(bridge, "ForgeBridge")

        webViewClient = object : WebViewClient() {
          override fun shouldInterceptRequest(
            view: WebView?,
            request: WebResourceRequest?,
          ): WebResourceResponse? {
            val url = request?.url ?: return null
            return assetLoader.shouldInterceptRequest(url)
          }

          override fun shouldOverrideUrlLoading(
            view: WebView?,
            request: WebResourceRequest?,
          ): Boolean = true

          override fun onRenderProcessGone(
            view: WebView?,
            detail: RenderProcessGoneDetail?,
          ): Boolean {
            currentOnWebGLFailed()
            return true
          }
        }

        val themeJson = JSONObject().apply {
          put("lowRam", isLowRam)
        }.toString()
        val url = "https://appassets.androidplatform.net/assets/forge/forge.html"
        loadUrl(url)
        postDelayed({
          if (!sceneReady) {
            evaluateJavascript("window.Forge && window.Forge.init($themeJson);", null)
          }
        }, 400L)

        webViewRef = this
      }
    },
    update = { wv ->
      wv.setBackgroundColor(bgArgb)
    },
  )

  // Pause/resume WebView cleanly with Activity lifecycle
  DisposableEffect(lifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
      when (event) {
        Lifecycle.Event.ON_PAUSE -> webViewRef?.onPause()
        Lifecycle.Event.ON_RESUME -> webViewRef?.onResume()
        else -> Unit
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose {
      lifecycleOwner.lifecycle.removeObserver(observer)
      val wv = webViewRef
      webViewRef = null
      wv?.evaluateJavascript("window.Forge && window.Forge.dispose();", null)
      wv?.removeJavascriptInterface("ForgeBridge")
      wv?.stopLoading()
      wv?.destroy()
    }
  }

  // Push reducedMotion updates
  LaunchedEffect(sceneReady, reducedMotion) {
    if (sceneReady) {
      webViewRef?.evaluateJavascript("window.Forge && window.Forge.setReducedMotion($reducedMotion);", null)
    }
  }

  // Push state diffs every ~60 ms
  LaunchedEffect(sceneReady, state.buildId) {
    lastSentKey = ""
    revealSent = false
    failureSent = false
  }

  LaunchedEffect(sceneReady, state, triggerReveal) {
    if (!sceneReady) return@LaunchedEffect
    while (true) {
      val key = "${state.phase}|${state.stage.index}|${(state.progress * 200).toInt()}|${state.logSeq}|${state.sections.size}|${state.metrics.chars}"
      if (key != lastSentKey) {
        lastSentKey = key
        val payload = JSONObject().apply {
          put("phase", state.phase.name)
          put("stage", state.stage.index)
          put("progress", state.progress.toDouble())
          put("sections", JSONArray(state.sections))
          put("log", JSONArray(state.log.take(4)))
          put("logSeq", state.logSeq)
          put("chars", state.metrics.chars)
        }.toString()
        webViewRef?.evaluateJavascript("window.Forge && window.Forge.update($payload);", null)
      }

      if (state.phase == ForgePhase.FAILED && !failureSent) {
        failureSent = true
        webViewRef?.evaluateJavascript("window.Forge && window.Forge.triggerFailure();", null)
      }
      if (triggerReveal && !revealSent) {
        revealSent = true
        webViewRef?.evaluateJavascript("window.Forge && window.Forge.triggerReveal();", null)
      }
      delay(60L)
    }
  }
}
