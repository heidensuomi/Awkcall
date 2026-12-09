package com.awkcall.hei.app.call

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.Ringtone
import android.media.RingtoneManager
import android.net.Uri

/** Plays a ringtone with audio focus. Falls back to the system defaults if the chosen one fails. */
class Ringer(context: Context) {
    private val context = context.applicationContext
    private val audio = this.context.getSystemService(AudioManager::class.java)
    private var ringtone: Ringtone? = null
    private var focus: AudioFocusRequest? = null

    private val attrs = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()

    fun play(uriString: String, volumePercent: Int, loop: Boolean): Boolean {
        stop()
        val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
            .setAudioAttributes(attrs)
            .setOnAudioFocusChangeListener { change ->
                if (change == AudioManager.AUDIOFOCUS_LOSS) stop()
            }
            .build()
        audio.requestAudioFocus(request)
        focus = request

        for (uri in candidates(uriString)) {
            val rt = RingtoneManager.getRingtone(context, uri) ?: continue
            rt.audioAttributes = attrs
            rt.isLooping = loop
            rt.volume = (volumePercent / 100f).coerceIn(0f, 1f)
            rt.play()
            if (rt.isPlaying) {
                ringtone = rt
                return true
            }
            rt.stop()
        }
        abandonFocus()
        return false
    }

    fun stop() {
        ringtone?.stop()
        ringtone = null
        abandonFocus()
    }

    private fun abandonFocus() {
        focus?.let { audio.abandonAudioFocusRequest(it) }
        focus = null
    }

    private fun candidates(uriString: String): List<Uri> = buildList {
        if (uriString.isNotEmpty()) add(Uri.parse(uriString))
        add(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE))
        add(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION))
    }
}
