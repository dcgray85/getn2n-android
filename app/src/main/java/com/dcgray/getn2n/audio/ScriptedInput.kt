package com.dcgray.getn2n.audio

import kotlin.math.PI
import kotlin.math.pow
import kotlin.math.sin

/**
 * Plays a script of held pitches instead of the microphone, in real time:
 * for screenshots and for trying the screen on an emulator, whose microphone
 * hears nothing. The same signal as the iOS app's FakeAudioSource: a string's
 * fundamental and three harmonics, each step held for [Step.seconds], and the
 * last one held for good.
 */
class ScriptedInput(private val steps: List<Step>) : AudioInput {

    /**
     * [midiNumber] (40 is the low E, 45 the A), [cents] off it, for [seconds].
     * A null [midiNumber] is a rest: silence, as when a string dies away.
     */
    data class Step(val midiNumber: Int?, val cents: Double = 0.0, val seconds: Double = 1.5)

    init {
        require(steps.isNotEmpty()) { "A script needs at least one step" }
    }

    override val sampleRate = 48_000

    private var phase = 0.0
    private var samplesPlayed = 0L
    private var startedAt = 0L

    override fun read(buffer: FloatArray): Int {
        if (startedAt == 0L) startedAt = System.nanoTime()
        val frequency = frequencyAt(samplesPlayed.toDouble() / sampleRate)
        if (frequency == null) {
            buffer.fill(0f)
        } else {
            val phaseStep = 2 * PI * frequency / sampleRate
            for (i in buffer.indices) {
                buffer[i] = HARMONICS.sumOf { (multiple, amplitude) -> amplitude * sin(phase * multiple) }.toFloat()
                phase += phaseStep
            }
        }
        samplesPlayed += buffer.size

        // Deliver no faster than real time, as the microphone does.
        val dueAt = startedAt + samplesPlayed * 1_000_000_000L / sampleRate
        val wait = (dueAt - System.nanoTime()) / 1_000_000
        if (wait > 0) Thread.sleep(wait)
        return buffer.size
    }

    override fun close() {}

    /** Hz to play [time] seconds in, or null for silence. */
    private fun frequencyAt(time: Double): Double? {
        var stepEnd = 0.0
        val step = steps.firstOrNull { stepEnd += it.seconds; time < stepEnd } ?: steps.last()
        val midi = step.midiNumber ?: return null
        return 440.0 * 2.0.pow((midi - 69) / 12.0 + step.cents / 1200)
    }

    companion object {
        private val HARMONICS = listOf(1.0 to 0.5, 2.0 to 0.25, 3.0 to 0.12, 4.0 to 0.06)

        /**
         * Parses a script like "40:0,45:0,50:-18": steps of `<MIDI note>:<cents>`,
         * cents optional; `-` is a rest. Returns null if there's no valid step.
         */
        fun parse(script: String): List<Step>? = script.split(",").mapNotNull { part ->
            val fields = part.split(":").map(String::trim)
            if (fields.first() == "-") return@mapNotNull Step(null)
            val midi = fields.first().toIntOrNull() ?: return@mapNotNull null
            Step(midi, fields.getOrNull(1)?.toDoubleOrNull() ?: 0.0)
        }.ifEmpty { null }
    }
}
