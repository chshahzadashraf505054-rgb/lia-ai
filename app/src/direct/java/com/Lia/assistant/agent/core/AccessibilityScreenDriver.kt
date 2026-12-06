package com.Lia.assistant.agent.core

import android.graphics.Rect
import android.os.Bundle
import android.view.accessibility.AccessibilityNodeInfo
import com.Lia.assistant.action.NovaAccessibilityService

class AccessibilityScreenDriver : ScreenDriver {

  @Volatile
  private var currentWindowStamp: Long = 0L

  override fun capture(): CapturedScreen? {
    val service = NovaAccessibilityService.instance ?: return null
    val root = service.currentRoot() ?: return null
    val stamp = System.nanoTime()
    currentWindowStamp = stamp

    val pkg = root.packageName?.toString().orEmpty()
    val winClass = root.className?.toString().orEmpty()
    val elements = mutableListOf<UiElement>()
    val queue = ArrayDeque<AccessibilityNodeInfo>()
    queue.add(root)

    var index = 0
    while (queue.isNotEmpty() && elements.size < 160) {
      val node = queue.removeFirst()
      if (node.isVisibleToUser) {
        val rect = Rect()
        node.getBoundsInScreen(rect)
        elements += UiElement(
          id = "node_${index++}",
          className = node.className?.toString().orEmpty(),
          text = node.text?.toString().orEmpty(),
          contentDescription = node.contentDescription?.toString().orEmpty(),
          viewId = node.viewIdResourceName.orEmpty(),
          bounds = UiBounds(rect.left, rect.top, rect.right, rect.bottom),
          clickable = node.isClickable,
          editable = node.isEditable,
          scrollable = node.isScrollable,
          focused = node.isFocused,
        )
      }
      for (i in 0 until node.childCount) {
        node.getChild(i)?.let { queue.add(it) }
      }
    }

    val dm = service.resources.displayMetrics
    return CapturedScreen(
      packageName = pkg,
      windowClass = winClass,
      elements = elements,
      screenWidth = dm.widthPixels,
      screenHeight = dm.heightPixels,
      windowStamp = stamp,
    )
  }

  override fun clickElement(obs: ScreenObservation, element: UiElement): DriverOutcome {
    if (obs.windowStamp != currentWindowStamp) {
      return DriverOutcome(DriverStatus.STALE, detail = "Observation is stale")
    }
    val service = NovaAccessibilityService.instance
      ?: return DriverOutcome(DriverStatus.UNSUPPORTED, detail = "AccessibilityService unavailable")
    val root = service.currentRoot()
      ?: return DriverOutcome(DriverStatus.FAILED, detail = "No active window")

    val node = findMatchingNode(root, element)
    if (node != null) {
      var cur: AccessibilityNodeInfo? = node
      while (cur != null) {
        if (cur.isClickable && cur.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
          return DriverOutcome(DriverStatus.OK, ActionMethod.ACCESSIBILITY_CLICK)
        }
        cur = cur.parent
      }
    }

    if (!element.bounds.isEmpty) {
      val tapped = service.gestureTap(element.bounds.centerX, element.bounds.centerY)
      return if (tapped) {
        DriverOutcome(DriverStatus.OK, ActionMethod.GESTURE_ON_ELEMENT_BOUNDS)
      } else {
        DriverOutcome(DriverStatus.FAILED, ActionMethod.GESTURE_ON_ELEMENT_BOUNDS)
      }
    }
    return DriverOutcome(DriverStatus.NOT_FOUND)
  }

  override fun gestureTap(x: Float, y: Float): DriverOutcome {
    val service = NovaAccessibilityService.instance
      ?: return DriverOutcome(DriverStatus.UNSUPPORTED)
    return if (service.gestureTap(x, y)) {
      DriverOutcome(DriverStatus.OK, ActionMethod.VISION_TAP)
    } else {
      DriverOutcome(DriverStatus.FAILED, ActionMethod.VISION_TAP)
    }
  }

  override fun setText(obs: ScreenObservation, element: UiElement?, text: String): DriverOutcome {
    if (obs.windowStamp != currentWindowStamp) {
      return DriverOutcome(DriverStatus.STALE)
    }
    val service = NovaAccessibilityService.instance
      ?: return DriverOutcome(DriverStatus.UNSUPPORTED)
    val root = service.currentRoot() ?: return DriverOutcome(DriverStatus.FAILED)

    val targetNode = if (element != null) findMatchingNode(root, element) else null
    val resolved = targetNode ?: root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
    if (resolved != null && resolved.isEditable) {
      val bundle = Bundle().apply {
        putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
      }
      if (resolved.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, bundle)) {
        return DriverOutcome(DriverStatus.OK, ActionMethod.SET_TEXT)
      }
    }
    return if (service.typeText(text)) {
      DriverOutcome(DriverStatus.OK, ActionMethod.SET_TEXT)
    } else {
      DriverOutcome(DriverStatus.NOT_FOUND)
    }
  }

  override fun scroll(direction: ScrollDirection): DriverOutcome {
    val service = NovaAccessibilityService.instance
      ?: return DriverOutcome(DriverStatus.UNSUPPORTED)
    val dirStr = when (direction) {
      ScrollDirection.UP -> "up"
      ScrollDirection.DOWN -> "down"
      ScrollDirection.LEFT -> "left"
      ScrollDirection.RIGHT -> "right"
    }
    return if (service.scrollScreen(dirStr)) {
      DriverOutcome(DriverStatus.OK)
    } else {
      DriverOutcome(DriverStatus.NOT_FOUND)
    }
  }

  override fun back(): DriverOutcome {
    val service = NovaAccessibilityService.instance ?: return DriverOutcome(DriverStatus.UNSUPPORTED)
    return if (service.goBackAction()) DriverOutcome(DriverStatus.OK) else DriverOutcome(DriverStatus.FAILED)
  }

  override fun home(): DriverOutcome {
    val service = NovaAccessibilityService.instance ?: return DriverOutcome(DriverStatus.UNSUPPORTED)
    return if (service.goHomeAction()) DriverOutcome(DriverStatus.OK) else DriverOutcome(DriverStatus.FAILED)
  }

  private fun findMatchingNode(root: AccessibilityNodeInfo, target: UiElement): AccessibilityNodeInfo? {
    val queue = ArrayDeque<AccessibilityNodeInfo>()
    queue.add(root)
    while (queue.isNotEmpty()) {
      val n = queue.removeFirst()
      val rect = Rect()
      n.getBoundsInScreen(rect)
      val matchesBounds = rect.left == target.bounds.left &&
        rect.top == target.bounds.top &&
        rect.right == target.bounds.right &&
        rect.bottom == target.bounds.bottom
      val matchesText = target.text.isNotEmpty() && n.text?.toString() == target.text
      val matchesId = target.viewId.isNotEmpty() && n.viewIdResourceName == target.viewId
      if (matchesBounds && (matchesText || matchesId || target.label.isEmpty())) {
        return n
      }
      for (i in 0 until n.childCount) {
        n.getChild(i)?.let { queue.add(it) }
      }
    }
    return null
  }
}
