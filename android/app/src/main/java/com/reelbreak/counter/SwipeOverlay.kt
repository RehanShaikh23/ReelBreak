package com.reelbreak.counter

import android.accessibilityservice.AccessibilityService
import android.graphics.PixelFormat
import android.view.Gravity
import android.view.WindowManager
import android.view.WindowManager.LayoutParams
import android.widget.TextView
import kotlin.math.roundToInt

class SwipeOverlay(private val service: AccessibilityService) {
    private val manager = service.getSystemService(WindowManager::class.java)
    private val label = TextView(service).apply {
        setBackgroundResource(R.drawable.pill)
        setTextColor(service.getColor(R.color.white))
        textSize = 14f
        setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL))
        setPadding(dp(13), dp(8), dp(14), dp(8))
        val icon = service.getDrawable(R.drawable.ic_reelbreak)!!
        icon.setBounds(0, 0, dp(18), dp(18))
        setCompoundDrawablesRelative(icon, null, null, null)
        compoundDrawablePadding = dp(8)
        gravity = Gravity.CENTER
        importantForAccessibility = TextView.IMPORTANT_FOR_ACCESSIBILITY_NO
    }
    private val params = LayoutParams(
        LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT,
        LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        LayoutParams.FLAG_NOT_FOCUSABLE or LayoutParams.FLAG_NOT_TOUCHABLE,
        PixelFormat.TRANSLUCENT
    ).apply {
        gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
        y = dp(58)
    }

    private fun dp(value: Int) = (value * service.resources.displayMetrics.density).roundToInt()

    fun show(count: Int): Boolean {
        label.text = service.resources.getQuantityString(R.plurals.overlay_swipes, count, count)
        if (label.parent != null) return true
        return try {
            manager.addView(label, params)
            true
        } catch (_: WindowManager.BadTokenException) {
            false
        } catch (_: SecurityException) {
            false
        }
    }

    fun hide() {
        if (label.parent != null) manager.removeViewImmediate(label)
    }
}
