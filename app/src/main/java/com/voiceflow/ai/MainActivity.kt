package com.voiceflow.ai

import android.Manifest
import android.app.ActivityManager
import android.content.pm.PackageManager
import android.media.AudioRecord
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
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
private val Surface = Color(0xFF1B2738)
private val Accent = Color(0xFF4C8DFF)
private val Muted = Color(0xFF9BAAC0)

class MainActivity : ComponentActivity() {
    private lateinit var models: WhisperModelManager
    private val recorder = LocalAudioRecorder()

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
        var status by remember { mutableStateOf(if (installed) "মডেল প্রস্তুত — Load চাপুন" else "প্রথমবার ৫৭৪ MB মডেল ডাউনলোড করতে হবে") }
        var transcript by remember { mutableStateOf("") }
        var language by remember { mutableStateOf("auto") }
        val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) startRecording { recording = it; status = if (it) "শুনছি… স্বাভাবিকভাবে কথা বলুন" else "অডিও প্রসেস হচ্ছে…" }
            else status = "Microphone permission দেওয়া হয়নি"
        }

        MaterialTheme(colorScheme = darkColorScheme(
            primary = Accent, background = Navy, surface = Surface,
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
                        Text("Private • On-device • Bengali + English", color = Muted, style = MaterialTheme.typography.bodyMedium)
                    }
                    Card(colors = CardDefaults.cardColors(containerColor = Surface), shape = RoundedCornerShape(24.dp)) {
                        Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("LOCAL MODEL", color = Accent, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            Text("Whisper Large V3 Turbo · Q5_0", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text("574 MB • multilingual • model stays in private app storage", color = Muted, style = MaterialTheme.typography.bodySmall)
                            if (busy && !loaded) LinearProgressIndicator(progress = { progress / 100f }, modifier = Modifier.fillMaxWidth())
                            Text(status, color = Muted, style = MaterialTheme.typography.bodySmall)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    enabled = !busy && !loaded,
                                    onClick = { installAndLoad { p -> progress = p } },
                                    modifier = Modifier.weight(1f)
                                ) { Text(if (installed) "Load model" else "Download & load") }
                                OutlinedButton(enabled = loaded && !busy, onClick = { loaded = false; status = "Model unload requires app restart" }) { Text("Info") }
                            }
                        }
                    }
                    Card(colors = CardDefaults.cardColors(containerColor = Surface), shape = RoundedCornerShape(24.dp)) {
                        Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("TRANSCRIPTION", color = Accent, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            Text("Language", style = MaterialTheme.typography.titleSmall)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf("auto" to "Auto", "bn" to "বাংলা", "en" to "English").forEach { (code, label) ->
                                    FilterChip(selected = language == code, onClick = { language = code }, label = { Text(label) }, enabled = !recording && !busy)
                                }
                            }
                            Button(
                                enabled = loaded && !busy && !recording,
                                onClick = {
                                    if (ContextCompat.checkSelfPermission(this@MainActivity, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                                        startRecording { recording = it; status = if (it) "শুনছি… ৩০ সেকেন্ডের মধ্যে Stop চাপুন" else "অডিও প্রসেস হচ্ছে…" }
                                    } else permission.launch(Manifest.permission.RECORD_AUDIO)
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
                    Card(colors = CardDefaults.cardColors(containerColor = Surface), shape = RoundedCornerShape(24.dp)) {
                        Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("YOUR TRANSCRIPT", color = Accent, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            Text(transcript.ifBlank { "আপনার কথা এখানে টেক্সট হিসেবে দেখা যাবে।" }, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                    Text("Network is used only when you tap Download & load. Audio is processed locally and is not uploaded.", color = Muted, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }

    private fun installAndLoad(onProgress: (Int) -> Unit) {
        lifecycleScope.launch {
            try {
                busyState(true)
                val file = withContext(Dispatchers.IO) {
                    val downloaded = if (models.isInstalled()) models.path() else models.download { value -> runOnUiThread { onProgress(value) } }.absolutePath
                    val memory = getSystemService(ACTIVITY_SERVICE) as ActivityManager
                    val info = ActivityManager.MemoryInfo()
                    memory.getMemoryInfo(info)
                    check(info.availMem >= 1_500L * 1024L * 1024L) {
                        "মডেল লোডের আগে অন্তত ১.৫ GB available RAM দরকার। অন্য অ্যাপ বন্ধ করে আবার চেষ্টা করুন।"
                    }
                    check(WhisperNative.loadModel(downloaded)) { "Whisper model load failed." }
                    downloaded
                }
                busyState(false)
                runOnUiThread { /* keep activity alive */ }
                modelLoadedState(true, "Whisper model loaded successfully")
            } catch (error: Exception) {
                busyState(false)
                modelLoadedState(false, error.message ?: "Model load failed")
            }
        }
    }

    private fun busyState(value: Boolean) { runOnUiThread { /* Compose state is owned by screen */ } }
    private fun modelLoadedState(value: Boolean, message: String) {
        // UI state updates are handled through a lightweight activity-scoped state holder below.
        screenModelLoaded = value
        screenStatus = message
    }
    @Volatile private var screenModelLoaded = false
    @Volatile private var screenStatus = ""

    private fun startRecording(onState: (Boolean) -> Unit) {
        if (!screenModelLoaded) {
            onState(false)
            return
        }
        lifecycleScope.launch {
            onState(true)
            try {
                val samples = withContext(Dispatchers.IO) { recorder.record(30) }
                onState(false)
                if (samples.isEmpty()) {
                    screenStatus = "কোনো অডিও পাওয়া যায়নি"
                    return@launch
                }
                screenStatus = "Transcribing locally…"
                val text = withContext(Dispatchers.Default) {
                    WhisperNative.transcribe(samples, "auto", 4)
                }
                screenTranscript = text
                screenStatus = if (text.isBlank()) "কথা শনাক্ত হয়নি — আবার চেষ্টা করুন" else "Transcription complete"
            } catch (error: Exception) {
                onState(false)
                screenStatus = error.message ?: "Recording failed"
            }
        }
    }
    @Volatile private var screenTranscript = ""
}
