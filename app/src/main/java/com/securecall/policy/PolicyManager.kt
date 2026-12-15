package com.securecall.policy

import android.Manifest
import android.app.AlarmManager
import android.app.PendingIntent
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import android.os.UserManager
import android.telecom.TelecomManager
import com.securecall.MainActivity
import com.securecall.admin.SecureCallAdminReceiver
import com.securecall.data.EventLog
import com.securecall.data.Store

enum class CheckState { VERIFIED, FAILED, MANUAL }
data class Check(val title: String, val state: CheckState, val detail: String)
data class PolicyStatus(
    val checks: List<Check>,
    val checkedAt: Long,
    val maintenance: Boolean,
    val isDeviceOwner: Boolean
) {
    /** True only when every automated check passed and we are not in maintenance mode. */
    val callingOnlyActive: Boolean
        get() = isDeviceOwner && !maintenance && checks.none { it.state == CheckState.FAILED }
}

data class AppEntry(val pkg: String, val label: String, val system: Boolean, val hidden: Boolean)

/**
 * Wraps DevicePolicyManager. Everything here is a real OS-level policy; it only works when
 * SecureCall is the Device Owner (see docs/PROVISIONING.md).
 */
class PolicyManager(
    private val ctx: Context,
    private val store: Store,
    private val events: EventLog
) {
    private val dpm = ctx.getSystemService(DevicePolicyManager::class.java)
    private val pm = ctx.packageManager
    private val um = ctx.getSystemService(UserManager::class.java)
    val admin = ComponentName(ctx, SecureCallAdminReceiver::class.java)
    private val own: String = ctx.packageName

    fun isDeviceOwner(): Boolean = dpm.isDeviceOwnerApp(own)
    fun isMaintenance(): Boolean = store.maintenanceUntil > System.currentTimeMillis()
    fun isDefaultDialer(): Boolean =
        ctx.getSystemService(TelecomManager::class.java).defaultDialerPackage == own

    // ------------------------------------------------------------------ allowlist

    /** Packages that must stay usable for the phone to keep working (permission dialogs, Play Services). */
    private val essential = setOf(
        "com.google.android.permissioncontroller",
        "com.android.permissioncontroller",
        "com.google.android.gms",
        "com.google.android.gsf"
    )

    /** Sensible defaults offered on first run (only those actually installed are enabled). */
    private val defaultApps = listOf(
        "com.sec.android.app.camera", "com.android.camera", "com.google.android.GoogleCamera",
        "com.google.android.apps.nbu.paisa.user", // Google Pay
        "com.phonepe.app", "net.one97.paytm", "in.org.npci.upiapp"
    )

    /** Always hidden (when installed) unless explicitly allowed. User-installed launcher apps are hidden too. */
    private val denylist = listOf(
        "com.whatsapp", "com.whatsapp.w4b", "com.instagram.android", "com.facebook.katana",
        "com.facebook.orca", "com.google.android.youtube", "com.android.chrome",
        "com.sec.android.app.sbrowser", "org.mozilla.firefox", "com.android.vending",
        "com.google.android.apps.youtube.music", "org.telegram.messenger", "com.snapchat.android",
        "com.twitter.android", "com.zhiliaoapp.musically",
        "com.instagram.lite", "com.facebook.lite", "com.reddit.frontpage", "com.discord",
        "com.tumblr", "com.pinterest", "in.mohalla.sharechat", "in.mohalla.video", "com.next.innovation.takatak",
        "com.brave.browser", "com.microsoft.emmx", "com.opera.browser", "com.opera.mini.native",
        "com.duckduckgo.mobile.android", "com.kiwibrowser.browser", "com.UCMobile.intl",
        "com.tinder", "com.bumble.app", "com.snapchat.android", "org.thunderdog.challegram"
    )

    private val playStore = "com.android.vending"

    private fun isInstalled(pkg: String): Boolean = try {
        pm.getPackageInfo(pkg, PackageManager.MATCH_UNINSTALLED_PACKAGES); true
    } catch (e: PackageManager.NameNotFoundException) { false }

    fun ensureDefaults() {
        if (store.defaultsInitialised) return
        store.allowedPackages = defaultApps.filter { isInstalled(it) }.toSet()
        store.defaultsInitialised = true
    }

    fun effectiveAllowed(): Set<String> = buildSet {
        add(own)
        addAll(store.allowedPackages)
        addAll(essential)
    }

    /** All launchable apps (plus currently hidden ones) for the allowlist screen. */
    fun listApps(): List<AppEntry> {
        val out = linkedMapOf<String, AppEntry>()
        val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        for (ri in pm.queryIntentActivities(launcher, 0)) {
            val p = ri.activityInfo.packageName
            if (p == own) continue
            val sys = (ri.activityInfo.applicationInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
            out[p] = AppEntry(p, ri.loadLabel(pm).toString(), sys, false)
        }
        for (p in store.hiddenPackages) {
            if (p in out) continue
            val label = try {
                pm.getApplicationInfo(p, PackageManager.MATCH_UNINSTALLED_PACKAGES).loadLabel(pm).toString()
            } catch (e: Exception) { p }
            out[p] = AppEntry(p, label, false, true)
        }
        return out.values.sortedBy { it.label.lowercase() }
    }

    /** Allowed, launchable apps shown as shortcuts on the dashboard. */
    fun launchableAllowedApps(): List<AppEntry> =
        store.allowedPackages
            .filter { it != own && pm.getLaunchIntentForPackage(it) != null }
            .map { p ->
                val label = try { pm.getApplicationInfo(p, 0).loadLabel(pm).toString() } catch (e: Exception) { p }
                AppEntry(p, label, false, false)
            }
            .sortedBy { it.label.lowercase() }

    // ------------------------------------------------------------------ apply

    private fun alwaysRestrictions() = listOf(
        UserManager.DISALLOW_INSTALL_UNKNOWN_SOURCES,
        UserManager.DISALLOW_INSTALL_UNKNOWN_SOURCES_GLOBALLY,
        UserManager.DISALLOW_UNINSTALL_APPS,
        UserManager.DISALLOW_APPS_CONTROL,
        UserManager.DISALLOW_SAFE_BOOT,
        UserManager.DISALLOW_ADD_USER,
        UserManager.DISALLOW_ADD_MANAGED_PROFILE,
        UserManager.DISALLOW_CONFIG_VPN,       // no VPN apps to dodge the content filter
        UserManager.DISALLOW_NETWORK_RESET
    )

    /** Restrictions that must be present right now (depends on maintenance / settings). */
    private fun expectedRestrictions(): List<String> = buildList {
        addAll(alwaysRestrictions())
        if (!isMaintenance()) add(UserManager.DISALLOW_INSTALL_APPS)
        if (store.blockFactoryReset) add(UserManager.DISALLOW_FACTORY_RESET)
    }

    private val managedRestrictionKeys: List<String>
        get() = alwaysRestrictions() + UserManager.DISALLOW_INSTALL_APPS + UserManager.DISALLOW_FACTORY_RESET

    /**
     * Idempotent. Applies lock task allowlist, restrictions, home-screen replacement, permission grants
     * and app hiding. Returns false when not Device Owner or the OS rejected a call.
     */
    fun apply(): Boolean {
        if (!isDeviceOwner()) return false
        return try {
            ensureDefaults()
            val allowed = effectiveAllowed()
            dpm.setLockTaskPackages(admin, allowed.toTypedArray())
            dpm.setLockTaskFeatures(
                admin,
                DevicePolicyManager.LOCK_TASK_FEATURE_HOME or DevicePolicyManager.LOCK_TASK_FEATURE_SYSTEM_INFO
            )

            val expected = expectedRestrictions()
            for (key in managedRestrictionKeys) {
                if (key in expected) dpm.addUserRestriction(admin, key) else dpm.clearUserRestriction(admin, key)
            }

            dpm.setUninstallBlocked(admin, own, true)
            setHomeLauncher()
            grantPermissions()
            applyHiding(allowed)
            applyContentFilter()
            true
        } catch (e: SecurityException) {
            events.add("ALERT", "Policy apply rejected by OS: ${e.javaClass.simpleName}")
            false
        } catch (e: RuntimeException) {
            events.add("ALERT", "Policy apply error: ${e.javaClass.simpleName}")
            false
        }
    }

    // ------------------------------------------------------------------ adult-content filter

    /** CleanBrowsing "Adult Filter": blocks porn and forces safe search. Enforced system-wide via Private DNS. */
    private val filterHost = "adult-filter-dns.cleanbrowsing.org"

    private fun contentFilterOn(): Boolean = try {
        dpm.getGlobalPrivateDnsMode(admin) == DevicePolicyManager.PRIVATE_DNS_MODE_PROVIDER_HOSTNAME &&
            dpm.getGlobalPrivateDnsHost(admin) == filterHost
    } catch (e: Exception) { false }

    /** Needs a working internet connection the first time (the host is resolved when set). Retried on every apply(). */
    private fun applyContentFilter() {
        if (contentFilterOn()) return
        try {
            val r = dpm.setGlobalPrivateDnsModeSpecifiedHost(admin, filterHost)
            if (r != DevicePolicyManager.PRIVATE_DNS_SET_NO_ERROR) events.add("ALERT", "Content filter not set (code $r)")
            else events.add("ACTION", "Adult-content DNS filter enabled")
        } catch (e: Exception) {
            events.add("ALERT", "Content filter not set: ${e.javaClass.simpleName} (connect to the internet and reopen SecureCall)")
        }
    }

    // ------------------------------------------------------------------ unlock delay (anti-impulse)

    /** Maintenance mode and deactivation only become available this long after you ask for them. */
    val unlockDelayMs = 24L * 60 * 60 * 1000

    fun unlockRequested(): Boolean = store.unlockRequestedAt > 0L
    fun unlockReady(): Boolean = unlockRequested() && System.currentTimeMillis() >= store.unlockRequestedAt + unlockDelayMs
    fun unlockMsLeft(): Long = (store.unlockRequestedAt + unlockDelayMs - System.currentTimeMillis()).coerceAtLeast(0L)
    fun requestUnlock() {
        if (!unlockRequested()) { store.unlockRequestedAt = System.currentTimeMillis(); events.add("ACTION", "Unlock requested (24h wait)") }
    }
    fun cancelUnlock() { store.unlockRequestedAt = 0L; events.add("ACTION", "Unlock request cancelled") }

    private fun setHomeLauncher() {
        val filter = IntentFilter(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
            addCategory(Intent.CATEGORY_DEFAULT)
        }
        dpm.addPersistentPreferredActivity(admin, filter, ComponentName(ctx, MainActivity::class.java))
    }

    private fun grantPermissions() {
        val perms = buildList {
            add(Manifest.permission.CALL_PHONE)
            add(Manifest.permission.READ_PHONE_STATE)
            add(Manifest.permission.READ_CONTACTS)
            add(Manifest.permission.READ_CALL_LOG)
            if (Build.VERSION.SDK_INT >= 33) add(Manifest.permission.POST_NOTIFICATIONS)
        }
        for (p in perms) {
            try {
                dpm.setPermissionGrantState(admin, own, p, DevicePolicyManager.PERMISSION_GRANT_STATE_GRANTED)
            } catch (e: Exception) { /* verify() reports anything still missing */ }
        }
    }

    private fun applyHiding(allowed: Set<String>) {
        val targets = mutableSetOf<String>()
        val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        for (ri in pm.queryIntentActivities(launcher, 0)) {
            val p = ri.activityInfo.packageName
            val sys = (ri.activityInfo.applicationInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
            if (!sys && p != own) targets += p            // user-installed apps
        }
        for (p in denylist) if (isInstalled(p)) targets += p
        if (isMaintenance()) targets -= playStore
        targets -= allowed

        val hidden = mutableSetOf<String>()
        for (p in targets) {
            try { if (dpm.setApplicationHidden(admin, p, true) || dpm.isApplicationHidden(admin, p)) hidden += p }
            catch (e: Exception) { /* leave it; verify() will flag it */ }
        }
        for (p in store.hiddenPackages - targets) {
            try { dpm.setApplicationHidden(admin, p, false) } catch (e: Exception) { }
        }
        store.hiddenPackages = hidden
    }

    // ------------------------------------------------------------------ verify

    fun verify(): PolicyStatus {
        val checks = mutableListOf<Check>()
        fun add(title: String, ok: Boolean, okText: String, failText: String) =
            checks.add(Check(title, if (ok) CheckState.VERIFIED else CheckState.FAILED, if (ok) okText else failText))

        val owner = isDeviceOwner()
        add("Device Owner", owner, "SecureCall is the Device Owner", "Not provisioned - see Provisioning Guide")

        if (owner) {
            val lt = try { dpm.getLockTaskPackages(admin).toSet() } catch (e: Exception) { emptySet() }
            val need = effectiveAllowed()
            add("Lock task allowlist", lt.containsAll(need), "${need.size} packages allowed", "Allowlist not applied")

            val feat = try { dpm.getLockTaskFeatures(admin) } catch (e: Exception) { 0 }
            add("Lock task navigation", feat and DevicePolicyManager.LOCK_TASK_FEATURE_HOME != 0,
                "Home enabled, notification shade and recents disabled", "Lock task features not applied")

            val missing = expectedRestrictions().filter { !um.hasUserRestriction(it) }
            add("Device restrictions", missing.isEmpty(), "${expectedRestrictions().size} restrictions active",
                "Missing: ${missing.joinToString { it.removePrefix("no_") }}")

            val home = pm.resolveActivity(
                Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), PackageManager.MATCH_DEFAULT_ONLY
            )?.activityInfo?.packageName
            add("SecureCall is the home screen", home == own, "Default launcher is SecureCall",
                "Home is '${home ?: "none"}'")

            add("Adult-content filter", contentFilterOn(), "Private DNS locked to CleanBrowsing Adult Filter",
                "Not active - connect to the internet and reopen SecureCall")

            add("Uninstall blocked", dpm.isUninstallBlocked(admin, own), "SecureCall cannot be uninstalled by the user",
                "Uninstall block missing")

            val notHidden = store.hiddenPackages.filter {
                try { !dpm.isApplicationHidden(admin, it) } catch (e: Exception) { false }
            }
            add("Unapproved apps hidden", notHidden.isEmpty(), "${store.hiddenPackages.size} apps hidden",
                "Still visible: ${notHidden.joinToString()}")
        }

        add("Default dialer", isDefaultDialer(), "SecureCall handles calls", "Grant the dialer role (Permissions screen)")

        val needPerms = listOf(
            Manifest.permission.CALL_PHONE, Manifest.permission.READ_CONTACTS, Manifest.permission.READ_CALL_LOG
        )
        val missingPerms = needPerms.filter { ctx.checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }
        add("Calling permissions", missingPerms.isEmpty(), "Phone, contacts and call log granted",
            "Missing: ${missingPerms.joinToString { it.substringAfterLast('.') }}")

        val enc = dpm.storageEncryptionStatus
        add("Storage encryption",
            enc == DevicePolicyManager.ENCRYPTION_STATUS_ACTIVE ||
                enc == DevicePolicyManager.ENCRYPTION_STATUS_ACTIVE_PER_USER,
            "Device storage is encrypted", "Encryption not active")

        checks += Check("Emergency calling", CheckState.MANUAL,
            "No policy blocks it, but it is NOT tested automatically. Test it yourself (see docs/TESTING.md).")
        checks += Check("Incoming / outgoing calls", CheckState.MANUAL,
            "Place and receive a real call to confirm.")

        store.lastVerifiedAt = System.currentTimeMillis()
        return PolicyStatus(checks, store.lastVerifiedAt, isMaintenance(), owner)
    }

    // ------------------------------------------------------------------ maintenance

    fun startMaintenance(minutes: Int): Boolean {
        if (!unlockReady()) return false
        store.unlockRequestedAt = 0L
        store.maintenanceUntil = System.currentTimeMillis() + minutes * 60_000L
        apply()
        scheduleMaintenanceEnd()
        events.add("ACTION", "Maintenance mode started ($minutes min)")
        return true
    }

    fun endMaintenance() {
        store.maintenanceUntil = 0L
        cancelMaintenanceAlarm()
        apply()
        events.add("ACTION", "Maintenance mode ended")
    }

    fun scheduleMaintenanceEnd() {
        val at = store.maintenanceUntil
        if (at <= 0L) return
        ctx.getSystemService(AlarmManager::class.java).set(AlarmManager.RTC_WAKEUP, at, alarmIntent())
    }

    private fun cancelMaintenanceAlarm() {
        ctx.getSystemService(AlarmManager::class.java).cancel(alarmIntent())
    }

    private fun alarmIntent(): PendingIntent = PendingIntent.getBroadcast(
        ctx, 1, Intent(ctx, PolicyReceiver::class.java).setAction(PolicyReceiver.ACTION_MAINTENANCE_END),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )

    // ------------------------------------------------------------------ deactivate

    /**
     * Removes every policy and relinquishes Device Owner. After this SecureCall can be uninstalled
     * like a normal app. Caller must have verified the admin PIN and exited lock task mode.
     */
    @Suppress("DEPRECATION")
    fun deactivate(): Boolean {
        if (!isDeviceOwner() || !unlockReady()) return false
        return try {
            try { dpm.setGlobalPrivateDnsModeOpportunistic(admin) } catch (e: Exception) { }
            store.unlockRequestedAt = 0L
            for (p in store.hiddenPackages) { try { dpm.setApplicationHidden(admin, p, false) } catch (e: Exception) { } }
            store.hiddenPackages = emptySet()
            for (key in managedRestrictionKeys) dpm.clearUserRestriction(admin, key)
            dpm.setUninstallBlocked(admin, own, false)
            dpm.clearPackagePersistentPreferredActivities(admin, own)
            dpm.setLockTaskPackages(admin, emptyArray())
            dpm.setLockTaskFeatures(admin, 0)
            cancelMaintenanceAlarm()
            store.maintenanceUntil = 0L
            events.add("ACTION", "Lockdown deactivated by administrator")
            dpm.clearDeviceOwnerApp(own)
            true
        } catch (e: Exception) {
            events.add("ALERT", "Deactivation failed: ${e.javaClass.simpleName}")
            false
        }
    }
}
