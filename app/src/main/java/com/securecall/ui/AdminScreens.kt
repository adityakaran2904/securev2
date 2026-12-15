package com.securecall.ui

import android.Manifest
import android.content.pm.PackageManager
import android.app.admin.DevicePolicyManager
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.securecall.policy.CheckState
import com.securecall.policy.PolicyStatus
import com.securecall.security.PinManager
import com.securecall.sc
import java.text.DateFormat
import java.util.Date

private fun fmtTime(t: Long): String =
    if (t <= 0) "never" else DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.MEDIUM).format(Date(t))

@Composable
fun AdminAuthScreen(
    biometricAvailable: Boolean,
    biometricEnabled: Boolean,
    onBiometric: () -> Unit,
    onSuccess: () -> Unit,
    onCancel: () -> Unit
) {
    val pin = LocalContext.current.sc.pin
    val events = LocalContext.current.sc.events
    ScreenScaffold("Administrator", onBack = onCancel) {
        Spacer(Modifier.height(16.dp))
        PinEntry(
            title = "Administrator access",
            subtitle = "Enter your 6-digit PIN",
            onComplete = { entered ->
                when (val r = pin.verify(entered)) {
                    PinManager.VerifyResult.Ok -> { events.add("INFO", "Administrator login"); onSuccess(); null }
                    is PinManager.VerifyResult.Wrong -> {
                        events.add("ALERT", "Wrong administrator PIN")
                        "Wrong PIN. ${r.attemptsLeft} attempts before lockout."
                    }
                    is PinManager.VerifyResult.Locked -> "Too many attempts. Try again in ${(r.retryAfterMs / 1000) + 1}s."
                }
            },
            extra = {
                if (biometricAvailable && biometricEnabled) {
                    Spacer(Modifier.height(8.dp))
                    TextButton(onClick = onBiometric) { Text("Use fingerprint", color = Cyan) }
                }
            }
        )
    }
}

@Composable
fun AdminHomeScreen(onNav: (Screen) -> Unit, onLock: () -> Unit) {
    ScreenScaffold("Administrator", onBack = onLock) {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            MenuItem("Device policy status", "Verify what is really enforced") { onNav(Screen.ADMIN_POLICY) }
            MenuItem("Approved applications", "Choose what stays usable") { onNav(Screen.ADMIN_APPS) }
            MenuItem("Privacy dashboard", "Permissions, encryption, data handling") { onNav(Screen.ADMIN_PRIVACY) }
            MenuItem("Security events", "Recent policy and login events") { onNav(Screen.ADMIN_EVENTS) }
            MenuItem("Maintenance mode", "Temporarily allow installs and Settings") { onNav(Screen.ADMIN_MAINTENANCE) }
            MenuItem("Settings", "PIN, fingerprint, factory-reset block") { onNav(Screen.ADMIN_SETTINGS) }
            MenuItem("Recovery and deactivation", "Remove lockdown completely") { onNav(Screen.ADMIN_DEACTIVATE) }
            Spacer(Modifier.height(8.dp))
            SecondaryButton("Lock administrator area", onClick = onLock)
        }
    }
}

@Composable
private fun MenuItem(title: String, subtitle: String, onClick: () -> Unit) {
    ScCard(onClick = onClick) {
        Text(title, color = TextPrimary, fontWeight = FontWeight.SemiBold)
        BodyText(subtitle)
    }
}

@Composable
fun AdminPolicyScreen(status: PolicyStatus?, onReapply: () -> Unit, onBack: () -> Unit) {
    ScreenScaffold("Device policy status", onBack) {
        if (status != null) {
            when {
                status.maintenance -> StatusPill("MAINTENANCE MODE", Amber)
                status.callingOnlyActive -> StatusPill("CALLING-ONLY MODE ACTIVE", Green)
                else -> StatusPill("NOT FULLY ENFORCED", Red)
            }
            BodyText("Last verified: ${fmtTime(status.checkedAt)}", Modifier.padding(top = 6.dp))
        }
        Spacer(Modifier.height(8.dp))
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(status?.checks ?: emptyList()) { c ->
                val color = when (c.state) { CheckState.VERIFIED -> Green; CheckState.FAILED -> Red; CheckState.MANUAL -> Amber }
                val tag = when (c.state) { CheckState.VERIFIED -> "VERIFIED"; CheckState.FAILED -> "FAILED"; CheckState.MANUAL -> "CHECK MANUALLY" }
                ScCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(c.title, color = TextPrimary, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        Text(tag, color = color, style = MaterialTheme.typography.labelMedium)
                    }
                    BodyText(c.detail)
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        PrimaryButton("Re-apply and verify", onClick = onReapply)
    }
}

@Composable
fun AdminAppsScreen(onBack: () -> Unit, onChanged: () -> Unit) {
    val app = LocalContext.current.sc
    var refresh by remember { mutableIntStateOf(0) }
    val apps = remember(refresh) { app.policy.listApps() }
    var allowed by remember(refresh) { mutableStateOf(app.store.allowedPackages) }
    ScreenScaffold("Approved applications", onBack) {
        BodyText("Phone, contacts, permission dialogs and Google Play services are always allowed. Turn on only what you really need. Hidden apps are not deleted; they come back if you approve them or deactivate SecureCall.")
        Spacer(Modifier.height(8.dp))
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(apps, key = { it.pkg }) { a ->
                ScCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AppIcon(a.pkg, 36.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(a.label, color = TextPrimary, fontWeight = FontWeight.SemiBold)
                            BodyText(a.pkg + if (a.hidden) "  (hidden)" else "")
                        }
                        Switch(
                            checked = a.pkg in allowed,
                            onCheckedChange = { on ->
                                val next = if (on) allowed + a.pkg else allowed - a.pkg
                                allowed = next
                                app.store.allowedPackages = next
                                app.policy.apply()
                                app.events.add("ACTION", "Allowlist changed")
                                onChanged()
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun AdminPrivacyScreen(status: PolicyStatus?, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val app = ctx.sc
    val hasInternet = remember {
        val info = ctx.packageManager.getPackageInfo(ctx.packageName, PackageManager.GET_PERMISSIONS)
        info.requestedPermissions?.contains(Manifest.permission.INTERNET) == true
    }
    val enc = ctx.getSystemService(DevicePolicyManager::class.java).storageEncryptionStatus
    val encrypted = enc == DevicePolicyManager.ENCRYPTION_STATUS_ACTIVE ||
        enc == DevicePolicyManager.ENCRYPTION_STATUS_ACTIVE_PER_USER
    val perms = listOf(
        "Phone (place calls)" to Manifest.permission.CALL_PHONE,
        "Contacts (read)" to Manifest.permission.READ_CONTACTS,
        "Call log (read)" to Manifest.permission.READ_CALL_LOG
    )
    ScreenScaffold("Privacy dashboard", onBack) {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            FactRow("Lockdown", when {
                status == null -> "unknown"
                status.maintenance -> "maintenance mode"
                status.callingOnlyActive -> "all automated checks passed"
                else -> "NOT fully enforced"
            }, status?.callingOnlyActive == true)
            FactRow("Internet permission in SecureCall", if (hasInternet) "REQUESTED" else "none - the app cannot use the network", !hasInternet)
            FactRow("Device storage encryption", if (encrypted) "active" else "not active", encrypted)
            FactRow("Apps allowed", "${app.store.allowedPackages.size} approved, ${app.store.hiddenPackages.size} hidden", true)
            for ((label, p) in perms) {
                val ok = ctx.checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED
                FactRow(label, if (ok) "granted" else "not granted", ok)
            }
            FactRow("Last verification", fmtTime(app.store.lastVerifiedAt), true)
            ScCard {
                Text("Data handling", color = TextPrimary, fontWeight = FontWeight.SemiBold)
                BodyText("This build has no analytics, ads, call recording or upload code. Contacts and call history are read live from Android and never copied. The only data SecureCall stores is its settings, an encrypted PIN verifier and a 100-entry event log without phone numbers.")
            }
        }
    }
}

@Composable
private fun FactRow(label: String, value: String, good: Boolean) {
    ScCard {
        Text(label, color = TextSecondary, style = MaterialTheme.typography.labelMedium)
        Text(value, color = if (good) Green else Amber, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun AdminEventsScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val events = remember { ctx.sc.events.all() }
    ScreenScaffold("Security events", onBack) {
        if (events.isEmpty()) BodyText("No events yet.")
        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(events) { e ->
                ScCard {
                    Row {
                        Text(
                            e.level, color = if (e.level == "ALERT") Red else if (e.level == "ACTION") Amber else Cyan,
                            style = MaterialTheme.typography.labelMedium, modifier = Modifier.width(64.dp)
                        )
                        Text(fmtTime(e.time), color = TextSecondary, style = MaterialTheme.typography.labelMedium)
                    }
                    Text(e.message, color = TextPrimary)
                }
            }
        }
    }
}

/** Shows the 24-hour wait. Runs [content] only once the wait is over. */
@Composable
private fun UnlockGate(content: @Composable ColumnScope.() -> Unit) {
    val app = LocalContext.current.sc
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(tick) { kotlinx.coroutines.delay(30_000); tick++ }
    @Suppress("UNUSED_EXPRESSION") tick
    when {
        app.policy.unlockReady() -> {
            StatusPill("UNLOCK AVAILABLE", Green)
            Spacer(Modifier.height(12.dp))
            content()
        }
        app.policy.unlockRequested() -> {
            val ms = app.policy.unlockMsLeft()
            StatusPill("AVAILABLE IN ${ms / 3_600_000L}h ${(ms / 60_000L) % 60}m", Amber)
            Spacer(Modifier.height(8.dp))
            BodyText("This wait is on purpose. If it was an impulse, it will have passed by then.")
            Spacer(Modifier.height(12.dp))
            SecondaryButton("Cancel request") { app.policy.cancelUnlock(); tick++ }
        }
        else -> {
            BodyText("To protect you from impulses, this needs a 24-hour wait. Ask now and come back tomorrow.")
            Spacer(Modifier.height(12.dp))
            PrimaryButton("Request unlock (24h wait)") { app.policy.requestUnlock(); tick++ }
        }
    }
}

@Composable
fun AdminMaintenanceScreen(
    active: Boolean,
    remainingMin: Long,
    onStart: () -> Unit,
    onEnd: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenStore: () -> Unit,
    onBack: () -> Unit
) {
    ScreenScaffold("Maintenance mode", onBack) {
        BodyText("Temporarily ends lock mode for 15 minutes so you can install an app, update apps or change Android settings. Everything is locked down again automatically afterwards. The re-lock fully completes when you return to SecureCall.")
        Spacer(Modifier.height(16.dp))
        if (!active) {
            UnlockGate { PrimaryButton("Start 15-minute maintenance", onClick = onStart) }
        } else {
            StatusPill("ACTIVE - about $remainingMin min left", Amber)
            Spacer(Modifier.height(12.dp))
            SecondaryButton("Open Android Settings", onClick = onOpenSettings)
            Spacer(Modifier.height(8.dp))
            SecondaryButton("Open Play Store", onClick = onOpenStore)
            Spacer(Modifier.height(8.dp))
            PrimaryButton("End maintenance now", onClick = onEnd)
        }
    }
}

@Composable
fun AdminSettingsScreen(
    biometricAvailable: Boolean,
    onChanged: () -> Unit,
    onBack: () -> Unit
) {
    val app = LocalContext.current.sc
    var bio by remember { mutableStateOf(app.store.biometricEnabled) }
    var frp by remember { mutableStateOf(app.store.blockFactoryReset) }
    var changing by remember { mutableStateOf(false) }
    var firstPin by remember { mutableStateOf<String?>(null) }
    var done by remember { mutableStateOf(false) }

    ScreenScaffold("Settings", onBack) {
        if (changing) {
            if (firstPin == null) {
                PinEntry("New PIN", "Enter a new 6-digit PIN", onComplete = { firstPin = it; null })
            } else {
                PinEntry("Confirm new PIN", "Enter it again", onComplete = { second ->
                    if (second == firstPin) {
                        app.pin.setPin(second)
                        app.events.add("ACTION", "Administrator PIN changed")
                        changing = false; firstPin = null; done = true; null
                    } else { firstPin = null; "PINs did not match." }
                })
            }
            return@ScreenScaffold
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (done) StatusPill("PIN CHANGED", Green)
            SecondaryButton("Change administrator PIN") { changing = true; done = false }
            ScCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Fingerprint for admin login", color = TextPrimary, fontWeight = FontWeight.SemiBold)
                        BodyText(if (biometricAvailable) "Any fingerprint enrolled on this phone will work. Off by default." else "No strong biometric enrolled.")
                    }
                    Switch(checked = bio, enabled = biometricAvailable, onCheckedChange = {
                        bio = it; app.store.biometricEnabled = it; app.events.add("ACTION", "Biometric admin login ${if (it) "on" else "off"}")
                    })
                }
            }
            ScCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Block factory reset from Settings", color = TextPrimary, fontWeight = FontWeight.SemiBold)
                        BodyText("Does NOT stop a reset from the recovery menu. See docs/RECOVERY.md.")
                    }
                    Switch(checked = frp, onCheckedChange = {
                        frp = it; app.store.blockFactoryReset = it; app.policy.apply()
                        app.events.add("ACTION", "Factory-reset block ${if (it) "on" else "off"}"); onChanged()
                    })
                }
            }
        }
    }
}

@Composable
fun AdminDeactivateScreen(onDeactivate: () -> Boolean, onBack: () -> Unit) {
    val app = LocalContext.current.sc
    var verified by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    ScreenScaffold("Recovery and deactivation", onBack) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            ScCard {
                Text("What deactivation does", color = TextPrimary, fontWeight = FontWeight.SemiBold)
                BodyText("Removes every restriction, un-hides every app, stops using SecureCall as the home screen and gives up Device Owner. Afterwards SecureCall can be uninstalled like a normal app.")
            }
            Spacer(Modifier.height(8.dp))
            ScCard {
                Text("If you forget the PIN", color = Amber, fontWeight = FontWeight.SemiBold)
                BodyText("There is no backdoor and no reset code. The only way out is a factory reset from Android's recovery menu, which erases the phone and then requires the Google account that was on it. Details: docs/RECOVERY.md.")
            }
            Spacer(Modifier.height(16.dp))
            if (failed) BodyText("Deactivation failed. See Security events.", color = Red)
            if (!verified) {
                UnlockGate {
                PinEntry("Confirm PIN", "Re-enter your PIN to continue", onComplete = { entered ->
                    when (val r = app.pin.verify(entered)) {
                        PinManager.VerifyResult.Ok -> { verified = true; null }
                        is PinManager.VerifyResult.Wrong -> "Wrong PIN. ${r.attemptsLeft} attempts left."
                        is PinManager.VerifyResult.Locked -> "Locked. Try again in ${(r.retryAfterMs / 1000) + 1}s."
                    }
                })
                }
            } else {
                PrimaryButton("Deactivate SecureCall", onClick = { confirm = true })
            }
        }
    }
    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            containerColor = CardColor,
            title = { Text("Remove lockdown?", color = TextPrimary) },
            text = { Text("This phone will go back to being a normal smartphone.", color = TextSecondary) },
            confirmButton = {
                TextButton(onClick = { confirm = false; failed = !onDeactivate() }) { Text("Deactivate", color = Red) }
            },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text("Cancel") } }
        )
    }
}
