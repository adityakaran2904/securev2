package com.securecall.policy

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.securecall.sc

/** Re-applies policy after reboot and ends maintenance mode when its timer expires. */
class PolicyReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.sc
        when (intent.action) {
            ACTION_MAINTENANCE_END -> if (app.store.maintenanceUntil in 1..System.currentTimeMillis()) {
                app.policy.endMaintenance()
            }
            Intent.ACTION_BOOT_COMPLETED -> {
                val until = app.store.maintenanceUntil
                if (until > 0L) {
                    if (until <= System.currentTimeMillis()) app.policy.endMaintenance()
                    else app.policy.scheduleMaintenanceEnd()
                }
                if (app.policy.isDeviceOwner()) {
                    app.policy.apply()
                    app.events.add("INFO", "Policy re-applied after boot")
                }
            }
        }
    }

    companion object {
        const val ACTION_MAINTENANCE_END = "com.securecall.action.MAINTENANCE_END"
    }
}
