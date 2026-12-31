package com.reelbreak.counter

import android.app.Activity
import android.app.AlertDialog
import android.app.Dialog
import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.Button
import android.widget.CompoundButton
import android.widget.RadioGroup
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import java.text.NumberFormat
import kotlin.math.roundToInt

class MainActivity : Activity() {
    private val store by lazy { CounterStore(this) }
    private val library by lazy { MemeLibrary(this) }
    private var preview: Dialog? = null
    private val refresh = Runnable { render() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        findViewById<View>(R.id.summary).clipToOutline = true
        bindMemeControls()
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
        preview?.dismiss()
        window.decorView.removeCallbacks(refresh)
        super.onPause()
    }

    private fun bindMemeControls() {
        findViewById<CompoundButton>(R.id.breaks).apply {
            isChecked = store.breaksEnabled
            setOnCheckedChangeListener { _, checked ->
                store.breaksEnabled = checked
                render()
            }
        }
        findViewById<SeekBar>(R.id.slider).apply {
            progress = store.interval
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(bar: SeekBar, value: Int, fromUser: Boolean) {
                    if (!fromUser) return
                    store.interval = value
                    renderInterval()
                }
                override fun onStartTrackingTouch(bar: SeekBar) = Unit
                override fun onStopTrackingTouch(bar: SeekBar) = Unit
            })
        }
        findViewById<RadioGroup>(R.id.languages).apply {
            check(when (store.language) {
                "indian" -> R.id.indian
                "english" -> R.id.english
                else -> R.id.both
            })
            setOnCheckedChangeListener { _, selection ->
                store.language = when (selection) {
                    R.id.indian -> "indian"
                    R.id.english -> "english"
                    else -> "both"
                }
            }
        }
        findViewById<View>(R.id.test_meme).setOnClickListener {
            if (preview != null) return@setOnClickListener
            val dialog = Dialog(this, R.style.AppTheme)
            val screen = MemeBreak(this, library, store.language, null) { dialog.dismiss() }
            dialog.setContentView(screen.view)
            dialog.setOnDismissListener {
                screen.dispose()
                preview = null
            }
            preview = dialog
            dialog.show()
        }
    }

    private fun renderInterval() {
        findViewById<TextView>(R.id.interval).text =
            resources.getQuantityString(R.plurals.interval, store.interval, store.interval)
        findViewById<View>(R.id.interval_group).visibility = if (store.breaksEnabled) View.VISIBLE else View.GONE
        val enabled = store.consent && ReelService.connected
        findViewById<TextView>(R.id.title).text = when {
            !enabled -> getString(R.string.get_started)
            !store.breaksEnabled -> getString(R.string.ready)
            else -> resources.getQuantityString(R.plurals.remaining, store.remaining, store.remaining)
        }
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
        renderInterval()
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
