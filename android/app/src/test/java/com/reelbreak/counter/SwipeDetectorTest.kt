package com.reelbreak.counter

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SwipeDetectorTest {
    private val detector = SwipeDetector().apply { enter(0) }

    @Test fun openingAndLayoutCallbacksDoNotCount() {
        detector.motion(10, page = 4)
        detector.motion(120, page = 4)
        assertFalse(detector.settle())
        detector.motion(900, page = 4)
        assertFalse(detector.settle())
    }

    @Test fun aBurstCountsOnceAndLateDuplicateIsIgnored() {
        detector.motion(10, page = 3)
        detector.motion(500, page = 3, dy = 80)
        detector.motion(560, page = null, dy = 230)
        detector.motion(690, page = 4)
        assertTrue(detector.settle())
        assertFalse(detector.settle())
        detector.motion(1300, page = 4)
        assertFalse(detector.settle())
    }

    @Test fun returningToPreviousReelIsAnotherSwipe() {
        detector.motion(30, page = 8)
        detector.motion(700, page = 9)
        assertTrue(detector.settle())
        detector.motion(1300, page = 8)
        assertTrue(detector.settle())
    }

    @Test fun cancelledDragReturnsToSamePage() {
        detector.motion(20, page = 2)
        detector.motion(600, page = null, dy = 50)
        detector.motion(730, page = 2, dy = -50)
        assertFalse(detector.settle())
    }

    @Test fun unindexedScrollEventsStillWork() {
        detector.motion(620, page = null, dy = 120)
        detector.motion(700, page = null, dy = 400)
        assertTrue(detector.settle())
        detector.motion(1400, page = null, dy = -560)
        assertTrue(detector.settle())
        detector.motion(2100, page = null)
        assertTrue(detector.settle())
    }

    @Test fun returningToViewerCancelsPendingSwipeAndStartsFresh() {
        detector.motion(700, page = 5)
        detector.enter(800)
        assertFalse(detector.settle())
        detector.motion(850, page = 12)
        assertFalse(detector.settle())
        detector.motion(1500, page = 13)
        assertTrue(detector.settle())
    }

    @Test fun horizontalCarouselsAndSmallNestedListsAreIgnored() {
        assertFalse(isViewerScroll(pager = true, large = true, selected = false, dx = 100, dy = 4))
        assertFalse(isViewerScroll(pager = false, large = false, selected = false, dx = 0, dy = 80))
        assertFalse(isViewerScroll(pager = false, large = true, selected = true, dx = 0, dy = 0))
        assertTrue(isViewerScroll(pager = true, large = true, selected = true, dx = 0, dy = 0))
        assertTrue(isViewerScroll(pager = false, large = true, selected = false, dx = 0, dy = 120))
    }
}
