package com.Lia.assistant.agent.core

import java.util.concurrent.atomic.AtomicLong

enum class DriverStatus {
  OK,
  FAILED,
  STALE,
  NOT_FOUND,
  UNSUPPORTED,
}

data class DriverOutcome(
  val status: DriverStatus,
  val method: ActionMethod? = null,
  val detail: String = "",
)

enum class ScrollDirection {
  UP,
  DOWN,
  LEFT,
  RIGHT,
}

interface ScreenDriver {
  fun capture(): CapturedScreen?
  fun clickElement(obs: ScreenObservation, element: UiElement): DriverOutcome
  fun gestureTap(x: Float, y: Float): DriverOutcome
  fun setText(obs: ScreenObservation, element: UiElement?, text: String): DriverOutcome
  fun scroll(direction: ScrollDirection): DriverOutcome
  fun back(): DriverOutcome
  fun home(): DriverOutcome
}

class ScreenObserver(private val driver: ScreenDriver) {
  private val idCounter = AtomicLong(0L)

  @Volatile
  var latestObservationId: Long = 0L
    private set

  fun observe(): ScreenObservation? {
    val cap = driver.capture() ?: return null
    val id = idCounter.incrementAndGet()
    latestObservationId = id
    return ScreenObservation(
      observationId = id,
      packageName = cap.packageName,
      windowClass = cap.windowClass,
      elements = cap.elements,
      screenWidth = cap.screenWidth,
      screenHeight = cap.screenHeight,
      windowStamp = cap.windowStamp,
    )
  }

  fun isFresh(obs: ScreenObservation): Boolean = obs.observationId == latestObservationId
}
