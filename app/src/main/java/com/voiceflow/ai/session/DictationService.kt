package com.voiceflow.ai.session
import android.app.*
import android.content.Intent
import android.os.*
import android.speech.*
import android.content.pm.ServiceInfo
import androidx.core.app.NotificationCompat

class DictationService : Service() {
    private var recognizer: SpeechRecognizer? = null
    private val handler = Handler(Looper.getMainLooper())
    private var startedAt = 0L
    private var ended = false
    private val hardStop = Runnable { finish("Timeout: 30-second cap") }
    override fun onCreate() { super.onCreate(); createChannel() }
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) { ACTION_STOP -> finish("Stopped manually"); ACTION_START -> startRecognition() }
        return START_NOT_STICKY
    }
    private fun startRecognition() {
        if (recognizer != null) return
        if (Build.VERSION.SDK_INT < 31 || !SpeechRecognizer.isOnDeviceRecognitionAvailable(this)) {
            publish("", "এই ফোনে Android on-device speech recognizer পাওয়া যায়নি। Network fallback বন্ধ।")
            stopSelf(); return
        }
        val n = notification("Listening — tap Stop to end")
        if (Build.VERSION.SDK_INT >= 34) startForeground(NOTIFICATION_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE) else startForeground(NOTIFICATION_ID, n)
        startedAt = SystemClock.elapsedRealtime(); ended = false
        handler.postDelayed(hardStop, 30_000)
        publish("", "Listening… speak now")
        recognizer = SpeechRecognizer.createOnDeviceSpeechRecognizer(this).also { sr ->
            sr.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {}
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() { handler.postDelayed({ if (!ended) sr.stopListening() }, 3_000) }
                override fun onError(error: Int) { finish("Recognition error: $error") }
                override fun onResults(results: Bundle?) {
                    val transcript = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                    val elapsed = SystemClock.elapsedRealtime() - startedAt
                    val mem = android.os.Debug.MemoryInfo().also { android.os.Debug.getMemoryInfo(it) }
                    if (transcript.isBlank()) finish("No speech detected")
                    else {
                        publish(transcript, "Done • ${elapsed} ms • PSS ${mem.totalPss} KB")
                        sendBroadcast(Intent(ACTION_INSERT).setPackage(packageName).putExtra("text", transcript))
                        finishForegroundOnly()
                    }
                }
                override fun onPartialResults(partialResults: Bundle?) {}
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
            val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "bn-BD")
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
                putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            }
            sr.startListening(i)
        }
    }
    private fun finish(message: String) {
        if (ended) return
        ended = true; handler.removeCallbacksAndMessages(null)
        recognizer?.cancel(); recognizer?.destroy(); recognizer = null
        publish("", message); finishForegroundOnly()
    }
    private fun finishForegroundOnly() { stopForeground(STOP_FOREGROUND_REMOVE); stopSelf() }
    private fun publish(text: String, status: String) {
        sendBroadcast(Intent(ACTION_UPDATE).setPackage(packageName).putExtra("text", text).putExtra("status", status))
        getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, notification(status))
    }
    private fun notification(message: String): Notification {
        val stop = PendingIntent.getService(this, 1, Intent(this, DictationService::class.java).setAction(ACTION_STOP), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        return NotificationCompat.Builder(this, CHANNEL).setSmallIcon(android.R.drawable.ic_btn_speak_now).setContentTitle("VoiceFlow Benchmark").setContentText(message).addAction(0, "Stop", stop).setOngoing(true).build()
    }
    private fun createChannel() { if (Build.VERSION.SDK_INT >= 26) getSystemService(NotificationManager::class.java).createNotificationChannel(NotificationChannel(CHANNEL, "VoiceFlow session", NotificationManager.IMPORTANCE_LOW)) }
    override fun onBind(intent: Intent?) = null
    override fun onDestroy() { handler.removeCallbacksAndMessages(null); recognizer?.destroy(); recognizer = null; super.onDestroy() }
    companion object {
        const val ACTION_START = "com.voiceflow.ai.START"
        const val ACTION_STOP = "com.voiceflow.ai.STOP"
        const val ACTION_UPDATE = "com.voiceflow.ai.UPDATE"
        const val ACTION_INSERT = "com.voiceflow.ai.INSERT"
        private const val CHANNEL = "vf_benchmark"
        private const val NOTIFICATION_ID = 701
    }
}
