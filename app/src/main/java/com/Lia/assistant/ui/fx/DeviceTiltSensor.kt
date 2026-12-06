package com.Lia.assistant.ui.fx

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

@Composable
fun rememberDeviceTilt(enabled: Boolean): State<Pair<Float, Float>> {
  val context = LocalContext.current
  val tiltState = remember { mutableStateOf(0f to 0f) }

  DisposableEffect(context, enabled) {
    if (!enabled) {
      tiltState.value = 0f to 0f
      return@DisposableEffect onDispose {}
    }

    val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    val accel = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    if (sensorManager == null || accel == null) {
      return@DisposableEffect onDispose {}
    }

    var smoothX = 0f
    var smoothY = 0f
    val alpha = 0.14f

    val listener = object : SensorEventListener {
      override fun onSensorChanged(event: SensorEvent) {
        val rawX = (event.values.getOrNull(0) ?: 0f) / 9.81f
        val rawY = (event.values.getOrNull(1) ?: 0f) / 9.81f
        val normX = (-rawX).coerceIn(-1f, 1f)
        val normY = (rawY - 0.35f).coerceIn(-1f, 1f)
        smoothX += alpha * (normX - smoothX)
        smoothY += alpha * (normY - smoothY)
        tiltState.value = smoothX to smoothY
      }

      override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
    }

    sensorManager.registerListener(listener, accel, SensorManager.SENSOR_DELAY_GAME)
    onDispose {
      sensorManager.unregisterListener(listener)
    }
  }

  return tiltState
}
