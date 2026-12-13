package com.clickora.app

import android.accessibilityservice.AccessibilityService
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

class ClickoraAccessibilityService : AccessibilityService() {
    private var lastClickAt = 0L
    private var lastClickedText = ""
    private var lastScanAt = 0L

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null || (event.eventType != AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED &&
                    event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED)) return
        val now = SystemClock.elapsedRealtime()
        if (now - lastScanAt < 250L) return
        lastScanAt = now
        val prefs = getSharedPreferences("clickora", MODE_PRIVATE)
        val target = prefs.getString("target", "")?.trim().orEmpty()
        if (target.isBlank()) return

        // Require an explicit, exact text match. Never inspect or act on password/code fields.
        val root = rootInActiveWindow ?: return
        try {
            val matches = root.findAccessibilityNodeInfosByText(target)
            val candidate = matches.firstOrNull { node ->
                node.isVisibleToUser && node.isEnabled && !node.isPassword &&
                    node.text?.toString()?.trim()?.equals(target, ignoreCase = true) == true
            } ?: return
            val clickable = findClickableAncestor(candidate) ?: return
            val clickTime = SystemClock.elapsedRealtime()
            if (clickTime - lastClickAt < 500L || lastClickedText == target && clickTime - lastClickAt < 1500L) return
            if (clickable.isVisibleToUser && clickable.isEnabled) {
                if (clickable.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
                    lastClickAt = clickTime
                    lastClickedText = target
                }
            }
        } catch (_: Exception) {
            // Accessibility trees can change while an app is rendering; retry on the next event.
        } finally {
            root.recycle()
        }
    }

    private fun findClickableAncestor(start: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        var node: AccessibilityNodeInfo? = AccessibilityNodeInfo.obtain(start)
        repeat(8) {
            val current = node ?: return null
            if (current.isClickable) return current
            val parent = current.parent
            current.recycle()
            node = parent
        }
        node?.recycle()
        return null
    }

    override fun onInterrupt() = Unit
}
