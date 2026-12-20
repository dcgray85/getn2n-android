package com.dcgray.getn2n.audio

import android.Manifest
import android.content.Context
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.MediaRecorder
import androidx.annotation.RequiresPermission

/**
 * Opens the device microphone with AudioRecord: 48 kHz, mono, float samples.
 *
 * It prefers the UNPROCESSED source (no automatic gain or noise
 * suppression, like iOS's measurement mode) where the device supports it,
 * and otherwise VOICE_RECOGNITION, which also skips most processing.
 * Plain MIC can apply gain control that pumps a decaying string.
 */
class Microphone(private val context: Context) {

    @RequiresPermission(Manifest.permission.RECORD_AUDIO)
    fun open(): AudioInput {
        val audioManager = context.getSystemService(AudioManager::class.java)
        val unprocessed = audioManager
            .getProperty(AudioManager.PROPERTY_SUPPORT_AUDIO_SOURCE_UNPROCESSED) == "true"
        val source = if (unprocessed) MediaRecorder.AudioSource.UNPROCESSED
                     else MediaRecorder.AudioSource.VOICE_RECOGNITION

        val minBuffer = AudioRecord.getMinBufferSize(SAMPLE_RATE, CHANNEL, ENCODING)
        if (minBuffer <= 0) {
            throw AudioInputException("This device can't record audio in the format the tuner needs.")
        }
        // Room for a few 0.1 s chunks, so a slow read doesn't drop audio.
        val bufferBytes = maxOf(minBuffer, SAMPLE_RATE / 10 * Float.SIZE_BYTES * 4)

        val record = AudioRecord.Builder()
            .setAudioSource(source)
            .setAudioFormat(
                AudioFormat.Builder()
                    .setSampleRate(SAMPLE_RATE)
                    .setChannelMask(CHANNEL)
                    .setEncoding(ENCODING)
                    .build()
            )
            .setBufferSizeInBytes(bufferBytes)
            .build()

        if (record.state != AudioRecord.STATE_INITIALIZED) {
            record.release()
            throw AudioInputException(NO_INPUT)
        }
        record.startRecording()
        if (record.recordingState != AudioRecord.RECORDSTATE_RECORDING) {
            record.release()
            throw AudioInputException(NO_INPUT)
        }

        return object : AudioInput {
            override val sampleRate = record.sampleRate

            override fun read(buffer: FloatArray): Int =
                record.read(buffer, 0, buffer.size, AudioRecord.READ_BLOCKING)

            override fun close() {
                record.stop()
                record.release()
            }
        }
    }

    private companion object {
        const val SAMPLE_RATE = 48_000
        const val CHANNEL = AudioFormat.CHANNEL_IN_MONO
        const val ENCODING = AudioFormat.ENCODING_PCM_FLOAT
        const val NO_INPUT = "No microphone input is available. Another app or a phone call " +
            "may be using it. Close it, then switch back to GetN2n."
    }
}
