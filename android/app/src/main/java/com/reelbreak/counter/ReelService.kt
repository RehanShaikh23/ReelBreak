package com.reelbreak.counter

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.graphics.Rect
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import java.lang.ref.WeakReference

class ReelService : AccessibilityService() {
    companion object {
        // The activity and service run on the same main thread. No event history leaves memory.
        private var current = WeakReference<ReelService>(null)
        val connected get() = current.get() != null
        val diagnostic get() = current.get()?.status ?: R.string.check_waiting

        fun turnOff() {
            current.get()?.apply {
                stopViewer()
                disableSelf()
            }
        }

        fun reset() {
            current.get()?.apply {
                stopViewer()
                status = R.string.check_waiting
            }
        }
    }

    private val store by lazy { CounterStore(this) }
    private val power by lazy { getSystemService(PowerManager::class.java) }
    private var overlay: SwipeOverlay? = null
    private val detector = SwipeDetector()
    private val handler = Handler(Looper.getMainLooper())
    private val window = Rect()
    private var status = R.string.check_waiting
    private var viewerWindow: Int? = null
    private var lastCheck = 0L
    private var scheduled = false
    private var overlayFailed = false

    private val check = Runnable {
        scheduled = false
        inspectWindow()
    }
    private val settle = Runnable {
        if (inspectWindow() && detector.settle()) {
            store.count++
            updateCounter()
            if (!overlayFailed) status = R.string.check_swipe
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        current = WeakReference(this)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        if (!store.consent || event.packageName?.toString() != INSTAGRAM) return
        if (status == R.string.check_waiting) status = R.string.check_app
        when (event.eventType) {
            AccessibilityEvent.TYPE_VIEW_SCROLLED, AccessibilityEvent.TYPE_VIEW_SELECTED -> {
                if (viewerWindow == null && SystemClock.uptimeMillis() - lastCheck < 160L) {
                    // A long scroll through the regular feed must not scan the UI on every frame.
                    scheduleCheck(160)
                    return
                }
                if (viewerWindow != event.windowId) {
                    if (!inspectWindow()) return
                }
                if (viewerWindow != event.windowId) return
                if (status == R.string.check_viewer) status = R.string.check_scroll
                if (InstagramViewer.record(event, window, detector)) {
                    handler.removeCallbacks(settle)
                    handler.postDelayed(settle, 200)
                }
            }
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED -> {
                // Fragments can finish inflating just after Android's window event.
                inspectWindow()
                scheduleCheck(220)
            }
            AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED -> {
                // Coalesce UI redraws without asking Android to drop scroll events.
                if (viewerWindow == null) {
                    scheduleCheck((200L - (SystemClock.uptimeMillis() - lastCheck)).coerceAtLeast(0L))
                }
            }
            else -> return
        }
    }

    private fun scheduleCheck(delay: Long) {
        if (scheduled) return
        scheduled = true
        handler.postDelayed(check, delay)
    }

    private fun inspectWindow(): Boolean {
        lastCheck = SystemClock.uptimeMillis()
        val root = if (store.consent && power.isInteractive) rootInActiveWindow else null
        try {
            if (root == null || !InstagramViewer.visible(root)) {
                stopViewer()
                return false
            }
            root.getBoundsInScreen(window)
            if (viewerWindow != root.windowId) {
                handler.removeCallbacks(settle)
                viewerWindow = root.windowId
                detector.enter(lastCheck)
                if (status != R.string.check_swipe) status = R.string.check_viewer
                updateCounter()
            }
            // The event filter intentionally excludes other apps. Recheck while visible
            // so switching away, locking the phone or leaving Reels removes the pill.
            scheduleCheck(350)
            return true
        } finally {
            root?.release()
        }
    }

    private fun updateCounter() {
        val counter = overlay ?: SwipeOverlay(this).also { overlay = it }
        overlayFailed = !counter.show(store.count)
        if (overlayFailed) status = R.string.check_overlay
    }

    private fun stopViewer() {
        handler.removeCallbacks(check)
        handler.removeCallbacks(settle)
        scheduled = false
        viewerWindow = null
        overlay?.hide()
    }

    override fun onInterrupt() = stopViewer()

    override fun onUnbind(intent: Intent?): Boolean {
        disconnect()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        disconnect()
        super.onDestroy()
    }

    private fun disconnect() {
        if (current.get() === this) current.clear()
        stopViewer()
    }
}
