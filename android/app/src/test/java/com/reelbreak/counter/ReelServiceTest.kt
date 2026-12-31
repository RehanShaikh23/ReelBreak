package com.reelbreak.counter

import android.graphics.Rect
import android.os.Looper
import android.os.SystemClock
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.TextView
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadow.api.Shadow
import org.robolectric.shadows.ShadowWindowManagerImpl
import java.util.concurrent.TimeUnit.MILLISECONDS

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33, 36], qualifiers = "en")
class ReelServiceTest {
    @Test fun overlayRequiresConsentAndViewerAndLeavesWithInstagram() {
        val controller = Robolectric.buildService(ReelService::class.java).create()
        val service = controller.get()
        val store = CounterStore(service)
        val wm = Shadow.extract<ShadowWindowManagerImpl>(service.getSystemService(WindowManager::class.java))
        val main = shadowOf(Looper.getMainLooper())
        val opened = AccessibilityEvent(AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED).apply {
            packageName = INSTAGRAM
        }
        val screen = Rect(0, 0, 1080, 2400)
        var showViewer = false
        val root = object : AccessibilityNodeInfo() {
            override fun getWindowId() = opened.windowId
            override fun findAccessibilityNodeInfosByViewId(id: String): List<AccessibilityNodeInfo> {
                if (!showViewer || id != "com.instagram.android:id/clips_viewer_view_pager") return emptyList()
                return listOf(AccessibilityNodeInfo().apply {
                    isVisibleToUser = true
                    setBoundsInScreen(screen)
                })
            }
        }
        root.packageName = INSTAGRAM
        root.setBoundsInScreen(screen)
        shadowOf(service).setRootInActiveWindow(root)
        showViewer = true
        service.onAccessibilityEvent(opened)
        assertTrue(wm.views.isEmpty())
        showViewer = false
        store.consent = true
        service.onAccessibilityEvent(opened)
        assertTrue(wm.views.isEmpty())

        showViewer = true
        service.onAccessibilityEvent(opened)
        val chip = wm.views.single() as TextView
        assertEquals("0 swipes", chip.text.toString())
        val params = chip.layoutParams as WindowManager.LayoutParams
        assertEquals(WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY, params.type)
        assertTrue(params.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE != 0)
        main.idleFor(600, MILLISECONDS)
        val swipe = AccessibilityEvent(AccessibilityEvent.TYPE_VIEW_SCROLLED).apply {
            packageName = INSTAGRAM
            className = "androidx.recyclerview.widget.RecyclerView"
            eventTime = SystemClock.uptimeMillis()
            scrollDeltaY = 910
            fromIndex = 1
            toIndex = 1
        }
        service.onAccessibilityEvent(swipe)
        service.onAccessibilityEvent(swipe)
        main.idleFor(240, MILLISECONDS)
        assertEquals(1, store.count)
        assertEquals("1 swipe", chip.text.toString())

        // The real service must swap the chip for a dismissible break, exactly once.
        store.interval = 3
        fun swipeTo(page: Int) {
            swipe.fromIndex = page
            swipe.toIndex = page
            swipe.eventTime = SystemClock.uptimeMillis()
            service.onAccessibilityEvent(swipe)
            main.idleFor(250, MILLISECONDS)
        }
        swipeTo(2)
        assertEquals(2, store.count)
        assertTrue(wm.views.single() === chip)
        swipeTo(3)
        val firstBreak = wm.views.single()
        assertEquals(R.id.meme_break, firstBreak.id)
        assertEquals("3 swipes", firstBreak.findViewById<TextView>(R.id.break_label).text.toString())
        assertTrue(firstBreak.findViewById<TextView>(R.id.caption).text.isNotEmpty())
        swipeTo(4)
        assertEquals(3, store.count)
        assertTrue(wm.views.single() === firstBreak)
        firstBreak.findViewById<View>(R.id.close_break).performClick()
        assertEquals("3 swipes", (wm.views.single() as TextView).text.toString())
        swipeTo(4)
        swipeTo(5)
        swipeTo(6)
        assertEquals(R.id.meme_break, wm.views.single().id)

        // Switching apps must remove the counter even without an event from the next app.
        root.packageName = "other.example"
        main.idleFor(400, MILLISECONDS)
        assertTrue(wm.views.isEmpty())
        assertEquals(6, store.count)
        controller.destroy()
    }
}
