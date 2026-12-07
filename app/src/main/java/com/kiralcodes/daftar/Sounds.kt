package com.kiralcodes.daftar

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Handler
import android.os.Looper

/**
 * Plays the app sounds. Nothing plays when the setting is off or the phone is on silent or vibrate.
 * Sounds are short and use the touch-feedback audio route, so they follow the phone's system volume.
 */
object Sounds {
    private val main = Handler(Looper.getMainLooper())
    private var lastSemanticMs = 0L
    private val cache = HashMap<Sfx, ShortArray>()
    private var pendingTap: Runnable? = null

    private fun allowed(context: Context): Boolean {
        if (!Store.soundsOn(context)) return false
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return false
        return am.ringerMode == AudioManager.RINGER_MODE_NORMAL
    }

    /** A touch tick. It waits a moment and is dropped if a save or delete sound starts in between, so the two never stack. */
    fun tap(context: Context) {
        val app = context.applicationContext
        pendingTap?.let { main.removeCallbacks(it) }
        val r = Runnable { if (System.currentTimeMillis() - lastSemanticMs > 350) play(app, Sfx.TAP) }
        pendingTap = r
        main.postDelayed(r, 70)
    }

    fun event(context: Context, sfx: Sfx) {
        lastSemanticMs = System.currentTimeMillis()
        pendingTap?.let { main.removeCallbacks(it) }
        play(context.applicationContext, sfx)
    }

    private fun play(context: Context, sfx: Sfx) {
        if (!allowed(context)) return
        try {
            val pcm = cache.getOrPut(sfx) { SoundLogic.render(sfx) }
            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build(),
                )
                .setAudioFormat(
                    AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(SoundLogic.RATE).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build(),
                )
                .setBufferSizeInBytes(pcm.size * 2)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
            track.write(pcm, 0, pcm.size)
            track.play()
            val ms = pcm.size * 1000L / SoundLogic.RATE
            main.postDelayed({ try { track.release() } catch (_: Exception) {} }, ms + 150)
        } catch (_: Exception) {
            // A sound that cannot play must never break saving.
        }
    }
}
