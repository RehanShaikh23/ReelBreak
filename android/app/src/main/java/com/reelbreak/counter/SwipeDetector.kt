package com.reelbreak.counter

import kotlin.math.abs

/** One viewer visit. The lifetime total is kept separately, across visits. */
class SwipeDetector {
    private var readyAt = 0L
    private var lastPage: Int? = null
    private var endPage: Int? = null
    private var pending = false
    private var displacement = 0L
    private var hasDelta = false

    fun enter(now: Long) {
        // Opening the viewer and restoring a page can produce synthetic scroll events.
        readyAt = now + 350
        lastPage = null
        clearMotion()
    }

    fun motion(now: Long, page: Int?, dy: Int = 0) {
        if (now < readyAt) {
            if (page != null) lastPage = page
            return
        }
        pending = true
        if (page != null) endPage = page
        displacement += dy
        if (dy != 0) hasDelta = true
    }

    /** Called after the pager goes quiet. Many frames may describe a single swipe. */
    fun settle(): Boolean {
        if (!pending) return false
        val changed = when {
            endPage != null && lastPage != null -> endPage != lastPage
            endPage != null -> true
            hasDelta -> abs(displacement) >= 12
            // Some pagers report just TYPE_VIEW_SCROLLED, without indices or deltas.
            else -> true
        }
        lastPage = endPage
        clearMotion()
        return changed
    }

    private fun clearMotion() {
        pending = false
        endPage = null
        displacement = 0L
        hasDelta = false
    }
}

fun isViewerScroll(pager: Boolean, large: Boolean, selected: Boolean, dx: Int, dy: Int): Boolean {
    if (abs(dx.toLong()) > abs(dy.toLong())) return false
    return pager || (large && !selected)
}
