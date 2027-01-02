package com.voiceflow.ai
import android.Manifest
import android.content.*
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import android.content.pm.PackageManager
import com.voiceflow.ai.session.DictationService

class MainActivity : ComponentActivity() {
    private val updates = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            intent ?: return
            setContent { BenchmarkScreen(intent.getStringExtra("text").orEmpty(), intent.getStringExtra("status").orEmpty()) }
        }
    }
    override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState); setContent { BenchmarkScreen(getSharedPreferences("benchmark_results", MODE_PRIVATE).getString("text", "").orEmpty(), getSharedPreferences("benchmark_results", MODE_PRIVATE).getString("status", "Ready — on-device recognizer check").orEmpty()) } }
    override fun onStart() { super.onStart(); ContextCompat.registerReceiver(this, updates, IntentFilter(DictationService.ACTION_UPDATE), ContextCompat.RECEIVER_NOT_EXPORTED) }
    override fun onStop() { runCatching { unregisterReceiver(updates) }; super.onStop() }
    @Composable private fun BenchmarkScreen(initialText: String, initialStatus: String) {
        var text by remember { mutableStateOf(initialText) }
        var status by remember { mutableStateOf(initialStatus) }
        val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted -> if (granted) startSession() else status = "Microphone permission denied" }
        MaterialTheme(colorScheme = if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()) {
            Scaffold { padding ->
                Column(Modifier.fillMaxSize().padding(padding).padding(20.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text("VoiceFlow — M21 Benchmark", style = MaterialTheme.typography.headlineSmall)
                    Text("PHASE 1 • ON-DEVICE RECOGNIZER", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    Text(status, style = MaterialTheme.typography.bodyMedium)
                    Card { Column(Modifier.fillMaxWidth().padding(16.dp)) {
                        Text("আপনার বাক্য এখানে দেখা যাবে", style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(8.dp))
                        Text(text.ifBlank { "এখনও কোনো transcript নেই। Start চাপুন, তারপর স্বাভাবিকভাবে বাংলা/English/mixed বলুন।" })
                    } }
                    Button(onClick = { if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) startSession() else permission.launch(Manifest.permission.RECORD_AUDIO) }, modifier = Modifier.fillMaxWidth()) { Text("Start benchmark recording") }
                    OutlinedButton(onClick = { stopSession() }, modifier = Modifier.fillMaxWidth()) { Text("Stop recording") }
                    OutlinedButton(onClick = { startActivity(Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS)) }, modifier = Modifier.fillMaxWidth()) { Text("Enable VoiceFlow Accessibility") }
                    Text("পরীক্ষা: অন্য অ্যাপে cursor বসিয়ে Volume Up দুইবার চাপুন (৪০০ ms-এর মধ্যে)। সফল হলে transcript ওই field-এ বসবে।", style = MaterialTheme.typography.bodySmall)
                    Text("এই benchmark Android-এর built-in on-device recognizer ব্যবহার করে। এটি Whisper/IndicConformer model benchmark নয়। Model engine যুক্ত করার আগে এটি আপনার ফোনের key/mic/insertion flow যাচাই করবে।", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
    private fun startSession() { ContextCompat.startForegroundService(this, Intent(this, DictationService::class.java).setAction(DictationService.ACTION_START)) }
    private fun stopSession() { startService(Intent(this, DictationService::class.java).setAction(DictationService.ACTION_STOP)) }
}
