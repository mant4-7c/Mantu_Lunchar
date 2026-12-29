package com.example.hardware

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class SmartScrollDirection {
    UP, DOWN, TOP, BOTTOM
}

/**
 * Real Android AccessibilityService powering:
 * - Smart Screen Clicks (find & click buttons/text on screen by voice/command)
 * - Screen Analysis (UI elements detection & live text extraction)
 * - Smart Screen Scrolling (page up/down, scroll to boundaries, and Reels/Shorts auto-change)
 */
class MantuAccessibilityService : AccessibilityService() {

    private val handler = Handler(Looper.getMainLooper())
    private var autoScrollRunnable: Runnable? = null

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        _connected.value = true
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val root = rootInActiveWindow ?: return
        val captured = mutableListOf<String>()
        collectVisibleTexts(root, captured, limit = 40)
        if (captured.isNotEmpty()) {
            _lastScreenTexts.value = captured
        }
    }

    override fun onInterrupt() {
        stopAutoScrollInternal()
    }

    override fun onDestroy() {
        stopAutoScrollInternal()
        _connected.value = false
        if (instance === this) instance = null
        super.onDestroy()
    }

    private fun collectVisibleTexts(node: AccessibilityNodeInfo?, out: MutableList<String>, limit: Int) {
        if (node == null || out.size >= limit) return
        val label = node.text?.toString()?.trim()?.takeIf { it.isNotBlank() }
            ?: node.contentDescription?.toString()?.trim()?.takeIf { it.isNotBlank() }
        if (label != null && label !in out) {
            out.add(label.take(80))
        }
        for (i in 0 until node.childCount) {
            collectVisibleTexts(node.getChild(i), out, limit)
        }
    }

    private fun findAndClickText(node: AccessibilityNodeInfo?, query: String): Boolean {
        if (node == null) return false
        val txt = node.text?.toString().orEmpty()
        val desc = node.contentDescription?.toString().orEmpty()
        if (txt.contains(query, ignoreCase = true) || desc.contains(query, ignoreCase = true)) {
            var target: AccessibilityNodeInfo? = node
            while (target != null) {
                if (target.isClickable) {
                    return target.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                }
                target = target.parent
            }
        }
        for (i in 0 until node.childCount) {
            if (findAndClickText(node.getChild(i), query)) return true
        }
        return false
    }

    private fun performSwipeGesture(startYFrac: Float, endYFrac: Float, durationMs: Long = 320L): Boolean {
        val metrics = resources.displayMetrics
        val x = metrics.widthPixels * 0.5f
        val startY = metrics.heightPixels * startYFrac
        val endY = metrics.heightPixels * endYFrac
        val path = Path().apply {
            moveTo(x, startY)
            lineTo(x, endY)
        }
        val stroke = GestureDescription.StrokeDescription(path, 0L, durationMs)
        return dispatchGesture(GestureDescription.Builder().addStroke(stroke).build(), null, null)
    }

    private fun startAutoScrollInternal(intervalMs: Long) {
        stopAutoScrollInternal()
        _autoScrollActive.value = true
        val task = object : Runnable {
            override fun run() {
                if (!_autoScrollActive.value) return
                performSwipeGesture(0.78f, 0.22f, 280L)
                handler.postDelayed(this, intervalMs)
            }
        }
        autoScrollRunnable = task
        handler.postDelayed(task, intervalMs)
    }

    private fun stopAutoScrollInternal() {
        autoScrollRunnable?.let { handler.removeCallbacks(it) }
        autoScrollRunnable = null
        _autoScrollActive.value = false
    }

    companion object {
        @Volatile
        private var instance: MantuAccessibilityService? = null

        private val _connected = MutableStateFlow(false)
        val connected: StateFlow<Boolean> = _connected.asStateFlow()

        private val _lastScreenTexts = MutableStateFlow<List<String>>(emptyList())
        val lastScreenTexts: StateFlow<List<String>> = _lastScreenTexts.asStateFlow()

        private val _autoScrollActive = MutableStateFlow(false)
        val autoScrollActive: StateFlow<Boolean> = _autoScrollActive.asStateFlow()

        fun clickTextOnScreen(query: String): Boolean {
            val svc = instance ?: return false
            val root = svc.rootInActiveWindow ?: return false
            return svc.findAndClickText(root, query.trim())
        }

        fun extractCurrentScreenSummary(): String {
            val svc = instance
            if (svc != null) {
                val root = svc.rootInActiveWindow
                if (root != null) {
                    val items = mutableListOf<String>()
                    svc.collectVisibleTexts(root, items, 35)
                    if (items.isNotEmpty()) {
                        _lastScreenTexts.value = items
                        return items.joinToString(" • ")
                    }
                }
            }
            val cached = _lastScreenTexts.value
            return if (cached.isNotEmpty()) cached.joinToString(" • ") else ""
        }

        fun scroll(direction: SmartScrollDirection): Boolean {
            val svc = instance ?: return false
            return when (direction) {
                SmartScrollDirection.DOWN -> svc.performSwipeGesture(0.75f, 0.25f, 300L)
                SmartScrollDirection.UP -> svc.performSwipeGesture(0.25f, 0.75f, 300L)
                SmartScrollDirection.BOTTOM -> {
                    svc.performSwipeGesture(0.85f, 0.15f, 180L)
                    svc.handler.postDelayed({ svc.performSwipeGesture(0.85f, 0.15f, 180L) }, 260L)
                    true
                }
                SmartScrollDirection.TOP -> {
                    svc.performSwipeGesture(0.15f, 0.85f, 180L)
                    svc.handler.postDelayed({ svc.performSwipeGesture(0.15f, 0.85f, 180L) }, 260L)
                    true
                }
            }
        }

        fun toggleReelsAutoScroll(intervalSeconds: Int = 8): Boolean {
            val svc = instance ?: return false
            if (_autoScrollActive.value) {
                svc.stopAutoScrollInternal()
                return false
            }
            svc.startAutoScrollInternal((intervalSeconds.coerceIn(3, 30) * 1000L))
            return true
        }
    }
}
