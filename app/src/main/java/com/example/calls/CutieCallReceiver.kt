package com.example.calls

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.telephony.TelephonyManager
import android.util.Log
import com.example.data.CutiePreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class CutieCallReceiver : BroadcastReceiver() {
    @Suppress("DEPRECATION")
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != TelephonyManager.ACTION_PHONE_STATE_CHANGED) return
        val state = intent.getStringExtra(TelephonyManager.EXTRA_STATE) ?: return
        val number = intent.getStringExtra(TelephonyManager.EXTRA_INCOMING_NUMBER) ?: "Incoming Caller"

        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val prefs = CutiePreferences(context).getSnapshot()
                if (!prefs.callAutoGreetingEnabled && !prefs.callAutoAnswerEnabled) return@launch
                when (state) {
                    TelephonyManager.EXTRA_STATE_RINGING -> {
                        CutieCallAutoService.notifyState(context, CutieCallAutoService.ACTION_RINGING, number)
                    }
                    TelephonyManager.EXTRA_STATE_OFFHOOK -> {
                        CutieCallAutoService.notifyState(context, CutieCallAutoService.ACTION_OFFHOOK, number)
                    }
                    TelephonyManager.EXTRA_STATE_IDLE -> {
                        CutieCallAutoService.notifyState(context, CutieCallAutoService.ACTION_IDLE, number)
                    }
                }
            } catch (e: Exception) {
                Log.e("CutieCallReceiver", "Call state handling failed", e)
            } finally {
                pending.finish()
            }
        }
    }
}
