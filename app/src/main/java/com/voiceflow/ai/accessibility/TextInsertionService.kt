package com.voiceflow.ai.accessibility
import android.accessibilityservice.AccessibilityService
import android.content.*
import android.os.Bundle
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.content.ClipData
import android.content.ClipboardManager
import com.voiceflow.ai.session.DictationService
import androidx.core.content.ContextCompat

class TextInsertionService : AccessibilityService() {
    private val handler = Handler(Looper.getMainLooper())
    private var firstDownAt = 0L
    private var firstConsumed = false
    private var sessionActive = false
    private var volumeHeld = false
    private val volumeRepeat = object : Runnable {
        override fun run() {
            if (volumeHeld && firstDownAt == 0L && !sessionActive) {
                val audio = getSystemService(Context.AUDIO_SERVICE) as android.media.AudioManager
                audio.adjustStreamVolume(android.media.AudioManager.STREAM_MUSIC, android.media.AudioManager.ADJUST_RAISE, 0)
                handler.postDelayed(this, 120L)
            }
        }
    }
    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}
    override fun onInterrupt() {}
    override fun onKeyEvent(event: KeyEvent): Boolean {
        if (event.keyCode != KeyEvent.KEYCODE_VOLUME_UP) return false
        val now = android.os.SystemClock.elapsedRealtime()
        if (event.action == KeyEvent.ACTION_DOWN) {
            if (event.repeatCount > 0) return firstConsumed
            volumeHeld = true
            if (sessionActive) {
                startService(Intent(this, DictationService::class.java).setAction(DictationService.ACTION_STOP))
                sessionActive = false; return true
            }
            if (firstDownAt != 0L && now - firstDownAt <= 400L) {
                handler.removeCallbacksAndMessages(null); firstDownAt = 0L; firstConsumed = true; sessionActive = true
                try {
                    startForegroundService(Intent(this, DictationService::class.java).setAction(DictationService.ACTION_START))
                    vibrate(true)
                } catch (_: RuntimeException) {
                    sessionActive = false
                    vibrate(false)
                    android.widget.Toast.makeText(this, "Android এই মুহূর্তে background microphone চালু করতে দেয়নি। অ্যাপ খুলে Start চাপুন।", android.widget.Toast.LENGTH_LONG).show()
                }
                return true
            }
            firstDownAt = now; firstConsumed = true
            handler.postDelayed({
                if (firstDownAt != 0L) {
                    val audio = getSystemService(Context.AUDIO_SERVICE) as android.media.AudioManager
                    audio.adjustStreamVolume(android.media.AudioManager.STREAM_MUSIC, android.media.AudioManager.ADJUST_RAISE, 0)
                    firstDownAt = 0L
                    if (volumeHeld) handler.postDelayed(volumeRepeat, 120L) else firstConsumed = false
                }
            }, 400L)
            return true
        }
        volumeHeld = false
        handler.removeCallbacks(volumeRepeat)
        if (firstDownAt == 0L) firstConsumed = false
        return firstConsumed
    }
    override fun onServiceConnected() {
        super.onServiceConnected()
        ContextCompat.registerReceiver(this, insertReceiver, IntentFilter(DictationService.ACTION_INSERT), ContextCompat.RECEIVER_NOT_EXPORTED)
    }
    private val insertReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val value = intent?.getStringExtra("text").orEmpty()
            if (value.isNotBlank()) {
                val passwordField = isPasswordFieldFocused()
                val ok = if (passwordField) false else insertAtSelection(value)
                if (!ok && passwordField) {
                    android.widget.Toast.makeText(this@TextInsertionService, "Password field detected. Nothing inserted or copied.", android.widget.Toast.LENGTH_LONG).show()
                } else if (!ok) {
                    val cm = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("VoiceFlow transcript", value))
                    android.widget.Toast.makeText(this@TextInsertionService, "Insertion failed; text copied.", android.widget.Toast.LENGTH_LONG).show()
                }
                sessionActive = false; vibrate(false)
            }
        }
    }
    private fun insertAtSelection(insert: String): Boolean {
        val root = rootInActiveWindow ?: return false
        val node = findFocused(root) ?: return false
        if (node.isPassword) return false
        val old = node.text?.toString().orEmpty()
        val start = node.textSelectionStart.coerceIn(0, old.length)
        val end = node.textSelectionEnd.coerceIn(start, old.length)
        val updated = old.substring(0, start) + insert + old.substring(end)
        val args = Bundle().apply { putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, updated) }
        if (!node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)) return false
        val cursor = start + insert.length
        node.performAction(AccessibilityNodeInfo.ACTION_SET_SELECTION, Bundle().apply {
            putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_START_INT, cursor)
            putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_END_INT, cursor)
        })
        return true
    }
    private fun isPasswordFieldFocused(): Boolean {
        val root = rootInActiveWindow ?: return false
        return findFocused(root)?.isPassword == true
    }
    private fun findFocused(n: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        if (n.isFocused && n.isEditable && n.isEnabled) return n
        for (i in 0 until n.childCount) { val child=n.getChild(i) ?: continue; val found=findFocused(child); if (found!=null) return found }
        return null
    }
    private fun vibrate(start: Boolean) {
        val v=getSystemService(VIBRATOR_SERVICE) as android.os.Vibrator
        if (Build.VERSION.SDK_INT >= 26) v.vibrate(android.os.VibrationEffect.createOneShot(if(start)45 else 90, if(start)90 else 150))
        else @Suppress("DEPRECATION") v.vibrate(if(start)45 else 90)
    }
    override fun onDestroy() { runCatching { unregisterReceiver(insertReceiver) }; handler.removeCallbacksAndMessages(null); super.onDestroy() }
}
