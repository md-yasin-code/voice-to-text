package com.voiceflow.ai.speech

import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import kotlin.math.max

class LocalAudioRecorder {
    @Volatile private var recording = false
    private var recorder: AudioRecord? = null

    fun record(maxSeconds: Int = 30, onStarted: () -> Unit = {}): FloatArray {
        val sampleRate = 16_000
        val minBuffer = AudioRecord.getMinBufferSize(sampleRate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        require(minBuffer > 0) { "এই ডিভাইসে microphone capture শুরু করা যায়নি।" }
        val audioRecord = AudioRecord(
            MediaRecorder.AudioSource.MIC, sampleRate,
            AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT,
            max(minBuffer, 4096)
        )
        require(audioRecord.state == AudioRecord.STATE_INITIALIZED) { "Microphone initialize হয়নি।" }
        recorder = audioRecord
        val output = FloatArray(sampleRate * maxSeconds)
        val shortBuffer = ShortArray(2048)
        var offset = 0
        recording = true
        try {
            audioRecord.startRecording()
            onStarted()
            while (recording && offset < output.size) {
                val read = audioRecord.read(shortBuffer, 0, minOf(shortBuffer.size, output.size - offset))
                if (read > 0) {
                    for (i in 0 until read) output[offset + i] = shortBuffer[i] / 32768.0f
                    offset += read
                } else if (read < 0) {
                    throw IllegalStateException("Microphone read error: $read")
                }
            }
        } finally {
            recording = false
            runCatching { audioRecord.stop() }
            audioRecord.release()
            recorder = null
        }
        return output.copyOf(offset)
    }

    fun stop() {
        recording = false
    }
}
