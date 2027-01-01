package com.voiceflow.ai.overlay

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager
import android.widget.ImageButton
import android.widget.Toast
import com.voiceflow.ai.MainActivity

class FloatingOverlayService : Service() {
    private var manager: WindowManager? = null
    private var bubble: ImageButton? = null
    override fun onCreate() {
        super.onCreate()
        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel("voiceflow_service", "VoiceFlow overlay", NotificationManager.IMPORTANCE_LOW)
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
        val builder = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, "voiceflow_service") else Notification.Builder(this)
        startForeground(41, builder.setContentTitle("VoiceFlow is ready").setContentText("Floating microphone service is active").setSmallIcon(android.R.drawable.ic_btn_speak_now).build())
        if (!Settings.canDrawOverlays(this)) { stopSelf(); return }
        manager = getSystemService(WINDOW_SERVICE) as WindowManager
        bubble = ImageButton(this).apply {
            setImageResource(android.R.drawable.ic_btn_speak_now)
            contentDescription = "VoiceFlow microphone"
            setBackgroundColor(0xFF718FFF.toInt())
            setOnClickListener {
                Toast.makeText(this@FloatingOverlayService, "Open VoiceFlow to dictate and insert text.", Toast.LENGTH_SHORT).show()
                startActivity(Intent(this@FloatingOverlayService, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        }
        val params = WindowManager.LayoutParams(58, 58, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT).apply { gravity = Gravity.END or Gravity.CENTER_VERTICAL }
        manager?.addView(bubble, params)
    }
    override fun onDestroy() { bubble?.let { manager?.removeView(it) }; bubble = null; super.onDestroy() }
    override fun onBind(intent: Intent?): IBinder? = null
}