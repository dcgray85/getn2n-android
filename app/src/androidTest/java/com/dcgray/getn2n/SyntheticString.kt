package com.dcgray.getn2n

import com.dcgray.getn2n.audio.AudioInput
import kotlin.math.PI
import kotlin.math.sin

const val SAMPLE_RATE = 48_000

/** A plucked string at [hz] (fundamental plus three fading harmonics), [seconds] long. */
fun pluck(hz: Double, seconds: Double = 2.0): FloatArray {
    val amplitudes = doubleArrayOf(0.50, 0.25, 0.12, 0.06)
    return FloatArray((seconds * SAMPLE_RATE).toInt()) { n ->
        val t = n.toDouble() / SAMPLE_RATE
        amplitudes.indices.sumOf { h -> amplitudes[h] * sin(2 * PI * hz * (h + 1) * t) }.toFloat()
    }
}

/** Splits audio into the 0.1 s chunks the microphone delivers. */
fun chunks(samples: FloatArray): List<FloatArray> =
    samples.indices.step(SAMPLE_RATE / 10).map { samples.copyOfRange(it, minOf(it + SAMPLE_RATE / 10, samples.size)) }

/** Cents from [reference] to [hz]. */
fun cents(hz: Double, reference: Double) = 1200 * kotlin.math.log2(hz / reference)

/** Shifts [hz] by [cents]. */
fun detune(hz: Double, cents: Double) = hz * Math.pow(2.0, cents / 1200)

/**
 * Stands in for the microphone: plays [script] (audio returned in the order
 * given), then silence. Reads don't block, so tests run faster than real time.
 */
class SyntheticInput(script: List<FloatArray>) : AudioInput {
    private val audio = script.fold(FloatArray(0)) { all, part -> all + part }
    private var position = 0
    var closed = false; private set

    override val sampleRate = SAMPLE_RATE

    override fun read(buffer: FloatArray): Int {
        for (i in buffer.indices) {
            buffer[i] = if (position < audio.size) audio[position++] else 0f
        }
        return buffer.size
    }

    override fun close() { closed = true }
}
