package com.dcgray.getn2n

import com.dcgray.getn2n.audio.ScriptedInput

/**
 * Debug builds only: launch with a script of pitches instead of the
 * microphone, so screenshots show exact, repeatable states, as in the iOS
 * app. With a script, the app skips the microphone and its permission screen.
 *
 *     adb shell am start -n com.dcgray.getn2n/.MainActivity \
 *         --es screenshot "40:0,45:0,50:-18"     # E and A tuned, D 18 cents flat
 *         --es tuningName "Drop D"               # start in that tuning (not saved)
 *         --es twelveString true                 # on a 12-string (not saved)
 *
 * Each step is `<MIDI note>:<cents>`, or `-` for silence, played for 1.5 s;
 * the last one holds. "45:-3,-" shows the A faded: heard, then gone quiet.
 *
 * Quote a value with a space for the device's shell too, e.g.
 * adb shell "am start ... --es tuningName 'Drop D'".
 * In release builds [script] is always null, and R8 drops the rest.
 */
object ScreenshotMode {
    const val SCRIPT = "screenshot"
    const val TUNING = "tuningName"
    const val TWELVE_STRING = "twelveString"

    /** The script in the launch extras, which [extra] looks up by name. */
    fun script(extra: (String) -> String?): List<ScriptedInput.Step>? =
        if (BuildConfig.DEBUG) extra(SCRIPT)?.let(ScriptedInput::parse) else null

    /** The tuning to start in, only with a script. */
    fun tuning(extra: (String) -> String?): String? =
        if (script(extra) != null) extra(TUNING) else null

    /** Whether to start on a 12-string ("true"), only with a script. */
    fun twelveString(extra: (String) -> String?): Boolean? =
        if (script(extra) != null) extra(TWELVE_STRING)?.toBooleanStrictOrNull() else null
}
