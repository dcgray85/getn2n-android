package com.dcgray.getn2n.tuner

import com.dcgray.getn2n.audio.AudioInput
import com.dcgray.getn2n.audio.AudioInputException
import com.dcgray.tunerkit.AndroidTuner
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import org.swift.swiftkit.core.ClosableSwiftArena
import org.swift.swiftkit.core.SwiftArena
import java.util.concurrent.Executors

/**
 * Runs the Swift tuner (TunerKit's `AndroidTuner`: pitch detection and the
 * tuner logic) on audio from [openInput], and publishes what to show.
 *
 * The Swift tuner isn't thread-safe and its arena is confined to the thread
 * that made it, so everything that touches it runs on one dedicated thread.
 * It lives as long as the engine, so pausing and resuming the audio keeps
 * the checks; call [startOver] to clear them. The UI talks to it only
 * through [setTuning], [startOver] and [state].
 */
class TunerEngine(
    tuningName: String,
    private val openInput: () -> AudioInput,
) : AutoCloseable {

    private sealed interface Command {
        data class SetTuning(val name: String) : Command
        data object StartOver : Command
    }

    private val executor = Executors.newSingleThreadExecutor { Thread(it, "TunerAudio") }
    private val audioThread = executor.asCoroutineDispatcher()
    private val commands = Channel<Command>(Channel.UNLIMITED)

    // Touched only on the audio thread.
    private var arena: ClosableSwiftArena? = null
    private var tuner: AndroidTuner? = null
    private var tunerSampleRate = 0
    private var tuning = tuningName

    private val _state = MutableStateFlow(
        TunerUiState(tuningName = tuningName, stringNames = AndroidTuner.stringNames(tuningName).toList())
    )
    val state: StateFlow<TunerUiState> = _state.asStateFlow()

    /** Switches tuning, which clears the checks. Takes effect with the next chunk. */
    fun setTuning(name: String) {
        _state.update { it.copy(tuningName = name, stringNames = AndroidTuner.stringNames(name).toList()) }
        commands.trySend(Command.SetTuning(name))
    }

    /** Clears the note and the checks, keeping the tuning. */
    fun startOver() {
        commands.trySend(Command.StartOver)
    }

    /**
     * Opens the input and tunes until cancelled; then closes the input.
     * If the input can't open, shows why and returns.
     */
    suspend fun run() = withContext(audioThread) {
        _state.update { it.copy(status = TunerUiState.Status.Starting, failure = null) }
        val input = try {
            openInput()
        } catch (e: AudioInputException) {
            return@withContext fail(e.message ?: "The microphone couldn't start.")
        } catch (e: SecurityException) {
            return@withContext fail("GetN2n needs permission to use the microphone.")
        }
        input.use {
            val tuner = tunerFor(input.sampleRate)
            applyCommands(tuner)
            publish(tuner)
            val chunk = FloatArray(input.sampleRate / 10)   // 0.1 s, as on iOS
            while (isActive) {
                val count = input.read(chunk)
                if (count < 0) return@withContext fail("The microphone stopped (error $count).")
                applyCommands(tuner)
                tuner.process(if (count == chunk.size) chunk else chunk.copyOf(count))
                publish(tuner)
            }
        }
    }

    /** Frees the Swift tuner. Call once, after [run] has finished. */
    override fun close() {
        commands.close()
        executor.execute {
            arena?.close()
            arena = null
            tuner = null
        }
        executor.shutdown()
    }

    /** The tuner, made (or remade, for a new sample rate) on the audio thread. */
    private fun tunerFor(sampleRate: Int): AndroidTuner {
        tuner?.takeIf { tunerSampleRate == sampleRate }?.let { return it }
        arena?.close()
        val newArena = SwiftArena.ofConfined()
        return AndroidTuner.init(sampleRate, tuning, newArena).also {
            arena = newArena
            tuner = it
            tunerSampleRate = sampleRate
        }
    }

    private fun applyCommands(tuner: AndroidTuner) {
        while (true) {
            when (val command = commands.tryReceive().getOrNull() ?: return) {
                is Command.SetTuning -> {
                    tuning = command.name
                    tuner.setTuning(command.name)
                }
                Command.StartOver -> tuner.startOver()
            }
        }
    }

    private fun publish(tuner: AndroidTuner) {
        val strings = tuner.stringNames.toList()
        _state.value = TunerUiState(
            tuningName = tuner.tuningName,
            stringNames = strings,
            status = TunerUiState.status(tuner.stateKind),
            noteName = tuner.noteName,
            octave = tuner.octave,
            cents = tuner.cents,
            isInTune = tuner.isInTune,
            heardString = tuner.heardString,
            tunedStrings = TunerUiState.tunedStrings(tuner.tunedMask, strings.size),
            allInTune = tuner.isAllInTune,
            celebrations = tuner.celebrations,
        )
    }

    private fun fail(message: String) {
        _state.update { it.copy(status = TunerUiState.Status.Failed, failure = message) }
    }
}
