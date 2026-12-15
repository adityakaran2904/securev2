package com.securecall.admin

import android.app.admin.DeviceAdminReceiver
import android.content.Context
import android.content.Intent
import com.securecall.sc

class SecureCallAdminReceiver : DeviceAdminReceiver() {

    override fun onEnabled(context: Context, intent: Intent) {
        context.sc.events.add("INFO", "Device admin enabled")
    }

    override fun onProfileProvisioningComplete(context: Context, intent: Intent) {
        // Fired after QR / managed provisioning. Apply baseline policy right away.
        context.sc.events.add("INFO", "Provisioning complete")
        context.sc.policy.apply()
    }

    override fun onDisableRequested(context: Context, intent: Intent): CharSequence =
        "Deactivation requires the SecureCall administrator PIN inside the app."
}
