package com.example.location

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.os.Build
import android.os.IBinder
import android.os.Looper
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.CutieDatabase
import com.example.data.CutiePreferences
import com.example.data.GuardEventEntity
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val TAG = "CutieLocationSvc"
private const val CHANNEL_ID = "cutie_live_location_channel"
private const val NOTIF_ID = 2008
const val EIGHT_HOURS_MS = 8L * 60L * 60L * 1000L

class CutieLocationShareService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var fusedClient: FusedLocationProviderClient
    private lateinit var prefs: CutiePreferences
    private lateinit var db: CutieDatabase
    private var endTimeMs: Long = 0L

    private val locationCallback = object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) {
            val loc = result.lastLocation ?: return
            handleLocation(loc)
        }
    }

    override fun onCreate() {
        super.onCreate()
        fusedClient = LocationServices.getFusedLocationProviderClient(this)
        prefs = CutiePreferences(this)
        db = CutieDatabase.getInstance(this)
        ensureChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSharing()
            return START_NOT_STICKY
        }
        val durationMs = intent?.getLongExtra(EXTRA_DURATION_MS, EIGHT_HOURS_MS) ?: EIGHT_HOURS_MS
        val requestedBy = intent?.getStringExtra(EXTRA_SENDER) ?: "Boss"
        endTimeMs = System.currentTimeMillis() + durationMs

        startForeground(NOTIF_ID, buildNotification("8-hour live location active for $requestedBy"))
        startLocationUpdates()

        scope.launch {
            db.cutieDao().insertGuardEvent(
                GuardEventEntity(
                    type = "WA_LOCATION",
                    title = "8-hr live location started",
                    detail = "Activated for $requestedBy (works even with screen off)."
                )
            )
            // Keep tracking until 8 hours elapse
            while (System.currentTimeMillis() < endTimeMs) {
                delay(60_000L)
            }
            stopSharing()
        }
        return START_STICKY
    }

    private fun startLocationUpdates() {
        val hasFine = ContextCompat.checkSelfPermission(
            this, android.Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(
            this, android.Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasFine && !hasCoarse) {
            Log.w(TAG, "Location permission missing")
            return
        }
        val request = LocationRequest.Builder(Priority.PRIORITY_BALANCED_POWER_ACCURACY, 30_000L)
            .setMinUpdateIntervalMillis(15_000L)
            .build()
        runCatching {
            fusedClient.requestLocationUpdates(request, locationCallback, Looper.getMainLooper())
            fusedClient.lastLocation.addOnSuccessListener { loc ->
                if (loc != null) handleLocation(loc)
            }
        }
    }

    private fun handleLocation(loc: Location) {
        scope.launch {
            prefs.updateLiveLocationSession(endTimeMs, loc.latitude, loc.longitude)
            val remainingMin = ((endTimeMs - System.currentTimeMillis()) / 60_000L).coerceAtLeast(0L)
            val hrs = remainingMin / 60
            val mins = remainingMin % 60
            val text = "Live GPS: %.5f, %.5f • %dh %dm left".format(loc.latitude, loc.longitude, hrs, mins)
            val nm = getSystemService(NotificationManager::class.java)
            nm.notify(NOTIF_ID, buildNotification(text))
        }
    }

    private fun stopSharing() {
        runCatching { fusedClient.removeLocationUpdates(locationCallback) }
        scope.launch {
            val s = prefs.getSnapshot()
            prefs.updateLiveLocationSession(0L, s.lastSharedLat, s.lastSharedLng)
        }
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID,
                    "Cutie 8h Live Location",
                    NotificationManager.IMPORTANCE_LOW
                ).apply { description = "Persistent live location sharing for WhatsApp requests" }
            )
        }
    }

    private fun buildNotification(text: String): Notification {
        val openIntent = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = PendingIntent.getService(
            this, 1, Intent(this, CutieLocationShareService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Cutie Live Location (8 hr)")
            .setContentText(text)
            .setOngoing(true)
            .setContentIntent(openIntent)
            .addAction(0, "Stop", stopIntent)
            .build()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        runCatching { fusedClient.removeLocationUpdates(locationCallback) }
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "com.example.action.START_LIVE_LOCATION"
        const val ACTION_STOP = "com.example.action.STOP_LIVE_LOCATION"
        const val EXTRA_DURATION_MS = "extra_duration_ms"
        const val EXTRA_SENDER = "extra_sender"

        fun start8Hours(context: Context, sender: String = "Boss") {
            val intent = Intent(context, CutieLocationShareService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_DURATION_MS, EIGHT_HOURS_MS)
                putExtra(EXTRA_SENDER, sender)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, CutieLocationShareService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }
}
