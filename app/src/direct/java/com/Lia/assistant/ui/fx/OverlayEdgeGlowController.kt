package com.Lia.assistant.ui.fx

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.View
import android.view.WindowManager
import com.Lia.assistant.ui.components.NovaOrbState
import com.Lia.assistant.voice.VoiceSessionManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

object OverlayEdgeGlowController {
  private val mainHandler = Handler(Looper.getMainLooper())
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

  private var overlayView: EdgeGlowOverlayView? = null
  private var collectJob: Job? = null

  fun show(ctx: Context) {
    val appCtx = ctx.applicationContext
    if (!Settings.canDrawOverlays(appCtx)) return

    mainHandler.post {
      if (overlayView != null) return@post
      val wm = appCtx.getSystemService(Context.WINDOW_SERVICE) as? WindowManager ?: return@post
      val view = EdgeGlowOverlayView(appCtx)
      val params = WindowManager.LayoutParams(
        WindowManager.LayoutParams.MATCH_PARENT,
        WindowManager.LayoutParams.MATCH_PARENT,
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
          WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
          WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
          WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
        PixelFormat.TRANSLUCENT,
      )
      try {
        wm.addView(view, params)
        overlayView = view
        collectJob?.cancel()
        collectJob = scope.launch {
          combine(VoiceSessionManager.state, VoiceSessionManager.amplitude) { state, amp ->
            state to amp
          }.collect { (state, amp) ->
            view.updateState(state, amp)
          }
        }
      } catch (_: Throwable) {
        overlayView = null
      }
    }
  }

  fun hide(ctx: Context) {
    val appCtx = ctx.applicationContext
    mainHandler.post {
      collectJob?.cancel()
      collectJob = null
      val view = overlayView ?: return@post
      overlayView = null
      val wm = appCtx.getSystemService(Context.WINDOW_SERVICE) as? WindowManager ?: return@post
      try {
        wm.removeViewImmediate(view)
      } catch (_: Throwable) {
      }
    }
  }
}

private class EdgeGlowOverlayView(context: Context) : View(context) {
  private val density = resources.displayMetrics.density
  private val strokeWidthPx = 26f * density
  private val innerStrokePx = 3f * density
  private val outerRect = RectF()
  private val innerRect = RectF()

  private var orbState = NovaOrbState.IDLE
  private var amplitude = 0f

  private val outerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    style = Paint.Style.STROKE
    strokeWidth = strokeWidthPx
  }
  private val innerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    style = Paint.Style.STROKE
    strokeWidth = innerStrokePx
  }

  fun updateState(state: NovaOrbState, amp: Float) {
    orbState = state
    amplitude = amp.coerceIn(0f, 1f)
    invalidate()
  }

  override fun onDraw(canvas: Canvas) {
    super.onDraw(canvas)
    val baseColor = when (orbState) {
      NovaOrbState.SPEAKING -> 0xFFFF6FAE.toInt()
      NovaOrbState.ERROR -> 0xFFFF7A85.toInt()
      else -> 0xFF8B5CF6.toInt()
    }
    val rgb = baseColor and 0x00FFFFFF
    val outerAlpha = ((0.28f + amplitude * 0.30f).coerceIn(0.18f, 0.65f) * 255).toInt()
    val innerAlpha = ((0.65f + amplitude * 0.30f).coerceIn(0.45f, 0.95f) * 255).toInt()

    outerPaint.color = (outerAlpha shl 24) or rgb
    innerPaint.color = (innerAlpha shl 24) or rgb

    val halfOuter = strokeWidthPx * 0.25f
    outerRect.set(halfOuter, halfOuter, width - halfOuter, height - halfOuter)
    canvas.drawRoundRect(outerRect, 24f * density, 24f * density, outerPaint)

    val halfInner = innerStrokePx * 0.5f
    innerRect.set(halfInner, halfInner, width - halfInner, height - halfInner)
    canvas.drawRoundRect(innerRect, 20f * density, 20f * density, innerPaint)
  }
}
