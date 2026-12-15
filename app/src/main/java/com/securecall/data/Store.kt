package com.securecall.data

import android.content.Context

/**
 * Small local key-value store. Holds only configuration: allowlist, hidden-package bookkeeping,
 * PIN verifier (encrypted with an Android Keystore key, see PinManager) and a capped event log.
 * Contains no contacts, call history or other personal data.
 */
class Store(context: Context) {
    private val sp = context.applicationContext.getSharedPreferences("sc_store", Context.MODE_PRIVATE)

    var allowedPackages: Set<String>
        get() = HashSet(sp.getStringSet("allowed", emptySet()) ?: emptySet())
        set(v) { sp.edit().putStringSet("allowed", HashSet(v)).apply() }

    var hiddenPackages: Set<String>
        get() = HashSet(sp.getStringSet("hidden", emptySet()) ?: emptySet())
        set(v) { sp.edit().putStringSet("hidden", HashSet(v)).apply() }

    var defaultsInitialised: Boolean
        get() = sp.getBoolean("defaults_init", false)
        set(v) { sp.edit().putBoolean("defaults_init", v).apply() }

    var blockFactoryReset: Boolean
        get() = sp.getBoolean("block_factory_reset", true)
        set(v) { sp.edit().putBoolean("block_factory_reset", v).apply() }

    var biometricEnabled: Boolean
        get() = sp.getBoolean("biometric", false)
        set(v) { sp.edit().putBoolean("biometric", v).apply() }

    var maintenanceUntil: Long
        get() = sp.getLong("maintenance_until", 0L)
        set(v) { sp.edit().putLong("maintenance_until", v).apply() }

    /** Start of the current clean streak (0 = not started yet). */
    var quitStartedAt: Long
        get() = sp.getLong("quit_started", 0L)
        set(v) { sp.edit().putLong("quit_started", v).apply() }

    var urgesSurvived: Int
        get() = sp.getInt("urges_survived", 0)
        set(v) { sp.edit().putInt("urges_survived", v).apply() }

    /** When the administrator asked to unlock (maintenance / deactivation). 0 = no pending request. */
    var unlockRequestedAt: Long
        get() = sp.getLong("unlock_requested", 0L)
        set(v) { sp.edit().putLong("unlock_requested", v).apply() }

    var lastVerifiedAt: Long
        get() = sp.getLong("last_verified", 0L)
        set(v) { sp.edit().putLong("last_verified", v).apply() }

    // --- PIN material (see PinManager) ---
    var pinSalt: String?
        get() = sp.getString("pin_salt", null)
        set(v) { sp.edit().putString("pin_salt", v).apply() }

    var pinBlob: String?
        get() = sp.getString("pin_blob", null)
        set(v) { sp.edit().putString("pin_blob", v).apply() }

    var failedAttempts: Int
        get() = sp.getInt("failed", 0)
        set(v) { sp.edit().putInt("failed", v).apply() }

    var lockoutUntil: Long
        get() = sp.getLong("lockout_until", 0L)
        set(v) { sp.edit().putLong("lockout_until", v).apply() }

    // --- event log ---
    var eventsRaw: String
        get() = sp.getString("events", "") ?: ""
        set(v) { sp.edit().putString("events", v).apply() }
}
