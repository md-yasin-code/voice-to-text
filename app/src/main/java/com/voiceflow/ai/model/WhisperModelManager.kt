package com.voiceflow.ai.model

import android.content.Context
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

class WhisperModelManager(context: Context) {
    private val modelFile = File(context.filesDir, MODEL_FILE)
    fun isInstalled(): Boolean = modelFile.isFile && modelFile.length() > 0L
    fun path(): String = modelFile.absolutePath

    fun download(onProgress: (Int) -> Unit): File {
        if (modelFile.exists() && modelFile.length() == EXPECTED_BYTES && sha256(modelFile) == SHA256) {
            onProgress(100)
            return modelFile
        }
        val usable = modelFile.parentFile?.usableSpace ?: 0L
        require(usable >= EXPECTED_BYTES + 100L * 1024L * 1024L) { "মডেল ডাউনলোডের জন্য অন্তত ৭০০ MB খালি জায়গা রাখুন।" }
        val partial = File(modelFile.parentFile, "$MODEL_FILE.part")
        val connection = (URL(MODEL_URL).openConnection() as HttpURLConnection).apply {
            connectTimeout = 20_000
            readTimeout = 60_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "VoiceFlow-Android")
        }
        try {
            connection.connect()
            require(connection.responseCode in 200..299) { "Model server error: HTTP ${connection.responseCode}" }
            val total = connection.contentLengthLong.takeIf { it > 0 } ?: EXPECTED_BYTES
            connection.inputStream.buffered().use { input ->
                FileOutputStream(partial).use { output ->
                    val buffer = ByteArray(1024 * 1024)
                    var copied = 0L
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        copied += read
                        onProgress(((copied * 100 / total).coerceIn(0, 99)).toInt())
                    }
                    output.fd.sync()
                    require(copied == EXPECTED_BYTES) { "মডেল ফাইলের আকার মেলেনি। আবার ডাউনলোড করুন।" }
                }
            }
            require(sha256(partial) == SHA256) { "মডেলের SHA-256 যাচাই ব্যর্থ হয়েছে। ফাইলটি ব্যবহার করা হবে না।" }
            if (modelFile.exists()) modelFile.delete()
            check(partial.renameTo(modelFile)) { "মডেল ফাইল সংরক্ষণ করা যায়নি।" }
            onProgress(100)
            return modelFile
        } catch (error: Exception) {
            partial.delete()
            throw error
        } finally {
            connection.disconnect()
        }
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().buffered().use { input ->
            val buffer = ByteArray(1024 * 1024)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    companion object {
        const val MODEL_FILE = "ggml-large-v3-turbo-q5_0.bin"
        const val MODEL_URL = "https://huggingface.co/ggerganov/whisper.cpp/resolve/0b364b566045a405be7225ee1e415a073e04da77/ggml-large-v3-turbo-q5_0.bin"
        const val SHA256 = "394221709cd5ad1f40c46e6031ca61bce88931e6e088c188294c6d5a55ffa7e2"
        const val EXPECTED_BYTES = 574_041_195L
    }
}
