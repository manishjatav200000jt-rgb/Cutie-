package com.example.guard

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import coil.compose.AsyncImage
import com.example.R
import com.example.data.CutieDatabase
import com.example.data.CutieMood
import com.example.data.CutiePreferences
import com.example.data.GuardEventEntity
import com.example.ui.theme.AlertRed
import com.example.ui.theme.CutieTheme
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonPink
import com.example.ui.theme.SafeMint
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidNavy
import com.example.voice.SweetVoiceEngine
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class IntruderGuardActivity : ComponentActivity() {

    private var voiceEngine: SweetVoiceEngine? = null
    private var speechRecognizer: SpeechRecognizer? = null
    private lateinit var prefs: CutiePreferences
    private lateinit var db: CutieDatabase

    private var secondsLeft by mutableIntStateOf(6)
    private var totalSeconds by mutableIntStateOf(6)
    private var heardText by mutableStateOf("Listening...")
    private var statusMessage by mutableStateOf("Boliye: \"Han cutie chalane do\"")
    private var verified by mutableStateOf(false)
    private var lockAttempted by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        prefs = CutiePreferences(this)
        db = CutieDatabase.getInstance(this)
        voiceEngine = SweetVoiceEngine(this)

        lifecycleScope.launch {
            val s = prefs.getSnapshot()
            totalSeconds = s.intruderTimeoutSec.coerceIn(4, 15)
            secondsLeft = totalSeconds
            delay(350)
            voiceEngine?.speakLocal(
                text = getString(R.string.intruder_question_line),
                mood = CutieMood.PROTECTIVE,
                basePitch = s.voicePitch,
                baseRate = s.voiceRate,
                languageTag = s.languageTag
            )
            if (ContextCompat.checkSelfPermission(
                    this@IntruderGuardActivity,
                    Manifest.permission.RECORD_AUDIO
                ) == PackageManager.PERMISSION_GRANTED
            ) {
                startVoiceVerification(s.bossPassphrase, s.languageTag)
            } else {
                heardText = "Mic permission required for voice check"
            }

            while (secondsLeft > 0 && !verified) {
                delay(1000L)
                if (!verified) secondsLeft -= 1
            }

            if (!verified) {
                lockAttempted = true
                val locked = CutieDeviceAdminReceiver.lockScreenNow(this@IntruderGuardActivity)
                db.cutieDao().insertGuardEvent(
                    GuardEventEntity(
                        type = "INTRUDER_LOCK",
                        title = if (locked) "Phone locked (no Boss voice)" else "Intruder check failed",
                        detail = if (locked) "Screen turned off after ${totalSeconds}s." else "Enable Device Admin to lock screen automatically."
                    )
                )
                statusMessage = if (locked) {
                    "Screen lock ho gayi!"
                } else {
                    "Device Admin enable karein taaki screen auto-band ho sake!"
                }
            }
        }

        setContent {
            CutieTheme {
                IntruderGuardScreen(
                    secondsLeft = secondsLeft,
                    totalSeconds = totalSeconds,
                    heardText = heardText,
                    statusMessage = statusMessage,
                    verified = verified,
                    lockAttempted = lockAttempted,
                    onBossConfirmTap = {
                        markVerified("Manual Boss override")
                    },
                    onDismiss = { finish() }
                )
            }
        }
    }

    private fun startVoiceVerification(passphrase: String, langTag: String) {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            heardText = "Speech recognizer unavailable"
            return
        }
        val recognizer = SpeechRecognizer.createSpeechRecognizer(this)
        speechRecognizer = recognizer
        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) { heardText = "Sun rahi hoon..." }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onError(error: Int) {
                if (!verified && secondsLeft > 1) {
                    heardText = "Retry voice check..."
                }
            }
            override fun onResults(results: Bundle?) {
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
                val joined = matches.joinToString(" ").lowercase()
                heardText = matches.firstOrNull() ?: heardText
                if (isBossMatch(joined, passphrase)) {
                    markVerified(matches.firstOrNull() ?: "Boss verified")
                }
            }
            override fun onPartialResults(partialResults: Bundle?) {
                val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull().orEmpty()
                if (partial.isNotBlank()) {
                    heardText = partial
                    if (isBossMatch(partial.lowercase(), passphrase)) {
                        markVerified(partial)
                    }
                }
            }
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, langTag)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        }
        runCatching { recognizer.startListening(intent) }
    }

    private fun isBossMatch(spokenLower: String, passphrase: String): Boolean {
        val target = passphrase.lowercase().trim()
        return spokenLower.contains(target) ||
            spokenLower.contains("chalane do") ||
            spokenLower.contains("maine hi diya") ||
            (spokenLower.contains("han") && spokenLower.contains("cutie")) ||
            (spokenLower.contains("haan") && spokenLower.contains("cutie")) ||
            (spokenLower.contains("yes") && spokenLower.contains("cutie"))
    }

    private fun markVerified(spoken: String) {
        if (verified) return
        verified = true
        runCatching { speechRecognizer?.stopListening() }
        statusMessage = "Okay Boss! Enjoy karo."
        lifecycleScope.launch {
            val s = prefs.getSnapshot()
            voiceEngine?.speakLocal(
                text = "Okay ${s.bossName}! Maine pehchan liya, chalaiye.",
                mood = CutieMood.HAPPY,
                basePitch = s.voicePitch,
                baseRate = s.voiceRate,
                languageTag = s.languageTag
            )
            db.cutieDao().insertGuardEvent(
                GuardEventEntity(
                    type = "INTRUDER_PASS",
                    title = "Boss voice verified",
                    detail = "Heard: $spoken"
                )
            )
            delay(1300L)
            finish()
        }
    }

    override fun onDestroy() {
        runCatching { speechRecognizer?.destroy() }
        voiceEngine?.release()
        super.onDestroy()
    }
}

@Composable
private fun IntruderGuardScreen(
    secondsLeft: Int,
    totalSeconds: Int,
    heardText: String,
    statusMessage: String,
    verified: Boolean,
    lockAttempted: Boolean,
    onBossConfirmTap: () -> Unit,
    onDismiss: () -> Unit
) {
    val progress by animateFloatAsState(
        targetValue = (secondsLeft.toFloat() / totalSeconds.coerceAtLeast(1)).coerceIn(0f, 1f),
        animationSpec = tween(700),
        label = "timer"
    )
    val accent = when {
        verified -> SafeMint
        lockAttempted -> AlertRed
        else -> NeonPink
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(VoidNavy, accent.copy(alpha = 0.16f), VoidNavy)
                )
            )
            .safeDrawingPadding()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "CUTIE GUARDIAN",
                style = MaterialTheme.typography.labelMedium,
                color = accent
            )
            Text(
                text = "Tum kaun ho?\nMere Boss kahan hain?",
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center,
                fontWeight = FontWeight.Bold
            )

            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(190.dp)) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawArc(
                        color = accent.copy(alpha = 0.2f),
                        startAngle = -90f,
                        sweepAngle = 360f,
                        useCenter = false,
                        style = Stroke(width = 10.dp.toPx(), cap = StrokeCap.Round)
                    )
                    drawArc(
                        color = accent,
                        startAngle = -90f,
                        sweepAngle = 360f * progress,
                        useCenter = false,
                        style = Stroke(width = 10.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
                AsyncImage(
                    model = if (verified) R.drawable.img_cutie_avatar else R.drawable.img_cutie_sad,
                    contentDescription = "Cutie Guard Avatar",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(152.dp)
                        .clip(CircleShape)
                        .border(2.dp, accent, CircleShape)
                )
            }

            Text(
                text = if (verified) "VERIFIED" else "${secondsLeft}s",
                style = MaterialTheme.typography.displayLarge,
                color = accent
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f), RoundedCornerShape(18.dp))
                    .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = when {
                        verified -> Icons.Default.VerifiedUser
                        lockAttempted -> Icons.Default.Lock
                        else -> Icons.Default.Mic
                    },
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(28.dp)
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(statusMessage, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = heardText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                    textAlign = TextAlign.Center
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            Button(
                onClick = onBossConfirmTap,
                colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = VoidNavy),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("intruder_boss_confirm_button")
            ) {
                Text("Han Cutie, chalane do (Boss)", fontWeight = FontWeight.Bold)
            }

            if (lockAttempted) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("intruder_close_button")
                ) {
                    Text("Close Test Overlay")
                }
            }
        }
    }
}
