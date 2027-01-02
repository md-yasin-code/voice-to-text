package com.voiceflow.ai.session

import android.app.*
import android.content.Intent
import android.os.*
import android.speech.*
import android.content.pm.ServiceInfo
import androidx.core.app.NotificationCompat

private sealed interface RecognitionFailure {
    data object DeviceRecognizerUnavailable : RecognitionFailure
    data object NoSpeech : RecognitionFailure
    data class ProviderError(val code: Int) : RecognitionFailure
    data object StartFailed : RecognitionFailure

    fun message(): String = when (this) {
        DeviceRecognizerUnavailable -> "এই ফোনে Android on-device speech recognizer পাওয়া যায়নি। Network fallback বন্ধ।"
        NoSpeech -> "কোনো speech পাওয়া যায়নি। আবার চেষ্টা করুন।"
        is ProviderError -> "Recognition error: $code"
        StartFailed -> "রেকর্ডিং শুরু করা যায়নি। Microphone permission ও speech service পরীক্ষা করুন।"
    }
}

class DictationService : Service() {
    private var recognizer: SpeechRecognizer? = null
    private val handler = Handler(Looper.getMainLooper())
    private var startedAt = 0L
    private var stopRequestedAt = 0L
    private var peakPssKb = 0
    private var ended = false

    private val memorySampler = object : Runnable {
        override fun run() {
            if (!ended) {
                val info = Debug.MemoryInfo()
                Debug.getMemoryInfo(info)
                peakPssKb = maxOf(peakPssKb, info.totalPss)
                handler.postDelayed(this, 250L)
            }
        }
    }

    private val hardStop = Runnable { requestStop() }
    private val stopWatchdog = Runnable {
        if (!ended) finish("Recognition timed out while stopping. Please try again.")
    }

    override fun onCreate() {
        super.onCreate()
        createChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> requestStop()
            ACTION_START -> startRecognition()
            else -> stopSelf(startId)
        }
        return START_NOT_STICKY
    }

    private fun startRecognition() {
        if (recognizer != null) return
        if (Build.VERSION.SDK_INT < 31 || !SpeechRecognizer.isOnDeviceRecognitionAvailable(this)) {
            finish(RecognitionFailure.DeviceRecognizerUnavailable.message())
            return
        }

        try {
            val n = notification("Listening — tap Stop to end")
            if (Build.VERSION.SDK_INT >= 34) {
                startForeground(NOTIFICATION_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
            } else {
                startForeground(NOTIFICATION_ID, n)
            }

            startedAt = SystemClock.elapsedRealtime()
            stopRequestedAt = 0L
            peakPssKb = 0
            ended = false
            handler.postDelayed(hardStop, 30_000L)
            handler.post(memorySampler)
            publish("", "Listening… speak now")

            val sr = SpeechRecognizer.createOnDeviceSpeechRecognizer(this)
            recognizer = sr
            sr.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {}
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {
                    if (stopRequestedAt == 0L) stopRequestedAt = SystemClock.elapsedRealtime()
                    handler.postDelayed({ if (!ended) runCatching { sr.stopListening() } }, 3_000L)
                }
                override fun onError(error: Int) {
                    finish(RecognitionFailure.ProviderError(error).message())
                }
                override fun onResults(results: Bundle?) {
                    if (ended) return
                    val transcript = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull().orEmpty()
                    val now = SystemClock.elapsedRealtime()
                    if (stopRequestedAt == 0L) stopRequestedAt = now
                    val stopToText = now - stopRequestedAt
                    val total = now - startedAt
                    if (transcript.isBlank()) {
                        finish(RecognitionFailure.NoSpeech.message())
                    } else {
                        publish(
                            transcript,
                            "Total ${total} ms • stop→text ${stopToText} ms • peak PSS ${peakPssKb} KB"
                        )
                        sendBroadcast(
                            Intent(ACTION_INSERT).setPackage(packageName).putExtra("text", transcript)
                        )
                        finishForegroundOnly()
                    }
                }
                override fun onPartialResults(partialResults: Bundle?) {}
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })

            val request = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "bn-BD")
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
                putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            }
            sr.startListening(request)
        } catch (_: SecurityException) {
            finish("Microphone permission denied or unavailable.")
        } catch (_: RuntimeException) {
            finish(RecognitionFailure.StartFailed.message())
        }
    }

    private fun requestStop() {
        if (ended) return
        val active = recognizer ?: run {
            finish("No active recording")
            return
        }
        if (stopRequestedAt == 0L) stopRequestedAt = SystemClock.elapsedRealtime()
        handler.removeCallbacks(hardStop)
        handler.removeCallbacks(stopWatchdog)
        handler.postDelayed(stopWatchdog, 5_000L)
        runCatching { active.stopListening() }
            .onFailure { finish("Could not stop recognition cleanly. Please try again.") }
    }

    private fun finish(message: String) {
        if (ended) return
        ended = true
        handler.removeCallbacksAndMessages(null)
        runCatching { recognizer?.cancel() }
        runCatching { recognizer?.destroy() }
        recognizer = null
        publish("", message)
        finishForegroundOnly()
    }

    private fun finishForegroundOnly() {
        ended = true
        handler.removeCallbacksAndMessages(null)
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun publish(text: String, status: String) {
        getSharedPreferences("benchmark_results", MODE_PRIVATE).edit()
            .putString("text", text)
            .putString("status", status)
            .apply()
        sendBroadcast(
            Intent(ACTION_UPDATE).setPackage(packageName)
                .putExtra("text", text).putExtra("status", status)
        )
        if (Build.VERSION.SDK_INT >= 26) {
            getSystemService(NotificationManager::class.java)
                .notify(NOTIFICATION_ID, notification(status))
        }
    }

    private fun notification(message: String): Notification {
        val stop = PendingIntent.getService(
            this, 1,
            Intent(this, DictationService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle("VoiceFlow Benchmark")
            .setContentText(message)
            .addAction(0, "Stop", stop)
            .setOngoing(true)
            .build()
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            getSystemService(NotificationManager::class.java).createNotificationChannel(
                NotificationChannel(CHANNEL, "VoiceFlow session", NotificationManager.IMPORTANCE_LOW)
            )
        }
    }

    override fun onBind(intent: Intent?) = null

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        runCatching { recognizer?.destroy() }
        recognizer = null
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "com.voiceflow.ai.START"
        const val ACTION_STOP = "com.voiceflow.ai.STOP"
        const val ACTION_UPDATE = "com.voiceflow.ai.UPDATE"
        const val ACTION_INSERT = "com.voiceflow.ai.INSERT"
        private const val CHANNEL = "vf_benchmark"
        private const val NOTIFICATION_ID = 701
    }
}
