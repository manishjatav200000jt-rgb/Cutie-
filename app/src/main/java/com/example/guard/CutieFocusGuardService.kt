package com.example.guard

import android.accessibilityservice.AccessibilityService
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import android.provider.Settings
import android.text.TextUtils
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import androidx.core.app.NotificationCompat
import com.example.R
import com.example.data.CutieDatabase
import com.example.data.CutieMood
import com.example.data.CutiePreferences
import com.example.data.GuardEventEntity
import com.example.voice.SweetVoiceEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

private const val TAG = "CutieFocusGuard"
private const val CHANNEL_ID = "cutie_focus_guard_channel"

class CutieFocusGuardService : AccessibilityService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var prefs: CutiePreferences
    private lateinit var db: CutieDatabase
    private var voiceEngine: SweetVoiceEngine? = null
    private var lastTriggerMs = 0L

    override fun onServiceConnected() {
        super.onServiceConnected()
        prefs = CutiePreferences(this)
        db = CutieDatabase.getInstance(this)
        voiceEngine = SweetVoiceEngine(this)
        ensureChannel()
        Log.d(TAG, "Cutie Focus Guard AccessibilityService connected.")
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        val pkg = event.packageName?.toString().orEmpty()
        if (pkg.isBlank()) return

        val now = System.currentTimeMillis()
        if (now - lastTriggerMs < 3500L) return

        val scanned = StringBuilder()
        event.text.forEach { scanned.append(it).append(' ') }
        rootInActiveWindow?.let { root ->
            collectUrlAndSearchText(root, scanned, 0)
        }
        val haystack = scanned.toString().lowercase()
        if (haystack.isBlank()) return

        scope.launch {
            val s = prefs.getSnapshot()
            if (!s.focusGuardEnabled) return@launch
            val keywords = s.blockedKeywordsCsv
                .split(",")
                .map { it.trim().lowercase() }
                .filter { it.length >= 3 }

            val matched = keywords.firstOrNull { kw ->
                haystack.contains(kw)
            }
            if (matched != null) {
                lastTriggerMs = System.currentTimeMillis()
                Log.w(TAG, "Focus Guard blocked keyword='$matched' in pkg='$pkg'")
                prefs.incrementUrjaBlocks()
                db.cutieDao().insertGuardEvent(
                    GuardEventEntity(
                        type = "FOCUS_BLOCK",
                        title = "Adult search blocked",
                        detail = "Blocked '$matched' in browser and reminded Boss."
                    )
                )
                postGuardNotification(matched)
                performGlobalAction(GLOBAL_ACTION_HOME)
                voiceEngine?.speakLocal(
                    text = getString(R.string.urja_warning_line),
                    mood = CutieMood.PROTECTIVE,
                    basePitch = s.voicePitch,
                    baseRate = s.voiceRate,
                    languageTag = s.languageTag
                )
            }
        }
    }

    private fun collectUrlAndSearchText(node: AccessibilityNodeInfo?, out: StringBuilder, depth: Int) {
        if (node == null || depth > 4) return
        val viewId = node.viewIdResourceName.orEmpty().lowercase()
        if ("url" in viewId || "search" in viewId || "omnibox" in viewId || "query" in viewId || "address" in viewId) {
            node.text?.let { out.append(it).append(' ') }
        }
        val count = node.childCount.coerceAtMost(12)
        for (i in 0 until count) {
            collectUrlAndSearchText(node.getChild(i), out, depth + 1)
        }
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID,
                    "Cutie Urja Shield",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply { description = "Alerts when Cutie blocks explicit browser searches" }
            )
        }
    }

    private fun postGuardNotification(keyword: String) {
        val nm = getSystemService(NotificationManager::class.java)
        val n = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Cutie Focus Guard")
            .setContentText(getString(R.string.urja_warning_line))
            .setStyle(NotificationCompat.BigTextStyle().bigText("${getString(R.string.urja_warning_line)}\n(Blocked: $keyword)"))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()
        nm.notify(1081, n)
    }

    override fun onInterrupt() {}

    override fun onDestroy() {
        voiceEngine?.release()
        super.onDestroy()
    }

    companion object {
        fun isServiceEnabled(context: Context): Boolean {
            val expected = "${context.packageName}/${CutieFocusGuardService::class.java.name}"
            val enabled = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ) ?: return false
            val splitter = TextUtils.SimpleStringSplitter(':')
            splitter.setString(enabled)
            while (splitter.hasNext()) {
                if (splitter.next().equals(expected, ignoreCase = true)) return true
            }
            return false
        }
    }
}
