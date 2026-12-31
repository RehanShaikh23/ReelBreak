package com.reelbreak.counter

import android.os.Looper
import android.view.View
import android.widget.TextView
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33, 36], qualifiers = "en")
class MemeTest {
    @Test fun rotationCoversAllFilesAndSurvivesReopening() {
        val context = RuntimeEnvironment.getApplication()
        val library = MemeLibrary(context)
        val clips = List(100) { library.next("both") }
        assertEquals(100, clips.map { it.id }.toSet().size)
        assertEquals(100, clips.map { it.file }.toSet().size)
        assertEquals(50, clips.count { it.language == "indian" })
        assertEquals(50, clips.count { it.language == "english" })
        clips.forEach { clip ->
            assertTrue(clip.width > 0 && clip.height > 0 && clip.caption.isNotBlank())
            context.assets.open(clip.file).use { assertEquals(0x1A, it.read()) }
        }
        val reopened = MemeLibrary(context)
        assertNotEquals(clips.last().id, reopened.next("both").id)
    }

    @Test fun switchingLanguagesRetainsTheOtherHistory() {
        val library = MemeLibrary(RuntimeEnvironment.getApplication())
        val first = library.next("indian")
        val english = List(50) { library.next("english") }
        assertTrue(english.all { it.language == "english" })
        assertEquals(50, english.map { it.id }.toSet().size)
        assertNotEquals(english.last().id, library.next("english").id)
        val others = List(49) { library.next("indian") }
        assertTrue(others.all { it.language == "indian" && it.id != first.id })
    }

    @Test fun breakIntervalUsesExistingCounterAndHonorsDisabledSetting() {
        val store = CounterStore(RuntimeEnvironment.getApplication())
        assertEquals(10, store.interval)
        store.count = 8
        assertEquals(2, store.remaining)
        assertFalse(store.recordSwipe())
        assertTrue(store.recordSwipe())
        assertEquals(10, store.remaining)
        store.breaksEnabled = false
        store.interval = 1
        assertEquals(3, store.interval)
        assertFalse(store.recordSwipe())
        assertFalse(store.recordSwipe())
        store.interval = 99
        assertEquals(50, store.interval)
    }

    @Test fun testMemeWorksWithoutAccessibilityAndPreservesSwipes() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        val store = CounterStore(activity)
        store.count = 19
        activity.findViewById<View>(R.id.indian).performClick()
        assertEquals("indian", store.language)
        activity.findViewById<View>(R.id.test_meme).performClick()
        val dialog = ShadowDialog.getLatestDialog()
        assertTrue(dialog.isShowing)
        assertEquals("Preview", dialog.findViewById<TextView>(R.id.break_label).text.toString())
        assertTrue(dialog.findViewById<TextView>(R.id.caption).text.isNotBlank())
        dialog.findViewById<View>(R.id.close_break).performClick()
        shadowOf(Looper.getMainLooper()).idle()
        assertFalse(dialog.isShowing)
        assertEquals(19, store.count)
        assertFalse(store.consent)
        controller.pause().stop().destroy()
    }
}
