package com.voiceflow.ai

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.voiceflow.ai.overlay.FloatingOverlayService
import com.voiceflow.ai.speech.SpeechController
import com.voiceflow.ai.ai.AiCleanupClient
import com.voiceflow.ai.accessibility.TextInsertionService
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { VoiceFlowHome() }
    }
}

@Composable
private fun VoiceFlowHome() {
    val context = LocalContext.current
    val speech = remember { SpeechController(context) }
    var transcript by remember { mutableStateOf("") }
    var listening by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("Ready when you are") }
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    val audioPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            speech.start(onPartial = { transcript = it }, onFinal = { transcript = it; listening = false; status = "Transcription complete" }, onError = { status = it; listening = false })
            listening = true
            status = "Listening…"
        } else status = "Microphone permission is required"
    }
    MaterialTheme(colorScheme = darkColorScheme(primary = Color(0xFF8AA8FF), secondary = Color(0xFF69D7D0), background = Color(0xFF0B1020), surface = Color(0xFF151D32))) {
        Surface(Modifier.fillMaxSize(), color = Color(0xFF0B1020)) {
            Column(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF172747), Color(0xFF0B1020), Color(0xFF080D18)))).padding(24.dp), verticalArrangement = Arrangement.spacedBy(22.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("VOICEFLOW", color = Color(0xFF91AFFF), fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 3.sp)
                        Text("Your voice,\nyour words.", color = Color.White, fontSize = 32.sp, fontWeight = FontWeight.SemiBold, lineHeight = 38.sp)
                    }
                    Icon(Icons.Default.GraphicEq, null, tint = Color(0xFF79D9D2), modifier = Modifier.size(38.dp))
                }
                Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF17223A)), shape = RoundedCornerShape(26.dp), modifier = Modifier.fillMaxWidth().weight(1f)) {
                    Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("LIVE TRANSCRIPTION", color = Color(0xFF91AFFF), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                        Text(status, color = Color(0xFF9EABC4), fontSize = 13.sp)
                        Text(transcript.ifBlank { "Your transcription will appear here. Tap the microphone and start speaking naturally." }, color = if (transcript.isBlank()) Color(0xFF73819D) else Color.White, fontSize = 17.sp, lineHeight = 25.sp)
                        Spacer(Modifier.weight(1f))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { transcript = "" }, enabled = transcript.isNotBlank()) { Text("Clear") }
                            Button(onClick = {
                                if (transcript.isNotBlank()) {
                                    val inserted = TextInsertionService.insert(transcript)
                                    status = if (inserted) "Inserted into focused field" else "Enable VoiceFlow text insertion in Accessibility settings and focus an editable field."
                                }
                            }, enabled = transcript.isNotBlank()) { Text("Insert") }
                        }
                        OutlinedButton(onClick = {
                            if (transcript.isNotBlank()) scope.launch {
                                busy = true; status = "AI is polishing your text…"
                                runCatching { AiCleanupClient.cleanup(transcript) }
                                    .onSuccess { transcript = it; status = "Text refined by AI" }
                                    .onFailure { status = "AI cleanup unavailable: " + (it.message ?: "check backend URL") }
                                busy = false
                            }
                        }, enabled = transcript.isNotBlank() && !busy, modifier = Modifier.fillMaxWidth()) { Text(if (busy) "Working…" else "Polish with AI") }
                    }
                }
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    FilledIconButton(onClick = {
                        if (listening) { speech.stop(); listening = false; status = "Paused" }
                        else audioPermission.launch(Manifest.permission.RECORD_AUDIO)
                    }, modifier = Modifier.size(76.dp), shape = CircleShape, colors = IconButtonDefaults.filledIconButtonColors(containerColor = if (listening) Color(0xFFCB6578) else Color(0xFF718FFF))) {
                        Icon(Icons.Default.Mic, contentDescription = "Start or stop dictation", modifier = Modifier.size(32.dp), tint = Color.White)
                    }
                }
                Text("QUICK SETUP", color = Color(0xFF91AFFF), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SetupButton("Overlay access", Modifier.weight(1f)) { context.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + context.packageName))) }
                    SetupButton("Text insertion", Modifier.weight(1f)) { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
                }
                Button(onClick = {
                    if (!Settings.canDrawOverlays(context)) context.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + context.packageName)))
                    else ContextCompat.startForegroundService(context, Intent(context, FloatingOverlayService::class.java))
                }, modifier = Modifier.fillMaxWidth().height(54.dp), shape = RoundedCornerShape(18.dp)) {
                    Icon(Icons.Default.Settings, null); Spacer(Modifier.width(8.dp)); Text("Enable floating microphone")
                }
                Text("Your speech stays on-device unless you choose AI text cleanup.", color = Color(0xFF7886A0), fontSize = 11.sp)
            }
        }
    }
}
@Composable
private fun SetupButton(label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    OutlinedButton(onClick = onClick, modifier = modifier.height(50.dp), shape = RoundedCornerShape(16.dp)) { Text(label, fontSize = 12.sp) }
}