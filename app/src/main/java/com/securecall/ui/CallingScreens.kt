package com.securecall.ui

import android.provider.CallLog
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.securecall.data.ContactItem
import com.securecall.data.PhoneData
import com.securecall.data.RecentItem
import com.securecall.policy.AppEntry
import com.securecall.policy.PolicyStatus
import java.text.DateFormat
import java.util.Date

@Composable
fun DashboardScreen(
    status: PolicyStatus?,
    missed: Int,
    apps: List<AppEntry>,
    streakDays: Int,
    onOpenApp: (String) -> Unit,
    onNav: (Screen) -> Unit,
    onAdmin: () -> Unit
) {
    ScreenScaffold(
        title = "SecureCall",
        trailing = {
            IconButton(onClick = onAdmin) { Icon(Icons.Default.Lock, "Administrator", tint = TextSecondary) }
        }
    ) {
        when {
            status == null -> {}
            status.maintenance -> StatusPill("MAINTENANCE MODE", Amber)
            status.callingOnlyActive -> StatusPill("CALLING-ONLY MODE ACTIVE", Green)
            else -> StatusPill("LOCKDOWN NOT VERIFIED", Amber)
        }
        if (status != null && !status.callingOnlyActive && !status.maintenance) {
            Spacer(Modifier.height(8.dp))
            BodyText("Some policy checks failed. Open the lock icon > Device Policy Status for details.")
        }
        Spacer(Modifier.height(12.dp))
        ScCard(onClick = { onNav(Screen.URGE) }) {
            Text(
                if (streakDays == 1) "Day 1 clean" else "$streakDays days clean",
                color = Green, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge
            )
            BodyText("Having an urge? Tap here. It passes.")
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Tile("Dialer", Icons.Default.Call, Modifier.weight(1f)) { onNav(Screen.DIALER) }
            Tile("Contacts", Icons.Default.Person, Modifier.weight(1f)) { onNav(Screen.CONTACTS) }
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Tile("Recents", Icons.Default.Star, Modifier.weight(1f), badge = missed) { onNav(Screen.RECENTS) }
            Tile("Emergency", Icons.Default.Warning, Modifier.weight(1f), tint = Red) { onNav(Screen.EMERGENCY) }
        }
        if (apps.isNotEmpty()) {
            Section("Approved apps")
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(apps, key = { it.pkg }) { app ->
                    ScCard(onClick = { onOpenApp(app.pkg) }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            AppIcon(app.pkg)
                            Spacer(Modifier.width(14.dp))
                            Text(app.label, color = TextPrimary, style = MaterialTheme.typography.titleMedium)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Tile(
    label: String,
    icon: ImageVector,
    modifier: Modifier,
    badge: Int = 0,
    tint: androidx.compose.ui.graphics.Color = Cyan,
    onClick: () -> Unit
) {
    ScCard(modifier = modifier, onClick = onClick) {
        Box(Modifier.fillMaxWidth().height(84.dp)) {
            Column(Modifier.align(Alignment.CenterStart)) {
                Icon(icon, null, tint = tint, modifier = Modifier.size(32.dp))
                Spacer(Modifier.height(10.dp))
                Text(label, color = TextPrimary, fontWeight = FontWeight.SemiBold)
            }
            if (badge > 0) {
                Box(
                    Modifier.align(Alignment.TopEnd).clip(CircleShape).background(Red).padding(horizontal = 8.dp, vertical = 2.dp)
                ) { Text(badge.toString(), color = androidx.compose.ui.graphics.Color.White, fontSize = 12.sp) }
            }
        }
    }
}

@Composable
fun DialerScreen(initial: String, onCall: (String) -> Unit, onBack: () -> Unit) {
    var number by remember(initial) { mutableStateOf(initial) }
    ScreenScaffold("Dialer", onBack) {
        Spacer(Modifier.height(16.dp))
        Text(
            number.ifEmpty { " " }, color = TextPrimary, fontSize = 34.sp, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().height(56.dp)
        )
        Spacer(Modifier.weight(1f))
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            for (row in listOf("123", "456", "789", "*0#")) {
                Row(horizontalArrangement = Arrangement.spacedBy(20.dp), modifier = Modifier.padding(vertical = 6.dp)) {
                    for (ch in row) {
                        Box(
                            Modifier.size(78.dp).clip(CircleShape).background(KeyColor)
                                .pointerInput(ch) {
                                    detectTapGestures(
                                        onTap = { number += ch },
                                        onLongPress = { if (ch == '0') number += "+" }
                                    )
                                },
                            contentAlignment = Alignment.Center
                        ) { Text(ch.toString(), color = TextPrimary, fontSize = 28.sp) }
                    }
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(20.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(top = 10.dp)
            ) {
                Spacer(Modifier.size(78.dp))
                Box(
                    Modifier.size(78.dp).clip(CircleShape).background(Green)
                        .clickable(enabled = number.isNotEmpty()) { onCall(number) },
                    contentAlignment = Alignment.Center
                ) { Icon(Icons.Default.Call, "Call", tint = androidx.compose.ui.graphics.Color.White, modifier = Modifier.size(34.dp)) }
                Box(
                    Modifier.size(78.dp).clip(CircleShape)
                        .pointerInput(Unit) {
                            detectTapGestures(onTap = { number = number.dropLast(1) }, onLongPress = { number = "" })
                        },
                    contentAlignment = Alignment.Center
                ) { Text("⌫", color = TextSecondary, fontSize = 28.sp) }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
fun ContactsScreen(onCall: (String) -> Unit, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val all = remember { PhoneData.contacts(ctx) }
    var query by remember { mutableStateOf("") }
    val shown = remember(query, all) {
        val q = query.trim().lowercase()
        val f = if (q.isEmpty()) all else all.filter {
            it.name.lowercase().contains(q) || it.number.filter(Char::isDigit).contains(q.filter(Char::isDigit).ifEmpty { "\u0000" })
        }
        f.sortedByDescending { it.starred }
    }
    ScreenScaffold("Contacts", onBack) {
        OutlinedTextField(
            value = query, onValueChange = { query = it }, singleLine = true,
            placeholder = { Text("Search contacts") }, modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))
        if (all.isEmpty()) BodyText("No contacts found (or permission missing).")
        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(shown, key = { it.name + it.number }) { c -> ContactRow(c, onCall) }
        }
    }
}

@Composable
private fun ContactRow(c: ContactItem, onCall: (String) -> Unit) {
    ScCard(onClick = { onCall(c.number) }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(c.name, color = TextPrimary, fontWeight = FontWeight.SemiBold)
                Text(c.number, color = TextSecondary, style = MaterialTheme.typography.bodySmall)
            }
            if (c.starred) Icon(Icons.Default.Star, "Favourite", tint = Amber)
        }
    }
}

@Composable
fun RecentsScreen(onCall: (String) -> Unit, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val items = remember { PhoneData.recents(ctx) }
    val fmt = remember { DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT) }
    ScreenScaffold("Recent calls", onBack) {
        if (items.isEmpty()) BodyText("No calls yet (or permission missing).")
        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(items) { r -> RecentRow(r, fmt.format(Date(r.date)), onCall) }
        }
    }
}

@Composable
private fun RecentRow(r: RecentItem, whenText: String, onCall: (String) -> Unit) {
    val (label, color) = when (r.type) {
        CallLog.Calls.MISSED_TYPE -> "Missed" to Red
        CallLog.Calls.OUTGOING_TYPE -> "Outgoing" to Cyan
        CallLog.Calls.INCOMING_TYPE -> "Incoming" to Green
        CallLog.Calls.REJECTED_TYPE -> "Declined" to Amber
        else -> "Call" to TextSecondary
    }
    ScCard(onClick = { onCall(r.number) }) {
        Text(r.name?.takeIf { it.isNotBlank() } ?: r.number.ifBlank { "Unknown" }, color = TextPrimary, fontWeight = FontWeight.SemiBold)
        Row {
            Text(label, color = color, style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.width(8.dp))
            Text(whenText, color = TextSecondary, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
fun EmergencyScreen(onCall: (String) -> Unit, onBack: () -> Unit) {
    var confirm by remember { mutableStateOf(false) }
    ScreenScaffold("Emergency", onBack) {
        Spacer(Modifier.height(24.dp))
        BodyText("Emergency calling is never restricted by SecureCall. You can also dial 112 from the Dialer.")
        Spacer(Modifier.height(32.dp))
        Box(
            Modifier.fillMaxWidth().height(120.dp).clip(RoundedCornerShape(20.dp)).background(Red)
                .clickable { confirm = true },
            contentAlignment = Alignment.Center
        ) { Text("CALL 112", color = androidx.compose.ui.graphics.Color.White, fontSize = 32.sp, fontWeight = FontWeight.Bold) }
    }
    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            containerColor = CardColor,
            title = { Text("Call emergency services?", color = TextPrimary) },
            text = { Text("This will call 112 now.", color = TextSecondary) },
            confirmButton = { TextButton(onClick = { confirm = false; onCall("112") }) { Text("Call 112", color = Red) } },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text("Cancel") } }
        )
    }
}
