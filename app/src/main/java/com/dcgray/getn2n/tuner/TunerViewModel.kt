package com.dcgray.getn2n.tuner

import android.Manifest
import android.app.Application
import androidx.annotation.RequiresPermission
import androidx.core.content.edit
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.dcgray.getn2n.ScreenshotMode
import com.dcgray.getn2n.audio.Microphone
import com.dcgray.getn2n.audio.ScriptedInput
import com.dcgray.tunerkit.AndroidTuner
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * The tuner screen's state holder. Owns a [TunerEngine] and runs its audio
 * while the screen is visible ([start] and [stop]); remembers the tuning.
 *
 * [launch] holds the activity's intent extras: in a debug build, a
 * [ScreenshotMode] script there replaces the microphone.
 */
class TunerViewModel(application: Application, launch: SavedStateHandle) : AndroidViewModel(application) {

    private val prefs = application.getSharedPreferences("tuner", 0)
    private val microphone = Microphone(application)

    /** The tunings the picker offers, in order. */
    val tuningNames: List<String> = AndroidTuner.tuningNames().toList()

    private val extra = { name: String -> launch.get<Any>(name) as? String }
    private val script = ScreenshotMode.script(extra)

    private val engine = TunerEngine(
        tuningName = (ScreenshotMode.tuning(extra) ?: prefs.getString(KEY_TUNING, null))
            ?.takeIf { it in tuningNames } ?: tuningNames.first(),
        twelveString = ScreenshotMode.twelveString(extra) ?: prefs.getBoolean(KEY_TWELVE_STRING, false),
        openInput = @Suppress("MissingPermission") { script?.let(::ScriptedInput) ?: microphone.open() },
    )
    val state: StateFlow<TunerUiState> = engine.state

    private var audio: Job? = null

    /**
     * Starts the microphone. [comingBack] is true when the app returns from
     * the background: the strings may have drifted, so the checks clear (as on iOS).
     */
    @RequiresPermission(Manifest.permission.RECORD_AUDIO)
    fun start(comingBack: Boolean) {
        if (audio?.isActive == true) return
        if (comingBack) engine.startOver()
        audio = viewModelScope.launch { engine.run() }
    }

    /** Stops the microphone; the tuner keeps its state for [start]. */
    fun stop() {
        audio?.cancel()
        audio = null
    }

    fun selectTuning(name: String) {
        engine.setTuning(name, state.value.twelveString)
        if (script == null) prefs.edit { putString(KEY_TUNING, name) }
    }

    /** Switches between six and 12 strings, keeping the tuning. */
    fun setTwelveString(on: Boolean) {
        engine.setTuning(state.value.tuningName, on)
        if (script == null) prefs.edit { putBoolean(KEY_TWELVE_STRING, on) }
    }

    /** The audio job is cancelled with the scope; the engine frees the Swift tuner once it ends. */
    override fun onCleared() {
        audio?.cancel()
        engine.close()
    }

    private companion object {
        const val KEY_TUNING = "tuningName"
        const val KEY_TWELVE_STRING = "twelveString"
    }
}
