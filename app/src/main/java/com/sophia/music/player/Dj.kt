package com.sophia.music.player

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.sophia.music.data.model.Song
import java.util.Locale
import kotlin.random.Random

/**
 * "DJ mode": a host voice that announces the song coming up, the way a radio
 * or Spotify's DJ does. Uses the system text-to-speech, so it works with no
 * network and no extra key. While it talks, the music ducks so the voice is
 * clear, then comes back up.
 *
 * Announcements are a little human: they pick a line and occasionally say the
 * artist first or the album, so back-to-back tracks don't all sound the same.
 */
class Dj(
    context: Context,
    /** Called with true when the host starts talking, false when it stops. */
    private val onDuck: (Boolean) -> Unit,
) {
    private val appCtx = context.applicationContext
    private var tts: TextToSpeech? = null
    private var ready = false

    init {
        tts = TextToSpeech(appCtx) { status ->
            if (status == TextToSpeech.SUCCESS) {
                tts?.setLanguage(Locale.ENGLISH)
                tts?.setSpeechRate(1.02f)
                tts?.setPitch(0.96f)
                ready = true
            }
        }
        tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String?) { onDuck(true) }
            override fun onDone(id: String?) { onDuck(false) }
            @Deprecated("Deprecated in Java")
            override fun onError(id: String?) { onDuck(false) }
        })
    }

    /** The lines a host might say, by situation. [s] is the song, [n] the one after it. */
    private fun line(s: Song, next: Song?): String {
        val a = s.artistLine.ifBlank { "unknown artist" }
        val t = s.title
        val album = s.album?.title?.takeIf { it.isNotBlank() && it != t }
        val nextPart = if (next != null) ", up next ${next.title} by ${next.artistLine.ifBlank { "unknown artist" }}" else ""
        return when (Random.nextInt(5)) {
            0 -> "Now playing, ${t} by ${a}${if (album.isNullOrBlank()) "" else ", from ${album}"}.${nextPart}"
            1 -> "Coming up, ${a}, ${t}.${nextPart}"
            2 -> "This one's ${t}, ${a}.${nextPart}"
            3 -> "Stay tuned, ${a} with ${t}.${nextPart}"
            else -> "Up next, ${t} by ${a}.${nextPart}"
        }
    }

    /** Announce [s] (the track about to start or that just started), with [next] if known. */
    fun announce(s: Song, next: Song? = null) {
        val v = tts ?: return
        if (!ready) return
        if (s.isVideo) return // no host for a music video's intro
        val text = line(s, next)
        @Suppress("DEPRECATION")
        v.speak(text, TextToSpeech.QUEUE_FLUSH, null, "sophia-dj")
    }

    fun release() {
        tts?.stop()
        tts?.shutdown()
        tts = null
    }
}
