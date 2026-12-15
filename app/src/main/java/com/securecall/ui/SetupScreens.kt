package com.securecall.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

const val ADMIN_COMPONENT = "com.securecall.app/com.securecall.admin.SecureCallAdminReceiver"

@Composable
fun WelcomeScreen(onNext: () -> Unit) {
    ScreenScaffold("Welcome") {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            Text("SecureCall", style = MaterialTheme.typography.displaySmall, color = TextPrimary, fontWeight = FontWeight.Bold)
            Text("Your Phone. Your Privacy. Your Control.", color = Cyan)
            Spacer(Modifier.height(20.dp))
            ScCard {
                Text("What it does", color = TextPrimary, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(6.dp))
                BodyText("Turns this phone into a dedicated calling device. After setup you can call, receive calls, use contacts, emergency calling, plus the few apps you approve (for example Camera and your UPI app). Everything else is hidden or blocked by Android itself.")
            }
            Spacer(Modifier.height(12.dp))
            ScCard {
                Text("Before you continue", color = Amber, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(6.dp))
                BodyText("1. Install your UPI app and sign in to it NOW. After lockdown, app installs are blocked.")
                BodyText("2. Back up photos and chats. Provisioning may need a factory reset (QR method) or removing your Google/Samsung accounts (ADB method).")
                BodyText("3. Write down the Google account of this phone. After any factory reset, Google's anti-theft lock (FRP) will ask for it.")
                BodyText("4. Keep a second phone or SIM nearby while you test, in case something goes wrong.")
            }
            Spacer(Modifier.height(12.dp))
            ScCard {
                Text("Honest limits", color = TextPrimary, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(6.dp))
                BodyText("SecureCall makes casual removal very hard. It cannot stop a determined person from wiping the phone from Android's recovery menu with hardware buttons, and it never blocks emergency calls.")
            }
        }
        PrimaryButton("Continue to provisioning guide", onClick = onNext)
    }
}

@Composable
fun ProvisionScreen(isDeviceOwner: Boolean, onRecheck: () -> Unit, onBack: () -> Unit) {
    ScreenScaffold("Provisioning guide", onBack) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            if (isDeviceOwner) StatusPill("DEVICE OWNER ACTIVE", Green) else StatusPill("NOT PROVISIONED YET", Amber)
            Spacer(Modifier.height(12.dp))
            BodyText("Installing the APK is not enough. Android only lets an app become Device Owner during setup. Two supported ways:")

            Section("Method A - ADB from a PC (no factory reset)")
            ScCard {
                BodyText("1. On this phone: Settings > About phone > Software information, tap Build number 7 times, then enable USB debugging in Developer options.")
                BodyText("2. Remove ALL accounts first (Settings > Accounts and backup): Google, Samsung account, any others. Remove Secure Folder / Dual Messenger / work profiles if you use them.")
                BodyText("3. Connect to a PC with Android platform-tools and run:")
                Spacer(Modifier.height(6.dp))
                Text(
                    "adb shell dpm set-device-owner $ADMIN_COMPONENT",
                    fontFamily = FontFamily.Monospace, color = Cyan, style = MaterialTheme.typography.bodySmall
                )
                Spacer(Modifier.height(6.dp))
                BodyText("4. Re-add your Google account afterwards, then come back here and press Re-check.")
            }

            Section("Method B - QR code (needs factory reset)")
            ScCard {
                BodyText("Factory-reset the phone. On the first Welcome screen tap the same spot 6 times to open the QR scanner, then scan a QR made with tools/make_provisioning_qr.py (see docs/PROVISIONING.md). It needs the APK hosted at a direct download link.")
            }

            Section("If it says 'already several users or accounts'")
            BodyText("That is Android refusing because an account or extra user still exists. Remove them, or use Method B.")
        }
        PrimaryButton("Re-check", onClick = onRecheck)
    }
}

@Composable
fun PinSetupScreen(onDone: (String) -> Unit) {
    var first by remember { mutableStateOf<String?>(null) }
    ScreenScaffold("Administrator PIN") {
        Spacer(Modifier.height(24.dp))
        if (first == null) {
            PinEntry(
                title = "Create PIN", subtitle = "6 digits. This PIN is the ONLY way to change or remove lockdown. There is no reset.",
                onComplete = { first = it; null }
            )
        } else {
            PinEntry(
                title = "Confirm PIN", subtitle = "Enter the same 6 digits again.",
                onComplete = { second ->
                    if (second == first) { onDone(second); null }
                    else { first = null; "PINs did not match. Start again." }
                }
            )
        }
    }
}

@Composable
fun PermissionsScreen(
    permsOk: Boolean,
    isDialer: Boolean,
    onRequestPerms: () -> Unit,
    onRequestDialer: () -> Unit,
    onContinue: () -> Unit
) {
    ScreenScaffold("Permissions") {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            BodyText("SecureCall needs these to be your phone app. It never uploads anything: the app has no internet permission.")
            Spacer(Modifier.height(12.dp))
            ScCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Phone, contacts, call log", color = TextPrimary, fontWeight = FontWeight.SemiBold)
                        BodyText("To place calls and show your contacts and recents.")
                    }
                    StatusPill(if (permsOk) "GRANTED" else "MISSING", if (permsOk) Green else Amber)
                }
                if (!permsOk) { Spacer(Modifier.height(10.dp)); SecondaryButton("Grant", onClick = onRequestPerms) }
            }
            Spacer(Modifier.height(12.dp))
            ScCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Default phone app", color = TextPrimary, fontWeight = FontWeight.SemiBold)
                        BodyText("Lets SecureCall show incoming and active calls.")
                    }
                    StatusPill(if (isDialer) "SET" else "NOT SET", if (isDialer) Green else Amber)
                }
                if (!isDialer) { Spacer(Modifier.height(10.dp)); SecondaryButton("Set as default", onClick = onRequestDialer) }
            }
        }
        PrimaryButton(if (permsOk && isDialer) "Continue" else "Continue anyway", onClick = onContinue)
    }
}
