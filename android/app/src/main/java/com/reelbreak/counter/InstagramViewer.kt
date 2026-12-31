package com.reelbreak.counter

import android.graphics.Rect
import android.os.Build
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

/** Keep Instagram's version-dependent view identifiers isolated here. */
object InstagramViewer {
    private const val PREFIX = "com.instagram.android:id/"
    private const val PAGER = PREFIX + "clips_viewer_view_pager"
    private val viewerIds = listOf(
        PAGER, PREFIX + "clips_swipe_refresh", PREFIX + "clips_viewer_container",
        PREFIX + "clips_viewer_root", PREFIX + "clips_viewer_recycler_view"
    )

    fun visible(root: AccessibilityNodeInfo): Boolean {
        if (root.packageName?.toString() != INSTAGRAM) return false
        val window = Rect().also(root::getBoundsInScreen)
        if (window.isEmpty) return false
        return viewerIds.any { id ->
            val matches = root.findAccessibilityNodeInfosByViewId(id)
            try {
                matches.any { it.isVisibleToUser && it.fillsViewer(window) }
            } finally {
                matches.forEach { it.release() }
            }
        }
    }

    fun record(event: AccessibilityEvent, window: Rect, detector: SwipeDetector): Boolean {
        val selected = event.eventType == AccessibilityEvent.TYPE_VIEW_SELECTED
        val dx = if (Build.VERSION.SDK_INT >= 28) event.scrollDeltaX else 0
        val dy = if (Build.VERSION.SDK_INT >= 28) event.scrollDeltaY else 0
        val source = event.source
        val className = event.className?.toString().orEmpty()
        val isPagerClass = className.endsWith("ViewPager") || className.endsWith("ViewPager2")
        val accepted = try {
            val id = source?.viewIdResourceName
            val large = source?.fillsViewer(window)
                ?: (isPagerClass || className.endsWith("RecyclerView") || className.endsWith("ListView"))
            // Nested comments, carousels and selections such as tabs are not page transitions.
            val pager = id == PAGER || (isPagerClass && large)
            val nested = id?.let { it.contains("comment") || it.contains("bottom_sheet") } == true
            !nested && isViewerScroll(pager, large, selected, dx, dy)
        } finally {
            source?.release()
        }
        if (!accepted) return false

        // RecyclerView sometimes reports two visible pages during an animation.
        val page = when {
            selected && event.currentItemIndex >= 0 -> event.currentItemIndex
            event.fromIndex >= 0 && (event.toIndex == event.fromIndex || event.toIndex < 0) -> event.fromIndex
            else -> null
        }
        detector.motion(event.eventTime, page, dy)
        return true
    }

    private fun AccessibilityNodeInfo.fillsViewer(window: Rect): Boolean {
        val bounds = Rect().also(::getBoundsInScreen)
        return bounds.intersect(window) && bounds.width() >= window.width() * 0.70f &&
            bounds.height() >= window.height() * 0.55f
    }
}

@Suppress("DEPRECATION")
fun AccessibilityNodeInfo.release() {
    if (Build.VERSION.SDK_INT < 33) recycle()
}
