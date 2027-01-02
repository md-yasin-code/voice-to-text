package com.voiceflow.ai

import android.Manifest
import android.app.ActivityManager
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.voiceflow.ai.model.WhisperModelManager
import com.voiceflow.ai.speech.LocalAudioRecorder
import com.voiceflow.ai.speech.WhisperNative
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val Navy = Color(0xFF101827)
private val Panel = Color(0xFF1B2738)
private val Accent = Color(0xFF4C8DFF)
private val Muted = Color(0xFF9BAAC0)

class MainActivity : ComponentActivity() {
    private val recorder = LocalAudioRecorder()
    private lateinit var models: WhisperModelManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        models = WhisperModelManager(this)
        setContent { VoiceFlowScreen() }
    }

    @Composable
    private fun VoiceFlowScreen() {
        var installed by remember { mutableStateOf(models.isInstalled()) }
        var loaded by remember { mutableStateOf(false) }
        var busy by remember { mutableStateOf(false) }
        var recording by remember { mutableStateOf(false) }
        var progress by remember { mutableIntStateOf(0) }
        var status by remember { mutableStateOf(if (installed) "মডেল পাওয়া গেছে — Load model চাপুন" else "প্রথমবার ৫৭৪ MB মডেল ডাউনলোড করতে হবে") }
        var transcript by remember { mutableStateOf("") }
        var language by remember { mutableStateOf("auto") }
        val scope = rememberCoroutineScope()
        val clipboard = LocalClipboardManager.current

        fun beginRecording() {
            if (!loaded || busy || recording) return
            recording = true
            status = "শুনছি… কথা বলা শেষ হলে Stop চাপুন"
            scope.launch {
                try {
                    val samples = withContext(Dispatchers.IO) { recorder.record(30) }
                    recording = false
                    if (samples.isEmpty()) {
                        status = "কোনো অডিও পাওয়া যায়নি — আবার চেষ্টা করুন"
                        return@launch
                    }
                    busy = true
                    status = "ফোনেই অডিও থেকে টেক্সট তৈরি হচ্ছে…"
                    val result = withContext(Dispatchers.Default) {
                        WhisperNative.transcribe(samples, language, 4)
                    }
                    transcript = result.trim()
                    status = if (transcript.isBlank()) "কথা শনাক্ত হয়নি — পরিষ্কারভাবে আবার বলুন" else "Transcription complete • সম্পূর্ণ offline"
                } catch (error: Exception) {
                    status = error.message ?: "Recording বা transcription ব্যর্থ হয়েছে"
                } finally {
                    recording = false
                    busy = false
                }
            }
        }

        val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) beginRecording() else status = "Microphone permission দেওয়া হয়নি"
        }

        MaterialTheme(colorScheme = darkColorScheme(
            primary = Accent, background = Navy, surface = Panel,
            onPrimary = Color.White, onBackground = Color(0xFFEAF1FF), onSurface = Color(0xFFEAF1FF)
        )) {
            Surface(Modifier.fillMaxSize(), color = Navy) {
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("VOICEFLOW", color = Accent, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        Text("Offline Speech Studio", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                        Text("Private • On-device • বাংলা + English", color = Muted, style = MaterialTheme.typography.bodyMedium)
                    }
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Panel),
                        shape = RoundedCornerShape(24.dp),
                        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
                        border = BorderStroke(1.dp, Color(0xFF26354A))
                    ) {
                        Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("LOCAL MODEL", color = Accent, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            Text("Whisper Large V3 Turbo · Q5_0", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text("574 MB • Multilingual • Private app storage", color = Muted, style = MaterialTheme.typography.bodySmall)
                            if (busy && !loaded) LinearProgressIndicator(progress = progress / 100f, modifier = Modifier.fillMaxWidth())
                            Text(status, color = Muted, style = MaterialTheme.typography.bodySmall)
                            Button(
                                enabled = !busy && !loaded && !recording,
                                onClick = {
                                    scope.launch {
                                        busy = true
                                        progress = 0
                                        status = if (installed) "Model memory-তে load হচ্ছে…" else "মডেল ডাউনলোড হচ্ছে…"
                                        try {
                                            val modelPath = withContext(Dispatchers.IO) {
                                                val file = models.download { value -> runOnUiThread { progress = value } }.absolutePath
                                                val manager = getSystemService(ACTIVITY_SERVICE) as ActivityManager
                                                val memory = ActivityManager.MemoryInfo()
                                                manager.getMemoryInfo(memory)
                                                check(memory.availMem >= 1_500L * 1024L * 1024L) {
                                                    "মডেল লোডের আগে অন্তত ১.৫ GB available RAM দরকার। অন্য অ্যাপ বন্ধ করে আবার চেষ্টা করুন।"
                                                }
                                                check(WhisperNative.loadModel(file)) { "Whisper model load ব্যর্থ হয়েছে। পর্যাপ্ত RAM আছে কি না দেখুন।" }
                                                file
                                            }
                                            installed = true
                                            loaded = true
                                            status = "Whisper Turbo Q5 model ready — offline transcription চালু"
                                            progress = 100
                                        } catch (error: Exception) {
                                            status = error.message ?: "Model download/load failed"
                                        } finally {
                                            busy = false
                                        }
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) { Text(if (installed) "Load model" else "Download & load model") }
                        }
                    }
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Panel),
                        shape = RoundedCornerShape(24.dp),
                        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
                        border = BorderStroke(1.dp, Color(0xFF26354A))
                    ) {
                        Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("TRANSCRIPTION", color = Accent, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            Text("Recognition language", style = MaterialTheme.typography.titleSmall)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf("auto" to "Auto", "bn" to "বাংলা", "en" to "English").forEach { (code, label) ->
                                    FilterChip(selected = language == code, onClick = { language = code }, label = { Text(label) }, enabled = !recording && !busy)
                                }
                            }
                            Button(
                                enabled = loaded && !busy && !recording,
                                onClick = {
                                    if (ContextCompat.checkSelfPermission(this@MainActivity, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) beginRecording()
                                    else permission.launch(Manifest.permission.RECORD_AUDIO)
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("●  Start recording") }
                            OutlinedButton(
                                enabled = recording,
                                onClick = { recorder.stop(); status = "অডিও প্রসেস হচ্ছে…" },
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("Stop & transcribe") }
                            Text("সর্বোচ্চ ৩০ সেকেন্ড • অডিও RAM-এ থাকে, ফাইলে লেখা হয় না", color = Muted, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Panel),
                        shape = RoundedCornerShape(24.dp),
                        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
                        border = BorderStroke(1.dp, Color(0xFF26354A))
                    ) {
                        Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("YOUR TRANSCRIPT", color = Accent, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            Text(transcript.ifBlank { "আপনার কথা এখানে টেক্সট হিসেবে দেখা যাবে।" }, style = MaterialTheme.typography.bodyLarge)
                            if (transcript.isNotBlank()) {
                                OutlinedButton(onClick = { clipboard.setText(AnnotatedString(transcript)) }, modifier = Modifier.fillMaxWidth()) { Text("Copy transcript") }
                            }
                        }
                    }
                    Text("Internet is used only when you tap Download & load. Audio transcription runs locally; no audio is uploaded.", color = Muted, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}
