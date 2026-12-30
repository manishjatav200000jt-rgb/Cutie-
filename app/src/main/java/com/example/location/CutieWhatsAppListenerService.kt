package com.example.location

import android.app.Notification
import android.app.RemoteInput
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.BatteryManager
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import androidx.core.content.ContextCompat
import com.example.data.CutieDatabase
import com.example.data.CutiePreferences
import com.example.data.GuardEventEntity
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

private const val TAG = "CutieWaListener"

class CutieWhatsAppListenerService : NotificationListenerService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var prefs: CutiePreferences
    private lateinit var db: CutieDatabase

    override fun onCreate() {
        super.onCreate()
        prefs = CutiePreferences(this)
        db = CutieDatabase.getInstance(this)
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return
        val pkg = sbn.packageName
        if (pkg != "com.whatsapp" && pkg != "com.whatsapp.w4b") return

        val extras = sbn.notification.extras ?: return
        val sender = extras.getString(Notification.EXTRA_TITLE).orEmpty()
        val message = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        if (message.isBlank()) return

        scope.launch {
            val s = prefs.getSnapshot()
            if (!s.waLocationEnabled) return@launch

            val msgLower = message.lowercase()
            val triggers = s.waTriggerWord
                .split(",")
                .map { it.trim().lowercase() }
                .filter { it.isNotEmpty() }

            // Always support "lost my phone" even if user edited triggers
            val isLostPhone = msgLower.contains("lost my phone") || msgLower.contains("phone kho gaya")
            val matchedTrigger = if (isLostPhone) {
                "lost my phone"
            } else {
                triggers.firstOrNull { msgLower.contains(it) }
            } ?: return@launch

            if (!isLostPhone && s.waTrustedContact.isNotBlank() &&
                !sender.contains(s.waTrustedContact, ignoreCase = true)
            ) {
                return@launch
            }

            // Brief partial wake lock so location reply works reliably even when screen is OFF
            val pm = getSystemService(PowerManager::class.java)
            val wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Cutie:LostPhoneWake")
            runCatching { wakeLock.acquire(20_000L) }

            try {
                // Start 8-hour live location foreground service (keeps running screen off)
                CutieLocationShareService.start8Hours(
                    this@CutieWhatsAppListenerService,
                    sender.ifBlank { if (isLostPhone) "Lost Phone Alert" else "WhatsApp" }
                )

                val replyAction = findReplyAction(sbn.notification)
                if (replyAction != null) {
                    sendLocationReply(
                        action = replyAction,
                        sender = sender,
                        matchedTrigger = matchedTrigger,
                        isLostPhone = isLostPhone,
                        fallbackLat = s.lastSharedLat,
                        fallbackLng = s.lastSharedLng
                    )
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed handling WA trigger", e)
            }
        }
    }

    private fun getBatteryPercent(): Int {
        val intent = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) ?: return -1
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
        return if (level >= 0 && scale > 0) (level * 100) / scale else -1
    }

    private fun findReplyAction(notification: Notification): Notification.Action? {
        return notification.actions?.firstOrNull { action ->
            action.remoteInputs?.any { it.allowFreeFormInput } == true
        }
    }

    private fun sendLocationReply(
        action: Notification.Action,
        sender: String,
        matchedTrigger: String,
        isLostPhone: Boolean,
        fallbackLat: Double,
        fallbackLng: Double
    ) {
        val hasPerm = ContextCompat.checkSelfPermission(
            this, android.Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED || ContextCompat.checkSelfPermission(
            this, android.Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        if (!hasPerm) {
            dispatchRemoteInput(action, "Cutie Alert: Location permission enable karein Boss ke phone par.")
            return
        }

        val client = LocationServices.getFusedLocationProviderClient(this)
        val cts = CancellationTokenSource()
        val batt = getBatteryPercent()
        val battStr = if (batt >= 0) " • Battery: $batt%" else ""

        // Request fresh GPS fix first (works even with screen off!)
        client.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, cts.token)
            .addOnSuccessListener { loc ->
                val lat = loc?.latitude ?: fallbackLat
                val lng = loc?.longitude ?: fallbackLng
                sendReplyWithCoords(action, sender, matchedTrigger, isLostPhone, lat, lng, battStr)
            }
            .addOnFailureListener {
                client.lastLocation.addOnSuccessListener { last ->
                    val lat = last?.latitude ?: fallbackLat
                    val lng = last?.longitude ?: fallbackLng
                    sendReplyWithCoords(action, sender, matchedTrigger, isLostPhone, lat, lng, battStr)
                }
            }
    }

    private fun sendReplyWithCoords(
        action: Notification.Action,
        sender: String,
        matchedTrigger: String,
        isLostPhone: Boolean,
        lat: Double,
        lng: Double,
        battStr: String
    ) {
        val prefix = if (isLostPhone) {
            "🚨 LOST PHONE LIVE LOCATION (8 hr active)"
        } else {
            "Boss ki live location (8 hr active)"
        }
        val replyText = if (lat != 0.0 || lng != 0.0) {
            "$prefix: https://maps.google.com/?q=$lat,$lng$battStr"
        } else {
            "$prefix: GPS lock ho raha hai, foreground tracking ON hai$battStr"
        }
        dispatchRemoteInput(action, replyText)
        scope.launch {
            prefs.updateLiveLocationSession(
                System.currentTimeMillis() + EIGHT_HOURS_MS,
                lat,
                lng
            )
            db.cutieDao().insertGuardEvent(
                GuardEventEntity(
                    type = if (isLostPhone) "LOST_PHONE_LOC" else "WA_LOCATION",
                    title = if (isLostPhone) "Lost Phone Location sent to $sender" else "WA Location sent to $sender",
                    detail = "Trigger '$matchedTrigger' → $replyText"
                )
            )
        }
    }

    private fun dispatchRemoteInput(action: Notification.Action, text: String) {
        val remoteInputs = action.remoteInputs ?: return
        val intent = Intent()
        val bundle = Bundle()
        remoteInputs.forEach { input ->
            bundle.putCharSequence(input.resultKey, text)
        }
        RemoteInput.addResultsToIntent(remoteInputs, intent, bundle)
        runCatching {
            action.actionIntent.send(this, 0, intent)
        }.onFailure {
            Log.e(TAG, "RemoteInput send failed", it)
        }
    }

    companion object {
        fun isNotificationAccessEnabled(context: Context): Boolean {
            val flat = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners")
                ?: return false
            return flat.contains(context.packageName)
        }
    }
}
