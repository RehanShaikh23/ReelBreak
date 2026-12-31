package com.reelbreak.counter

import android.content.Context

const val INSTAGRAM = "com.instagram.android"

class CounterStore(context: Context) {
    private val prefs = context.getSharedPreferences("counter", Context.MODE_PRIVATE)

    var consent: Boolean
        get() = prefs.getBoolean("consent", false)
        set(value) = prefs.edit().putBoolean("consent", value).apply()

    var count: Int
        get() = prefs.getInt("swipes", 0)
        set(value) = prefs.edit().putInt("swipes", value).apply()

    var breaksEnabled: Boolean
        get() = prefs.getBoolean("breaks", true)
        set(value) = prefs.edit().putBoolean("breaks", value).apply()

    var interval: Int
        get() = prefs.getInt("interval", 10).coerceIn(3, 50)
        set(value) = prefs.edit().putInt("interval", value.coerceIn(3, 50)).apply()

    var language: String
        get() = prefs.getString("language", "both") ?: "both"
        set(value) = prefs.edit().putString("language", value).apply()

    val remaining get() = interval - count % interval

    fun recordSwipe(): Boolean {
        val total = count + 1
        count = total
        return breaksEnabled && total % interval == 0
    }
}
