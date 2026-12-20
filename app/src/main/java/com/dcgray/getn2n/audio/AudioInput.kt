package com.dcgray.getn2n.audio

/**
 * A running source of mono audio, -1..1: the microphone, or a synthetic
 * signal in tests. Used from one thread at a time.
 */
interface AudioInput : AutoCloseable {
    /** Samples per second, as the hardware actually runs. */
    val sampleRate: Int

    /**
     * Fills [buffer], blocking until it's full. Returns the number of
     * samples read, or a negative number if the input failed.
     */
    fun read(buffer: FloatArray): Int
}

/** The audio couldn't start; [message] is shown to the user. */
class AudioInputException(message: String) : Exception(message)
