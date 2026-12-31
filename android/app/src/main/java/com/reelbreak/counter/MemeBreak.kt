package com.reelbreak.counter

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.view.ContextThemeWrapper
import android.view.LayoutInflater
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.View
import android.widget.Button
import android.widget.TextView
import kotlin.math.roundToInt

/** A single local video player shared by the in-app test and the Reels break. */
class MemeBreak(
    context: Context,
    private val library: MemeLibrary,
    private val language: String,
    count: Int?,
    close: () -> Unit
) : SurfaceHolder.Callback {
    private val theme = ContextThemeWrapper(context, R.style.AppTheme)
    // Dialog and WindowManager each supply their own top-level layout parameters.
    @SuppressLint("InflateParams")
    val view: View = LayoutInflater.from(theme).inflate(R.layout.meme_break, null)
    private val video = view.findViewById<SurfaceView>(R.id.video)
    private val frame = view.findViewById<View>(R.id.video_box)
    private val caption = view.findViewById<TextView>(R.id.caption)
    private val message = view.findViewById<TextView>(R.id.player_message)
    private val play = view.findViewById<Button>(R.id.play)
    private val sound = view.findViewById<Button>(R.id.sound)
    private var clip = library.next(language)
    private var player: MediaPlayer? = null
    private var prepared = false
    private var muted = false
    private var disposed = false
    private val audio = context.getSystemService(AudioManager::class.java)
    private val attributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_MOVIE)
        .build()
    private val focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
        .setAudioAttributes(attributes)
        .setWillPauseWhenDucked(true)
        .setOnAudioFocusChangeListener { change ->
            if (change < 0 && prepared && !muted) pause()
        }.build()
    private var hasFocus = false
    private val timeout = Runnable { if (!prepared && !disposed) failed() }

    init {
        view.findViewById<TextView>(R.id.break_label).text = if (count == null) {
            context.getString(R.string.preview)
        } else {
            context.resources.getQuantityString(R.plurals.overlay_swipes, count, count)
        }
        view.findViewById<Button>(R.id.close_break).apply {
            if (count == null) setText(R.string.done)
            setOnClickListener { close() }
        }
        caption.text = clip.caption
        frame.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> fitVideo() }
        video.holder.addCallback(this)
        play.setOnClickListener {
            if (!prepared) {
                clip = library.next(language)
                caption.text = clip.caption
                fitVideo()
                load(video.holder)
            } else if (player?.isPlaying == true) {
                pause()
            } else {
                start()
            }
        }
        sound.setOnClickListener {
            if (!prepared) return@setOnClickListener
            if (muted) {
                if (requestFocus()) {
                    setMuted(false)
                    player?.seekTo(0)
                    start()
                } else {
                    message.setText(R.string.no_audio)
                    message.visibility = View.VISIBLE
                }
            } else {
                setMuted(true)
                abandonFocus()
            }
        }
    }

    private fun fitVideo() {
        if (frame.width <= 0 || frame.height <= 0) return
        val factor = minOf(frame.width.toFloat() / clip.width, frame.height.toFloat() / clip.height)
        val w = (clip.width * factor).roundToInt()
        val h = (clip.height * factor).roundToInt()
        if (video.layoutParams.width == w && video.layoutParams.height == h) return
        video.layoutParams = video.layoutParams.apply {
            width = w
            height = h
        }
    }

    override fun surfaceCreated(holder: SurfaceHolder) = load(holder)
    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) = Unit
    override fun surfaceDestroyed(holder: SurfaceHolder) = releasePlayer()

    private fun load(holder: SurfaceHolder) {
        if (disposed) return
        releasePlayer()
        play.isEnabled = false
        sound.isEnabled = false
        message.visibility = View.VISIBLE
        message.setText(R.string.loading)
        try {
            val next = MediaPlayer()
            player = next
            next.setAudioAttributes(attributes)
            next.setDisplay(holder)
            next.setScreenOnWhilePlaying(true)
            // WebM assets are stored without ZIP compression. Never expose a file URI.
            theme.assets.openFd(clip.file).use { fd ->
                next.setDataSource(fd.fileDescriptor, fd.startOffset, fd.length)
            }
            next.setOnPreparedListener {
                if (it === player) {
                    view.removeCallbacks(timeout)
                    prepared = true
                    play.isEnabled = true
                    sound.isEnabled = true
                    start()
                }
            }
            next.setOnCompletionListener {
                if (it === player) {
                    play.setText(R.string.replay)
                    abandonFocus()
                }
            }
            next.setOnErrorListener { failedPlayer, _, _ ->
                if (failedPlayer === player) failed()
                true
            }
            view.postDelayed(timeout, 8000)
            next.prepareAsync()
        } catch (_: java.io.IOException) {
            failed()
        } catch (_: RuntimeException) {
            failed()
        }
    }

    private fun requestFocus(): Boolean {
        if (!hasFocus) {
            hasFocus = audio.requestAudioFocus(focus) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        }
        return hasFocus
    }

    private fun abandonFocus() {
        if (hasFocus) audio.abandonAudioFocusRequest(focus)
        hasFocus = false
    }

    private fun setMuted(value: Boolean) {
        muted = value
        val volume = if (muted) 0f else 1f
        player?.setVolume(volume, volume)
        sound.setText(if (muted) R.string.unmute else R.string.mute)
    }

    private fun start() {
        try {
            // Newer Android releases can deny audio focus to an overlay. Still play the video.
            setMuted(muted || !requestFocus())
            message.visibility = View.GONE
            player?.start()
            play.setText(R.string.pause)
        } catch (_: IllegalStateException) {
            failed()
        }
    }

    private fun pause() {
        player?.pause()
        play.setText(R.string.play)
        abandonFocus()
    }

    private fun failed() {
        releasePlayer()
        message.visibility = View.VISIBLE
        message.setText(R.string.unavailable)
        sound.isEnabled = false
        play.setText(R.string.another)
        play.isEnabled = true
    }

    private fun releasePlayer() {
        view.removeCallbacks(timeout)
        prepared = false
        val old = player
        player = null
        old?.release()
        abandonFocus()
    }

    fun dispose() {
        disposed = true
        video.holder.removeCallback(this)
        releasePlayer()
    }
}
