package com.reelbreak.counter

import android.app.Activity
import android.app.AlertDialog
import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import java.text.NumberFormat
import kotlin.math.roundToInt

class MainActivity : Activity() {
    private val store by lazy { CounterStore(this) }
    private val refresh = Runnable { render() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        findViewById<View>(R.id.summary).clipToOutline = true
        val content = findViewById<View>(R.id.content)
        val maxWidth = (520 * resources.displayMetrics.density).roundToInt()
        if (resources.displayMetrics.widthPixels > maxWidth) {
            content.layoutParams = content.layoutParams.apply { width = maxWidth }
        }
        findViewById<View>(R.id.reset).setOnClickListener {
            ReelService.reset()
            store.count = 0
            render()
        }
        findViewById<View>(R.id.primary).setOnClickListener {
            when {
                !store.consent -> requestConsent()
                !ReelService.connected -> openSettings()
                else -> openInstagram()
            }
        }
        findViewById<View>(R.id.disable).setOnClickListener {
            store.consent = false
            ReelService.turnOff()
            render()
        }
    }

    override fun onResume() {
        super.onResume()
        render()
        // Android may finish binding the service just after returning from Settings.
        window.decorView.postDelayed(refresh, 800)
    }

    override fun onPause() {
        window.decorView.removeCallbacks(refresh)
        super.onPause()
    }

    private fun render() {
        val enabled = store.consent && ReelService.connected
        val count = store.count
        findViewById<TextView>(R.id.status).apply {
            setText(if (enabled) R.string.active else R.string.off)
            setTextColor(getColor(if (enabled) R.color.lime else R.color.muted))
            background.mutate().setTint(if (enabled) 0xFF28361E.toInt() else getColor(R.color.panel))
        }
        findViewById<TextView>(R.id.count).text = NumberFormat.getIntegerInstance().format(count)
        findViewById<View>(R.id.reset).apply {
            isEnabled = count > 0
            alpha = if (isEnabled) 1f else 0.55f
        }
        val config = resources.configuration
        findViewById<View>(R.id.buddy).apply {
            val widthDp = minOf(520, config.screenWidthDp) - 44
            val space = widthDp - maxOf(154, count.toString().length * 38 + 30) * config.fontScale
            val size = minOf(180f, space)
            visibility = if (size < 98) View.GONE else View.VISIBLE
            if (size >= 98) {
                layoutParams = layoutParams.apply {
                    width = (size * resources.displayMetrics.density).roundToInt()
                    height = (width * 0.8f).roundToInt()
                }
            }
        }
        findViewById<TextView>(R.id.title).setText(if (enabled) R.string.ready else R.string.get_started)
        findViewById<TextView>(R.id.instructions).setText(if (enabled) R.string.ready_body else R.string.setup)
        findViewById<Button>(R.id.primary).setText(when {
            enabled -> R.string.open_instagram
            store.consent -> R.string.open_accessibility
            else -> R.string.enable
        })
        findViewById<View>(R.id.disable).visibility = if (store.consent) View.VISIBLE else View.GONE
        findViewById<TextView>(R.id.detail_title).setText(if (enabled) R.string.check_title else R.string.how_it_works)
        findViewById<TextView>(R.id.detail).setText(if (enabled) ReelService.diagnostic else R.string.how_body)
    }

    private fun requestConsent() {
        AlertDialog.Builder(this)
            .setTitle(R.string.permission_title)
            .setMessage(R.string.permission_body)
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(R.string.accept) { _, _ ->
                store.consent = true
                render()
                if (!ReelService.connected) openSettings()
            }
            .show()
    }

    private fun openSettings() {
        try {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, R.string.settings_unavailable, Toast.LENGTH_LONG).show()
        }
    }

    private fun openInstagram() {
        val intent = packageManager.getLaunchIntentForPackage(INSTAGRAM)
        if (intent != null) {
            try {
                startActivity(intent)
                return
            } catch (_: ActivityNotFoundException) {
                // The package may have been disabled since the lookup.
            }
        }
        Toast.makeText(this, R.string.missing_instagram, Toast.LENGTH_LONG).show()
    }
}
