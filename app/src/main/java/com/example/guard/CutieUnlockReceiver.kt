package com.example.guard

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.data.CutiePreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class CutieUnlockReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_USER_PRESENT) return
        val prefs = CutiePreferences(context)
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val s = prefs.getSnapshot()
                if (s.intruderGuardEnabled) {
                    val guardIntent = Intent(context, IntruderGuardActivity::class.java).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                    }
                    context.startActivity(guardIntent)
                }
            } catch (e: Exception) {
                Log.e("CutieUnlockReceiver", "Unable to start IntruderGuardActivity", e)
            } finally {
                pending.finish()
            }
        }
    }
}
