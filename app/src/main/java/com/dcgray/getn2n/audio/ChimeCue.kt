package com.dcgray.getn2n.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.Handler
import android.os.Looper
import android.text.SpannableString
import android.text.Spanned
import android.text.style.TtsSpan
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityManager
import com.dcgray.getn2n.R

/**
 * The sounds the app makes when a string earns its check: a chime, if it's
 * on, then an announcement if TalkBack is. The iOS app's ChimeCue.
 */
class ChimeCue(private val context: Context) : AutoCloseable {

    /** The chime is on. TalkBack's announcement doesn't depend on it. */
    @Volatile var chimeOn = true

    private val sounds = SoundPool.Builder()
        .setMaxStreams(1)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        )
        .build()
    private val chime = sounds.load(context, R.raw.chime, 1)
    private val accessibility = context.getSystemService(AccessibilityManager::class.java)
    private val main = Handler(Looper.getMainLooper())

    /**
     * Plays the cue without waiting for it. Returns how many milliseconds the
     * microphone will hear it for (0 when there's nothing to play). [text]
     * is what TalkBack should say; it starts with the note's letter.
     */
    fun play(text: String): Long {
        val speaks = accessibility.isEnabled && accessibility.isTouchExplorationEnabled
        if (chimeOn) sounds.play(chime, 1f, 1f, 1, 0, 1f)
        if (speaks) main.postDelayed({ announce(text) }, if (chimeOn) CHIME_MS else 0)
        return pauseMillis(text, chimeOn, speaks)
    }

    private fun announce(text: String) {
        if (!accessibility.isEnabled) return
        // The note is a letter: "A on the fifth string" isn't the word "a".
        val spoken = SpannableString(text)
        spoken.setSpan(TtsSpan.VerbatimBuilder(text.take(1)).build(), 0, 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        // An event, not a live region: a view's text would be read by itself
        // whenever TalkBack reached it.
        @Suppress("DEPRECATION")
        val event = AccessibilityEvent.obtain(AccessibilityEvent.TYPE_ANNOUNCEMENT)
        event.packageName = context.packageName
        event.className = ChimeCue::class.java.name
        event.text.add(spoken)
        accessibility.sendAccessibilityEvent(event)
    }

    override fun close() {
        main.removeCallbacksAndMessages(null)
        sounds.release()
    }

    companion object {
        private const val CHIME_MS = 350L

        /**
         * How long the tuner still hears a sound after it ends: the
         * analyzer's window (a third of a second), and a little for the
         * speaker's delay.
         */
        private const val TAIL_MS = 400L

        /**
         * TalkBack doesn't say when it has finished, so this guesses from the
         * length, at a slow normal pace: about 3 s for "E on the sixth string
         * is now in tune."
         */
        private const val SPEECH_START_MS = 400L
        private const val SPEECH_MS_PER_CHARACTER = 70L

        /** How long the microphone hears a cue; 0 when it's silent. */
        internal fun pauseMillis(text: String, chimes: Boolean, speaks: Boolean): Long {
            if (!chimes && !speaks) return 0
            return (if (chimes) CHIME_MS else 0) +
                (if (speaks && text.isNotEmpty()) SPEECH_START_MS + text.length * SPEECH_MS_PER_CHARACTER else 0) +
                TAIL_MS
        }
    }
}
