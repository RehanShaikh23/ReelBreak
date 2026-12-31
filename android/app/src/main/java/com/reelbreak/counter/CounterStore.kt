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
}
