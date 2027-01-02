package com.voiceflow.ai.speech

internal object WhisperNative {
    init { System.loadLibrary("voiceflow_native") }
    external fun loadModel(modelPath: String): Boolean
    external fun transcribe(samples: FloatArray, language: String, threads: Int): String
}
