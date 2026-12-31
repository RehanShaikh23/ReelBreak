package com.reelbreak.counter

import android.content.Context
import org.json.JSONArray

data class Meme(val id: String, val language: String, val file: String, val caption: String,
                val width: Int, val height: Int)

class MemeLibrary(context: Context) {
    private val history = context.getSharedPreferences("meme_history", Context.MODE_PRIVATE)
    private val clips by lazy {
        val catalog = context.assets.open("memes.json").bufferedReader().use { JSONArray(it.readText()) }
        List(catalog.length()) { index ->
            val item = catalog.getJSONObject(index)
            Meme(item.getString("id"), item.getString("lang"), item.getString("videoUrl"),
                item.getString("caption"), item.getInt("width"), item.getInt("height"))
        }
    }

    // Both the service and the preview select clips on the main thread.
    fun next(language: String): Meme {
        val eligible = clips.filter { language == "both" || it.language == language }
        val seen = history.getStringSet("seen", emptySet()).orEmpty().toMutableSet()
        var pool = eligible.filterNot { it.id in seen }
        if (pool.isEmpty()) {
            seen.removeAll(eligible.map { it.id }.toSet())
            pool = eligible
        }
        val last = history.getString("last", null)
        if (pool.size > 1) pool = pool.filterNot { it.id == last }
        val clip = pool.random()
        seen.add(clip.id)
        history.edit().putStringSet("seen", seen).putString("last", clip.id).apply()
        return clip
    }
}
