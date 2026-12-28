package com.dcgray.getn2n.tuner

import android.Manifest
import android.app.Application
import androidx.annotation.RequiresPermission
import androidx.core.content.edit
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.dcgray.getn2n.ScreenshotMode
import com.dcgray.getn2n.audio.ChimeCue
import com.dcgray.getn2n.audio.Microphone
import com.dcgray.getn2n.audio.ScriptedInput
import com.dcgray.tunerkit.AndroidTuner
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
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
    private val cue = ChimeCue(application).apply { chimeOn = prefs.getBoolean(KEY_CHIME, true) }

    /** The tunings the picker offers, in order. */
    val tuningNames: List<String> = AndroidTuner.tuningNames().toList()

    /** The songs in the song list, grouped by tuning. */
    val songs: List<Song> = Song.all()

    private val _song = MutableStateFlow<Song?>(null)

    /**
     * The song picked from the list, until the tuning changes to another.
     * Not saved: the next launch keeps its tuning, but not the song.
     */
    val song: StateFlow<Song?> = _song.asStateFlow()

    private val extra = { name: String -> launch.get<Any>(name) as? String }
    private val script = ScreenshotMode.script(extra)

    private val engine = TunerEngine(
        tuningName = (ScreenshotMode.tuning(extra) ?: prefs.getString(KEY_TUNING, null))
            ?.takeIf { it in tuningNames } ?: tuningNames.first(),
        twelveString = ScreenshotMode.twelveString(extra) ?: prefs.getBoolean(KEY_TWELVE_STRING, false),
        openInput = @Suppress("MissingPermission") { script?.let(::ScriptedInput) ?: microphone.open() },
        onCheck = cue::play,
    )
    val state: StateFlow<TunerUiState> = engine.state

    private val _chimeOn = MutableStateFlow(cue.chimeOn)

    /** Whether a string that comes into tune chimes. Saved. */
    val chimeOn: StateFlow<Boolean> = _chimeOn.asStateFlow()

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
        // Another tuning, picked from the menu: no longer tuning for the song.
        if (_song.value?.tuningName != name) _song.value = null
    }

    /** Switches to [song]'s tuning. Six or 12 strings stays as it is: that's the player's guitar. */
    fun selectSong(song: Song) {
        _song.value = song
        // Already in its tuning: keep the checks.
        if (song.tuningName != state.value.tuningName) selectTuning(song.tuningName)
    }

    /** Switches between six and 12 strings, keeping the tuning. */
    fun setTwelveString(on: Boolean) {
        engine.setTuning(state.value.tuningName, on)
        if (script == null) prefs.edit { putBoolean(KEY_TWELVE_STRING, on) }
    }

    fun setChimeOn(on: Boolean) {
        cue.chimeOn = on
        _chimeOn.value = on
        prefs.edit { putBoolean(KEY_CHIME, on) }
    }

    /** The audio job is cancelled with the scope; the engine frees the Swift tuner once it ends. */
    override fun onCleared() {
        audio?.cancel()
        engine.close()
        cue.close()
    }

    private companion object {
        const val KEY_TUNING = "tuningName"
        const val KEY_TWELVE_STRING = "twelveString"
        const val KEY_CHIME = "chime"
    }
}
