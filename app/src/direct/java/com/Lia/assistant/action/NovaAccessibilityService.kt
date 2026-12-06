package com.Lia.assistant.action

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Context
import android.graphics.Path
import android.graphics.Rect
import android.os.Bundle
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

class NovaAccessibilityService : AccessibilityService() {

  override fun onServiceConnected() {
    super.onServiceConnected()
    instance = this
  }

  override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit

  override fun onInterrupt() = Unit

  override fun onUnbind(intent: android.content.Intent?): Boolean {
    if (instance === this) {
      instance = null
    }
    return super.onUnbind(intent)
  }

  override fun onDestroy() {
    if (instance === this) {
      instance = null
    }
    super.onDestroy()
  }

  fun currentRoot(): AccessibilityNodeInfo? = rootInActiveWindow

  fun readScreen(maxElements: Int = 40, maxLabelLength: Int = 40): List<String> {
    val root = rootInActiveWindow ?: return emptyList()
    val queue = ArrayDeque<AccessibilityNodeInfo>()
    val seen = LinkedHashSet<String>()
    queue.add(root)

    while (queue.isNotEmpty() && seen.size < maxElements) {
      val node = queue.removeFirst()
      if (node.isVisibleToUser) {
        val rawLabel = (node.text?.toString() ?: node.contentDescription?.toString() ?: "").trim()
        if (rawLabel.isNotEmpty()) {
          val tag = when {
            node.isEditable -> "[input]"
            node.isClickable -> "[button]"
            node.isCheckable -> "[toggle]"
            else -> "[text]"
          }
          val clipped = if (rawLabel.length > maxLabelLength) {
            rawLabel.take(maxLabelLength - 1) + "…"
          } else {
            rawLabel
          }
          seen.add("$tag $clipped")
        }
      }
      for (i in 0 until node.childCount) {
        node.getChild(i)?.let { queue.add(it) }
      }
    }
    return seen.toList()
  }

  fun tapText(query: String): Boolean {
    val q = query.trim()
    if (q.isEmpty()) return false
    val root = rootInActiveWindow ?: return false

    val allNodes = collectNodes(root)
    val target = allNodes.firstOrNull { node ->
      val t = node.text?.toString()?.trim().orEmpty()
      val d = node.contentDescription?.toString()?.trim().orEmpty()
      t.equals(q, ignoreCase = true) || d.equals(q, ignoreCase = true)
    } ?: allNodes.firstOrNull { node ->
      val t = node.text?.toString()?.trim().orEmpty()
      val d = node.contentDescription?.toString()?.trim().orEmpty()
      t.contains(q, ignoreCase = true) || d.contains(q, ignoreCase = true)
    } ?: return false

    return clickNodeOrBounds(target)
  }

  fun clickNodeOrBounds(node: AccessibilityNodeInfo): Boolean {
    var cur: AccessibilityNodeInfo? = node
    while (cur != null) {
      if (cur.isClickable) {
        if (cur.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
          return true
        }
      }
      cur = cur.parent
    }
    val rect = Rect()
    node.getBoundsInScreen(rect)
    if (rect.isEmpty) return false
    return gestureTap(rect.exactCenterX(), rect.exactCenterY())
  }

  fun gestureTap(x: Float, y: Float): Boolean {
    val path = Path().apply { moveTo(x, y) }
    val stroke = GestureDescription.StrokeDescription(path, 0L, 60L)
    val gesture = GestureDescription.Builder().addStroke(stroke).build()
    return dispatchGesture(gesture, null, null)
  }

  fun typeText(text: String): Boolean {
    val root = rootInActiveWindow ?: return false
    val target = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
      ?: collectNodes(root).firstOrNull { it.isEditable && it.isVisibleToUser }
      ?: return false
    val args = Bundle().apply {
      putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
    }
    return target.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
  }

  fun scrollScreen(direction: String): Boolean {
    val root = rootInActiveWindow ?: return false
    val scrollable = collectNodes(root).firstOrNull { it.isScrollable && it.isVisibleToUser }
      ?: return false
    val dir = direction.trim().lowercase()
    val action = if (dir == "up" || dir == "left" || dir == "backward") {
      AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
    } else {
      AccessibilityNodeInfo.ACTION_SCROLL_FORWARD
    }
    return scrollable.performAction(action)
  }

  fun goBackAction(): Boolean = performGlobalAction(GLOBAL_ACTION_BACK)

  fun goHomeAction(): Boolean = performGlobalAction(GLOBAL_ACTION_HOME)

  private fun collectNodes(root: AccessibilityNodeInfo): List<AccessibilityNodeInfo> {
    val result = mutableListOf<AccessibilityNodeInfo>()
    val queue = ArrayDeque<AccessibilityNodeInfo>()
    queue.add(root)
    while (queue.isNotEmpty() && result.size < 250) {
      val node = queue.removeFirst()
      result.add(node)
      for (i in 0 until node.childCount) {
        node.getChild(i)?.let { queue.add(it) }
      }
    }
    return result
  }

  companion object {
    @Volatile
    var instance: NovaAccessibilityService? = null

    fun isEnabled(ctx: Context): Boolean {
      val enabled = try {
        Settings.Secure.getString(
          ctx.contentResolver,
          Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
        )
      } catch (_: Throwable) {
        null
      } ?: return false
      val pkg = ctx.packageName
      val full = "$pkg/${NovaAccessibilityService::class.java.name}"
      val short = "$pkg/.action.NovaAccessibilityService"
      return enabled.split(':').any { entry ->
        entry.equals(full, ignoreCase = true) || entry.equals(short, ignoreCase = true)
      }
    }
  }
}
