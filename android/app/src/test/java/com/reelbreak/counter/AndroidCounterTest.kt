package com.reelbreak.counter

import android.app.AlertDialog
import android.content.DialogInterface
import android.graphics.Rect
import android.os.Looper
import android.provider.Settings
import android.view.View
import android.view.accessibility.AccessibilityEvent
import android.widget.TextView
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlertDialog

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33, 36])
class AndroidCounterTest {
    @Test fun setupRequiresConsentAndCanBeCancelled() {
        val activity = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        val store = CounterStore(activity)
        val setup = activity.findViewById<View>(R.id.primary)
        setup.performClick()
        val first = ShadowAlertDialog.getLatestAlertDialog() as AlertDialog
        first.getButton(DialogInterface.BUTTON_NEGATIVE).performClick()
        shadowOf(Looper.getMainLooper()).idle()
        assertFalse(store.consent)
        assertNull(shadowOf(activity).nextStartedActivity)
        setup.performClick()
        val second = ShadowAlertDialog.getLatestAlertDialog() as AlertDialog
        second.getButton(DialogInterface.BUTTON_POSITIVE).performClick()
        shadowOf(Looper.getMainLooper()).idle()
        assertTrue(store.consent)
        assertEquals(Settings.ACTION_ACCESSIBILITY_SETTINGS, shadowOf(activity).nextStartedActivity.action)
        activity.findViewById<View>(R.id.disable).performClick()
        assertFalse(store.consent)
    }

    @Test fun countSurvivesRecreationAndResetUpdatesTheScreen() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        CounterStore(controller.get()).count = 23
        val activity = controller.recreate().get()
        val count = activity.findViewById<TextView>(R.id.count)
        assertEquals("23", count.text.toString())
        activity.findViewById<View>(R.id.reset).performClick()
        assertEquals("0", count.text.toString())
        assertEquals(0, CounterStore(activity).count)
    }

    @Test fun highFrequencyAndroidScrollFramesGiveOneSwipe() {
        val detector = SwipeDetector().apply { enter(0) }
        val bounds = Rect(0, 0, 1080, 2400)
        for (time in listOf(50L, 710L, 760L, 830L)) {
            val frame = AccessibilityEvent(AccessibilityEvent.TYPE_VIEW_SCROLLED).apply {
                eventTime = time
                className = "androidx.recyclerview.widget.RecyclerView"
                fromIndex = if (time < 800) 3 else 4
                toIndex = fromIndex
                scrollDeltaY = 220
            }
            assertTrue(InstagramViewer.record(frame, bounds, detector))
        }
        assertTrue(detector.settle())
        assertFalse(detector.settle())
    }

    @Test fun ignoresHorizontalPagerAndUnrelatedSelections() {
        val bounds = Rect(0, 0, 1080, 2400)
        val detector = SwipeDetector().apply { enter(0) }
        val frame = AccessibilityEvent(AccessibilityEvent.TYPE_VIEW_SCROLLED).apply {
            eventTime = 800
            className = "androidx.viewpager.widget.ViewPager"
            scrollDeltaX = 540
        }
        assertFalse(InstagramViewer.record(frame, bounds, detector))
        val tap = AccessibilityEvent(AccessibilityEvent.TYPE_VIEW_SELECTED).apply {
            eventTime = 1200
            className = "android.widget.Button"
        }
        assertFalse(InstagramViewer.record(tap, bounds, detector))
        assertFalse(detector.settle())
    }
}
