package com.example.calls

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.os.Build
import android.os.IBinder
import android.telecom.TelecomManager
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.CallLogEntity
import com.example.data.CutieDatabase
import com.example.data.CutieMood
import com.example.data.CutiePreferences
import com.example.voice.AudioRecorderHelper
import com.example.voice.SweetVoiceEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val TAG = "CutieCallAutoService"
private const val CHANNEL_ID = "cutie_call_auto_channel"
private const val NOTIF_ID = 3020

/**
 * Handles the 20-second unanswered incoming call countdown:
 * 1. If Boss doesn't answer in [delaySec] seconds (default 20s) while still ringing:
 *    - Accepts the ringing call via TelecomManager.acceptRingingCall() (requires ANSWER_PHONE_CALLS)
 *    - Enables Speakerphone so MIC captures BOTH Cutie's sweet voice & the caller's voice
 *    - Speaks Boss's greeting script asking why they called & what work they have
 *    - Starts recording (.m4a) via AudioRecorderHelper
 * 2. When call ends (EXTRA_STATE_IDLE), stops recording & saves entry into Room call_logs.
 */
class CutieCallAutoService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private lateinit var prefs: CutiePreferences
    private lateinit var db: CutieDatabase
    private lateinit var recorder: AudioRecorderHelper
    private var voiceEngine: SweetVoiceEngine? = null

    private var timerJob: Job? = null
    private var isCallAnsweredByCutie = false
    private var callStartMs = 0L
    private var currentNumber = "Unknown"
    private var recordedFilePath = ""

    override fun onCreate() {
        super.onCreate()
        prefs = CutiePreferences(this)
        db = CutieDatabase.getInstance(this)
        recorder = AudioRecorderHelper(this)
        voiceEngine = SweetVoiceEngine(this)
        ensureChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_RINGING -> {
                currentNumber = intent.getStringExtra(EXTRA_NUMBER) ?: "Incoming Caller"
                startForeground(NOTIF_ID, buildNotif("Ringing: $currentNumber — 20s auto-answer timer"))
                startAutoAnswerCountdown()
            }
            ACTION_OFFHOOK -> {
                // If Boss manually answered before Cutie timer finished, cancel auto-answer
                if (!isCallAnsweredByCutie) {
                    timerJob?.cancel()
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                }
            }
            ACTION_IDLE -> {
                handleCallEnded()
            }
        }
        return START_NOT_STICKY
    }

    private fun startAutoAnswerCountdown() {
        timerJob?.cancel()
        isCallAnsweredByCutie = false
        timerJob = scope.launch {
            val s = prefs.getSnapshot()
            if (!s.callAutoAnswerEnabled) {
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return@launch
            }
            val delaySec = s.callAutoAnswerDelaySec.coerceIn(8, 35)
            for (left in delaySec downTo 1) {
                updateNotif("Cutie answers $currentNumber in ${left}s...")
                delay(1000L)
            }
            answerAndRecordCall()
        }
    }

    @Suppress("DEPRECATION")
    private suspend fun answerAndRecordCall() {
        val s = prefs.getSnapshot()
        val hasAnswerPerm = ContextCompat.checkSelfPermission(
            this, Manifest.permission.ANSWER_PHONE_CALLS
        ) == PackageManager.PERMISSION_GRANTED

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && hasAnswerPerm) {
            runCatching {
                val tm = getSystemService(TelecomManager::class.java)
                tm.acceptRingingCall()
                Log.d(TAG, "Auto-answered ringing call after ${s.callAutoAnswerDelaySec}s")
            }.onFailure {
                Log.e(TAG, "acceptRingingCall failed", it)
            }
        }

        isCallAnsweredByCutie = true
        callStartMs = System.currentTimeMillis()
        updateNotif("Cutie speaking & recording both voices ($currentNumber)...")

        // Turn on speakerphone so MIC captures BOTH Cutie TTS & caller's voice clearly
        if (s.callSpeakerDualRecord) {
            runCatching {
                val am = getSystemService(AudioManager::class.java)
                am.mode = AudioManager.MODE_IN_COMMUNICATION
                am.isSpeakerphoneOn = true
            }
        }

        // Start recording BOTH sides via MIC
        val hasMic = ContextCompat.checkSelfPermission(
            this, Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (hasMic) {
            val file = recorder.startRecording("auto_call")
            recordedFilePath = file?.absolutePath.orEmpty()
        }

        // Brief pause then speak sweet Hinglish greeting asking what work/reason they called
        delay(1200L)
        voiceEngine?.speakLocal(
            text = s.callGreetingScript,
            mood = CutieMood.HAPPY,
            basePitch = s.voicePitch,
            baseRate = s.voiceRate,
            languageTag = s.languageTag
        )
    }

    private fun handleCallEnded() {
        timerJob?.cancel()
        val wasAnswered = isCallAnsweredByCutie
        val audioFile = if (wasAnswered) recorder.stopRecording() else null
        val finalPath = audioFile?.absolutePath ?: recordedFilePath
        val durSec = if (callStartMs > 0L) {
            ((System.currentTimeMillis() - callStartMs) / 1000L).toInt().coerceAtLeast(1)
        } else 0

        // Restore audio mode
        runCatching {
            val am = getSystemService(AudioManager::class.java)
            am.isSpeakerphoneOn = false
            am.mode = AudioManager.MODE_NORMAL
        }

        if (wasAnswered) {
            scope.launch(Dispatchers.IO) {
                db.cutieDao().insertCallLog(
                    CallLogEntity(
                        callerName = if (currentNumber == "Unknown") "Auto-Answered Call" else currentNumber,
                        callerNumber = currentNumber,
                        direction = "20s Auto-Answered",
                        durationSeconds = durSec,
                        transcript = "Cutie answered after 20s and recorded speakerphone audio (both voices).",
                        summary = "Dual-voice call recording (${durSec}s) saved. Sunne ke liye Play dabayein.",
                        actionTask = "Play recording to hear caller ka kaam",
                        audioPath = finalPath
                    )
                )
            }
        }

        isCallAnsweredByCutie = false
        recordedFilePath = ""
        callStartMs = 0L
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID,
                    "Cutie 20s Call Assistant",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply { description = "Auto-answers unanswered calls after 20s and records both voices" }
            )
        }
    }

    private fun buildNotif(text: String): Notification = NotificationCompat.Builder(this, CHANNEL_ID)
        .setSmallIcon(R.mipmap.ic_launcher)
        .setContentTitle("Cutie Call Assistant")
        .setContentText(text)
        .setOngoing(true)
        .build()

    private fun updateNotif(text: String) {
        val nm = getSystemService(NotificationManager::class.java)
        nm.notify(NOTIF_ID, buildNotif(text))
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        timerJob?.cancel()
        recorder.stopRecording()
        voiceEngine?.release()
        super.onDestroy()
    }

    companion object {
        const val ACTION_RINGING = "com.example.calls.RINGING"
        const val ACTION_OFFHOOK = "com.example.calls.OFFHOOK"
        const val ACTION_IDLE = "com.example.calls.IDLE"
        const val EXTRA_NUMBER = "extra_number"

        fun notifyState(context: Context, action: String, number: String = "Unknown") {
            val intent = Intent(context, CutieCallAutoService::class.java).apply {
                this.action = action
                putExtra(EXTRA_NUMBER, number)
            }
            if (action == ACTION_RINGING) {
                ContextCompat.startForegroundService(context, intent)
            } else {
                runCatching { context.startService(intent) }
            }
        }
    }
}
