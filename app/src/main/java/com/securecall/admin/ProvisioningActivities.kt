package com.securecall.admin

import android.app.Activity
import android.content.Intent
import android.os.Bundle

/** Answers ACTION_GET_PROVISIONING_MODE: SecureCall is always a fully managed (dedicated) device. */
class ProvisioningModeActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val result = Intent().putExtra("android.app.extra.PROVISIONING_MODE", 1) // PROVISIONING_MODE_FULLY_MANAGED_DEVICE
        setResult(RESULT_OK, result)
        finish()
    }
}

/** Answers ACTION_ADMIN_POLICY_COMPLIANCE: there is nothing extra to comply with during setup. */
class PolicyComplianceActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setResult(RESULT_OK)
        finish()
    }
}
