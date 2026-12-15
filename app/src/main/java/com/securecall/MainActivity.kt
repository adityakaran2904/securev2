package com.securecall

import android.Manifest
import android.app.ActivityManager
import android.app.role.RoleManager
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.securecall.data.PhoneData
import com.securecall.policy.PolicyStatus
import com.securecall.security.AdminSession
import com.securecall.ui.*
import kotlinx.coroutines.delay

/**
 * The single UI host. It is also the device's HOME screen once SecureCall is Device Owner, and the
 * default dialer's entry point (ACTION_DIAL).
 */
class MainActivity : FragmentActivity() {

    private val statusState = mutableStateOf<PolicyStatus?>(null)
    private val tickState = mutableIntStateOf(0)
    private val dialRequest = mutableStateOf<String?>(null)

    private val permLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { refresh() }
    private val roleLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { refresh() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleDialIntent(intent)
        setContent { SecureCallTheme { Root() } }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleDialIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        refresh()
        enterLockTaskIfNeeded()
    }

    // ------------------------------------------------------------------ helpers

    private fun handleDialIntent(i: Intent?) {
        if (i == null) return
        if ((i.action == Intent.ACTION_DIAL || i.action == Intent.ACTION_VIEW) && i.data?.scheme == "tel") {
            dialRequest.value = Uri.decode(i.data?.schemeSpecificPart ?: "")
        }
    }

    private fun refresh() {
        val p = sc.policy
        val until = sc.store.maintenanceUntil
        if (until in 1..System.currentTimeMillis()) p.endMaintenance()
        if (p.isDeviceOwner()) p.apply()
        statusState.value = p.verify()
        tickState.intValue = tickState.intValue + 1
    }

    private fun enterLockTaskIfNeeded() {
        val p = sc.policy
        if (!p.isDeviceOwner() || p.isMaintenance()) return
        val am = getSystemService(ActivityManager::class.java)
        val dpm = getSystemService(android.app.admin.DevicePolicyManager::class.java)
        if (am.lockTaskModeState == ActivityManager.LOCK_TASK_MODE_NONE && dpm.isLockTaskPermitted(packageName)) {
            try { startLockTask() } catch (e: Exception) { sc.events.add("ALERT", "startLockTask failed") }
        }
    }

    private fun permsOk() = listOf(
        Manifest.permission.CALL_PHONE, Manifest.permission.READ_CONTACTS, Manifest.permission.READ_CALL_LOG
    ).all { checkSelfPermission(it) == android.content.pm.PackageManager.PERMISSION_GRANTED }

    private fun initialScreen(): Screen = when {
        !sc.policy.isDeviceOwner() -> Screen.WELCOME
        !sc.pin.isPinSet() -> Screen.PIN_SETUP
        !permsOk() || !sc.policy.isDefaultDialer() -> Screen.PERMISSIONS
        else -> Screen.DASHBOARD
    }

    private fun requestPerms() {
        val perms = buildList {
            add(Manifest.permission.CALL_PHONE); add(Manifest.permission.READ_PHONE_STATE)
            add(Manifest.permission.READ_CONTACTS); add(Manifest.permission.READ_CALL_LOG)
            if (Build.VERSION.SDK_INT >= 33) add(Manifest.permission.POST_NOTIFICATIONS)
        }
        permLauncher.launch(perms.toTypedArray())
    }

    private fun requestDialerRole() {
        val rm = getSystemService(RoleManager::class.java)
        if (rm.isRoleAvailable(RoleManager.ROLE_DIALER) && !rm.isRoleHeld(RoleManager.ROLE_DIALER)) {
            roleLauncher.launch(rm.createRequestRoleIntent(RoleManager.ROLE_DIALER))
        }
    }

    private fun place(number: String) {
        if (!PhoneData.placeCall(this, number)) {
            Toast.makeText(this, "Cannot place the call. Check permissions.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun openApp(pkg: String) {
        val i = packageManager.getLaunchIntentForPackage(pkg)
        if (i == null) { Toast.makeText(this, "App not available", Toast.LENGTH_SHORT).show(); return }
        try { startActivity(i) } catch (e: Exception) {
            Toast.makeText(this, "Blocked by policy", Toast.LENGTH_SHORT).show()
        }
    }

    private fun biometricAvailable(): Boolean =
        BiometricManager.from(this).canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG) ==
            BiometricManager.BIOMETRIC_SUCCESS

    private fun promptBiometric(onSuccess: () -> Unit) {
        val prompt = BiometricPrompt(
            this, ContextCompat.getMainExecutor(this),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    sc.events.add("INFO", "Administrator login (fingerprint)")
                    onSuccess()
                }
            }
        )
        prompt.authenticate(
            BiometricPrompt.PromptInfo.Builder()
                .setTitle("Administrator access")
                .setNegativeButtonText("Use PIN")
                .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG)
                .build()
        )
    }

    private fun doDeactivate(): Boolean {
        if (!sc.policy.unlockReady()) return false
        try { stopLockTask() } catch (e: Exception) { /* not in lock task */ }
        val ok = sc.policy.deactivate()
        AdminSession.close()
        refresh()
        return ok
    }

    // ------------------------------------------------------------------ UI

    @Composable
    private fun Root() {
        val tick = tickState.intValue
        val status = statusState.value
        var screen by rememberSaveable { mutableStateOf(initialScreen()) }
        var dialNumber by rememberSaveable { mutableStateOf("") }

        val req = dialRequest.value
        LaunchedEffect(req) {
            if (req != null) {
                dialNumber = req
                if (sc.policy.isDeviceOwner() && sc.pin.isPinSet()) screen = Screen.DIALER
                dialRequest.value = null
            }
        }
        LaunchedEffect(tick) {
            if (sc.policy.isDeviceOwner() && (screen == Screen.WELCOME || screen == Screen.PROVISION)) {
                screen = initialScreen()
            }
        }
        LaunchedEffect(screen) {
            while (screen.isAdmin) {
                if (!AdminSession.isOpen()) { screen = Screen.ADMIN_AUTH; break }
                delay(3000)
            }
        }

        BackHandler(
            enabled = screen !in setOf(Screen.DASHBOARD, Screen.WELCOME, Screen.PIN_SETUP, Screen.PERMISSIONS)
        ) {
            screen = when (screen) {
                Screen.PROVISION -> Screen.WELCOME
                Screen.ADMIN_HOME -> { AdminSession.close(); Screen.DASHBOARD }
                Screen.ADMIN_POLICY, Screen.ADMIN_APPS, Screen.ADMIN_PRIVACY, Screen.ADMIN_EVENTS,
                Screen.ADMIN_MAINTENANCE, Screen.ADMIN_SETTINGS, Screen.ADMIN_DEACTIVATE -> Screen.ADMIN_HOME
                else -> Screen.DASHBOARD
            }
        }

        val toDash = { dialNumber = ""; screen = Screen.DASHBOARD }
        val toAdmin = { screen = Screen.ADMIN_HOME }

        when (screen) {
            Screen.WELCOME -> WelcomeScreen { screen = Screen.PROVISION }
            Screen.PROVISION -> ProvisionScreen(
                isDeviceOwner = sc.policy.isDeviceOwner(),
                onRecheck = { refresh() },
                onBack = { screen = Screen.WELCOME }
            )
            Screen.PIN_SETUP -> PinSetupScreen { pin ->
                sc.pin.setPin(pin)
                sc.events.add("ACTION", "Administrator PIN created")
                refresh()
                screen = initialScreen()
            }
            Screen.PERMISSIONS -> PermissionsScreen(
                permsOk = permsOk(),
                isDialer = sc.policy.isDefaultDialer(),
                onRequestPerms = { requestPerms() },
                onRequestDialer = { requestDialerRole() },
                onContinue = { screen = Screen.DASHBOARD }
            )
            Screen.DASHBOARD -> {
                val missed = remember(tick, screen) { PhoneData.missedCount(this@MainActivity) }
                val apps = remember(tick, screen) { sc.policy.launchableAllowedApps() }
                if (sc.store.quitStartedAt == 0L) sc.store.quitStartedAt = System.currentTimeMillis()
                val streak = ((System.currentTimeMillis() - sc.store.quitStartedAt) / 86_400_000L).toInt()
                DashboardScreen(
                    status = status, missed = missed, apps = apps, streakDays = streak,
                    onOpenApp = { openApp(it) },
                    onNav = { screen = it },
                    onAdmin = { screen = if (AdminSession.isOpen()) Screen.ADMIN_HOME else Screen.ADMIN_AUTH }
                )
            }
            Screen.URGE -> UrgeScreen(
                streakDays = ((System.currentTimeMillis() - sc.store.quitStartedAt) / 86_400_000L).toInt(),
                onCallSomeone = { screen = Screen.CONTACTS },
                onSurvived = { sc.store.urgesSurvived = sc.store.urgesSurvived + 1; screen = Screen.DASHBOARD },
                onSlipped = { sc.store.quitStartedAt = System.currentTimeMillis(); screen = Screen.DASHBOARD },
                onBack = toDash
            )
            Screen.DIALER -> DialerScreen(dialNumber, onCall = { place(it) }, onBack = toDash)
            Screen.CONTACTS -> ContactsScreen(onCall = { place(it) }, onBack = toDash)
            Screen.RECENTS -> RecentsScreen(onCall = { place(it) }, onBack = toDash)
            Screen.EMERGENCY -> EmergencyScreen(onCall = { place(it) }, onBack = toDash)

            Screen.ADMIN_AUTH -> AdminAuthScreen(
                biometricAvailable = biometricAvailable(),
                biometricEnabled = sc.store.biometricEnabled,
                onBiometric = { promptBiometric { AdminSession.open(); screen = Screen.ADMIN_HOME } },
                onSuccess = { AdminSession.open(); screen = Screen.ADMIN_HOME },
                onCancel = { screen = Screen.DASHBOARD }
            )
            Screen.ADMIN_HOME -> AdminHomeScreen(
                onNav = { screen = it },
                onLock = { AdminSession.close(); screen = Screen.DASHBOARD }
            )
            Screen.ADMIN_POLICY -> AdminPolicyScreen(status, onReapply = { refresh() }, onBack = toAdmin)
            Screen.ADMIN_APPS -> AdminAppsScreen(onBack = toAdmin, onChanged = { refresh() })
            Screen.ADMIN_PRIVACY -> AdminPrivacyScreen(status, onBack = toAdmin)
            Screen.ADMIN_EVENTS -> AdminEventsScreen(onBack = toAdmin)
            Screen.ADMIN_MAINTENANCE -> {
                val remaining = ((sc.store.maintenanceUntil - System.currentTimeMillis()) / 60_000L + 1).coerceAtLeast(0)
                AdminMaintenanceScreen(
                    active = sc.policy.isMaintenance(),
                    remainingMin = remaining,
                    onStart = {
                        if (sc.policy.startMaintenance(15)) {
                            try { stopLockTask() } catch (e: Exception) { }
                        }
                        refresh()
                    },
                    onEnd = {
                        sc.policy.endMaintenance()
                        enterLockTaskIfNeeded()
                        refresh()
                    },
                    onOpenSettings = {
                        try { startActivity(Intent(Settings.ACTION_SETTINGS)) } catch (e: Exception) { }
                    },
                    onOpenStore = { openApp("com.android.vending") },
                    onBack = toAdmin
                )
            }
            Screen.ADMIN_SETTINGS -> AdminSettingsScreen(
                biometricAvailable = biometricAvailable(),
                onChanged = { refresh() },
                onBack = toAdmin
            )
            Screen.ADMIN_DEACTIVATE -> AdminDeactivateScreen(
                onDeactivate = {
                    val ok = doDeactivate()
                    if (ok) screen = Screen.WELCOME
                    ok
                },
                onBack = toAdmin
            )
        }
    }
}
