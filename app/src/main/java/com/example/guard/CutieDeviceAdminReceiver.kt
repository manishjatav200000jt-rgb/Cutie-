package com.example.guard

import android.app.admin.DeviceAdminReceiver
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent

class CutieDeviceAdminReceiver : DeviceAdminReceiver() {
    override fun onEnabled(context: Context, intent: Intent) {
        super.onEnabled(context, intent)
    }

    companion object {
        fun componentName(context: Context): ComponentName =
            ComponentName(context, CutieDeviceAdminReceiver::class.java)

        fun isAdminActive(context: Context): Boolean {
            val dpm = context.getSystemService(DevicePolicyManager::class.java)
            return dpm.isAdminActive(componentName(context))
        }

        fun lockScreenNow(context: Context): Boolean {
            val dpm = context.getSystemService(DevicePolicyManager::class.java)
            return if (dpm.isAdminActive(componentName(context))) {
                dpm.lockNow()
                true
            } else {
                false
            }
        }
    }
}
