package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.CallLogEntity
import com.example.ui.CutieViewModel
import com.example.ui.components.CutieGlassCard
import com.example.ui.components.GradientTitleText
import com.example.ui.components.VoiceWaveformBars
import com.example.ui.theme.AlertRed
import com.example.ui.theme.CyberViolet
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonPink
import com.example.ui.theme.SafeMint
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidNavy
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun CallsScreen(viewModel: CutieViewModel) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val callLogs by viewModel.callLogs.collectAsStateWithLifecycle()
    val isRecording by viewModel.isCallRecording.collectAsStateWithLifecycle()
    val isSummarizing by viewModel.isSummarizingCall.collectAsStateWithLifecycle()
    val simCountdown by viewModel.simCountdown.collectAsStateWithLifecycle()

    var callerName by remember { mutableStateOf("") }
    var callerNumber by remember { mutableStateOf("") }
    var dialNumber by remember { mutableStateOf("") }
    var transcriptNote by remember { mutableStateOf("") }
    var greetingDraft by remember(settings.callGreetingScript) { mutableStateOf(settings.callGreetingScript) }

    val phonePermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        if (results[Manifest.permission.READ_PHONE_STATE] == true) {
            viewModel.showToast("Call detection & 20s auto-answer permissions active!")
        }
    }

    val micLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) viewModel.startCallAssistantRecording(speakGreetingFirst = true)
        else viewModel.showToast("Call recording ke liye Mic permission chahiye.")
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Column(modifier = Modifier.padding(top = 6.dp)) {
                GradientTitleText(
                    text = "CALL MANAGER",
                    style = MaterialTheme.typography.headlineMedium
                )
                Text(
                    text = "20s Auto-Answer, Dual-Voice Recording & AI Call Summary",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            }
        }

        // Direct Dialer card ("Call kare!")
        item {
            CutieGlassCard(borderColor = SafeMint.copy(alpha = 0.45f)) {
                Text("Place Call (Voice or Manual)", style = MaterialTheme.typography.titleMedium, color = SafeMint)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = dialNumber,
                        onValueChange = { dialNumber = it },
                        label = { Text("Phone Number") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = SafeMint,
                            unfocusedBorderColor = Color.White.copy(alpha = 0.16f),
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        ),
                        modifier = Modifier.weight(1f).testTag("dial_number_input")
                    )
                    Button(
                        onClick = { viewModel.placePhoneCall(context, dialNumber) },
                        colors = ButtonDefaults.buttonColors(containerColor = SafeMint, contentColor = VoidNavy),
                        modifier = Modifier.height(52.dp).testTag("place_call_button")
                    ) {
                        Icon(Icons.Default.Call, contentDescription = "Dial call")
                        Spacer(Modifier.size(4.dp))
                        Text("Call", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // 20-Second Auto-Answer & Speakerphone Dual-Voice Recording config card
        item {
            CutieGlassCard(borderColor = NeonCyan.copy(alpha = 0.45f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("20s Unanswered Auto-Answer", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Text(
                            "Agar ${settings.callAutoAnswerDelaySec}s tak call na uthao to Cutie khud answer karegi",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                    Switch(
                        checked = settings.callAutoAnswerEnabled,
                        onCheckedChange = { checked ->
                            viewModel.saveCallSettings(
                                settings.callAutoGreetingEnabled,
                                checked,
                                settings.callAutoAnswerDelaySec,
                                settings.callSpeakerDualRecord,
                                greetingDraft
                            )
                            if (checked && ContextCompat.checkSelfPermission(
                                    context, Manifest.permission.READ_PHONE_STATE
                                ) != PackageManager.PERMISSION_GRANTED
                            ) {
                                phonePermLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.READ_PHONE_STATE,
                                        Manifest.permission.ANSWER_PHONE_CALLS,
                                        Manifest.permission.CALL_PHONE,
                                        Manifest.permission.RECORD_AUDIO
                                    )
                                )
                            }
                        },
                        colors = SwitchDefaults.colors(checkedThumbColor = VoidNavy, checkedTrackColor = NeonCyan),
                        modifier = Modifier.testTag("call_auto_greet_switch")
                    )
                }
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Speakerphone Dual-Voice Record", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                    Switch(
                        checked = settings.callSpeakerDualRecord,
                        onCheckedChange = { dual ->
                            viewModel.saveCallSettings(
                                settings.callAutoGreetingEnabled,
                                settings.callAutoAnswerEnabled,
                                settings.callAutoAnswerDelaySec,
                                dual,
                                greetingDraft
                            )
                        },
                        colors = SwitchDefaults.colors(checkedThumbColor = VoidNavy, checkedTrackColor = NeonPink)
                    )
                }
                Text(
                    "Note: Android raw internal line recording block karta hai, isliye Speakerphone + Mic se Cutie aur caller dono ki awaaz record hoti hai.",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = greetingDraft,
                    onValueChange = { greetingDraft = it },
                    label = { Text("Cutie Greeting Script") },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = NeonCyan,
                        unfocusedBorderColor = Color.White.copy(alpha = 0.16f),
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = {
                            viewModel.saveCallSettings(
                                settings.callAutoGreetingEnabled,
                                settings.callAutoAnswerEnabled,
                                settings.callAutoAnswerDelaySec,
                                settings.callSpeakerDualRecord,
                                greetingDraft
                            )
                            viewModel.speakMessage(greetingDraft, "HAPPY")
                        },
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) { Text("Preview Voice") }
                    Button(
                        onClick = {
                            val ok = ContextCompat.checkSelfPermission(
                                context, Manifest.permission.RECORD_AUDIO
                            ) == PackageManager.PERMISSION_GRANTED
                            if (ok) viewModel.startSimulated20sMissedCall()
                            else micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = VoidNavy),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("sim_20s_call_button")
                    ) {
                        Text(
                            if (simCountdown > 0) "Answering ${simCountdown}s..." else "Test Auto-Answer",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // Answer & Record Assistant Card
        item {
            CutieGlassCard(borderColor = if (isRecording) AlertRed else NeonPink.copy(alpha = 0.5f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Call, contentDescription = null, tint = if (isRecording) AlertRed else NeonPink)
                        Text("AI Call Receptionist & Recorder", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    }
                    VoiceWaveformBars(active = isRecording, accent = AlertRed, barCount = 5, maxHeight = 22.dp)
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = callerName,
                        onValueChange = { callerName = it },
                        label = { Text("Caller Name") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = NeonPink,
                            unfocusedBorderColor = Color.White.copy(alpha = 0.16f),
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = callerNumber,
                        onValueChange = { callerNumber = it },
                        label = { Text("Number") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = NeonPink,
                            unfocusedBorderColor = Color.White.copy(alpha = 0.16f),
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        ),
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = transcriptNote,
                    onValueChange = { transcriptNote = it },
                    label = { Text("Call me kya baat hui? (for AI summary)") },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = NeonPink,
                        unfocusedBorderColor = Color.White.copy(alpha = 0.16f),
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = {
                        if (isRecording) {
                            viewModel.stopAndSaveCallRecording(callerName, callerNumber, transcriptNote)
                            callerName = ""
                            callerNumber = ""
                            transcriptNote = ""
                        } else {
                            val ok = ContextCompat.checkSelfPermission(
                                context, Manifest.permission.RECORD_AUDIO
                            ) == PackageManager.PERMISSION_GRANTED
                            if (ok) viewModel.startCallAssistantRecording(speakGreetingFirst = true)
                            else micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    },
                    enabled = !isSummarizing,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isRecording) AlertRed else NeonPink,
                        contentColor = if (isRecording) TextPrimary else VoidNavy
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("call_record_toggle_button")
                ) {
                    if (isSummarizing) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = VoidNavy)
                        Spacer(Modifier.size(8.dp))
                        Text("Summarizing Call...")
                    } else {
                        Icon(if (isRecording) Icons.Default.Stop else Icons.Default.Mic, contentDescription = null)
                        Spacer(Modifier.size(8.dp))
                        Text(
                            if (isRecording) "Stop, Save Recording & Summarize" else "Answer & Record Call Note",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        item {
            Text(
                text = "Call Recordings & Summaries (${callLogs.size})",
                style = MaterialTheme.typography.titleMedium,
                color = NeonCyan,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        if (callLogs.isEmpty()) {
            item {
                CutieGlassCard {
                    Text(
                        "Abhi koi call recording nahi hai. Upar se call assistant start karke record aur summary save karein.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
            }
        } else {
            items(callLogs, key = { it.id }) { log ->
                CallLogCard(
                    log = log,
                    onPlay = { viewModel.playCallAudio(log.audioPath) },
                    onDelete = { viewModel.deleteCallLog(log.id) }
                )
            }
        }
    }
}

@Composable
private fun CallLogCard(log: CallLogEntity, onPlay: () -> Unit, onDelete: () -> Unit) {
    val dateStr = remember(log.timestamp) {
        SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(Date(log.timestamp))
    }
    CutieGlassCard(borderColor = CyberViolet.copy(alpha = 0.45f)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(log.callerName, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Text("${log.direction} • ${log.durationSeconds}s • $dateStr", style = MaterialTheme.typography.labelSmall, color = TextMuted)
            }
            Row {
                if (log.audioPath.isNotBlank()) {
                    IconButton(onClick = onPlay) {
                        Icon(Icons.Default.PlayArrow, contentDescription = "Play call recording", tint = NeonCyan)
                    }
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Default.Delete, contentDescription = "Delete call log", tint = TextMuted)
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text("Kya baat hui: ${log.summary}", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
        Spacer(Modifier.height(6.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(SafeMint.copy(alpha = 0.14f))
                .border(1.dp, SafeMint.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                .padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = SafeMint, modifier = Modifier.size(16.dp))
            Text("Kaam: ${log.actionTask}", style = MaterialTheme.typography.labelLarge, color = SafeMint)
        }
    }
}
