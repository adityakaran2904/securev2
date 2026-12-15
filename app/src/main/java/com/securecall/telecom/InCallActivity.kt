package com.securecall.telecom

import android.os.Bundle
import android.telecom.Call
import android.telecom.CallAudioState
import android.telecom.VideoProfile
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.securecall.data.PhoneData
import com.securecall.ui.*
import kotlinx.coroutines.delay

class InCallActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setShowWhenLocked(true)
        setTurnScreenOn(true)
        setContent { SecureCallTheme { InCallScreen(onNoCalls = { finish() }) } }
    }
}

@Suppress("DEPRECATION")
@Composable
private fun InCallScreen(onNoCalls: () -> Unit) {
    val ctx = LocalContext.current
    val calls by CallManager.calls.collectAsState()
    val tick by CallManager.tick.collectAsState()
    val audio by CallManager.audio.collectAsState()
    var showKeypad by remember { mutableStateOf(false) }

    LaunchedEffect(calls) {
        if (calls.isEmpty()) { delay(600); if (CallManager.calls.value.isEmpty()) onNoCalls() }
    }

    val call = remember(calls, tick) { CallManager.primary() }
    if (call == null) {
        Box(Modifier.fillMaxSize().background(Navy), contentAlignment = Alignment.Center) {
            Text("Call ended", color = TextSecondary)
        }
        return
    }

    val state = remember(tick, call) { call.state }
    val number = remember(tick, call) { call.details.handle?.schemeSpecificPart ?: "" }
    val name = remember(number) { PhoneData.lookupName(ctx, number) }
    val ringing = state == Call.STATE_RINGING
    val statusText = when (state) {
        Call.STATE_RINGING -> "Incoming call"
        Call.STATE_DIALING, Call.STATE_CONNECTING -> "Calling..."
        Call.STATE_ACTIVE -> "Connected"
        Call.STATE_HOLDING -> "On hold"
        Call.STATE_DISCONNECTING, Call.STATE_DISCONNECTED -> "Ending call"
        else -> ""
    }

    var elapsed by remember { mutableLongStateOf(0L) }
    LaunchedEffect(state, call) {
        while (state == Call.STATE_ACTIVE) {
            val start = call.details.connectTimeMillis
            elapsed = if (start > 0) (System.currentTimeMillis() - start) / 1000 else 0
            delay(500)
        }
    }

    val muted = audio?.isMuted == true
    val speaker = audio?.route == CallAudioState.ROUTE_SPEAKER

    Column(
        Modifier.fillMaxSize().background(Navy).statusBarsPadding().navigationBarsPadding().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(48.dp))
        Text(statusText, color = Cyan, style = MaterialTheme.typography.labelLarge)
        Spacer(Modifier.height(16.dp))
        Text(
            name ?: number.ifBlank { "Unknown" }, color = TextPrimary, fontSize = 32.sp,
            fontWeight = FontWeight.Bold, textAlign = TextAlign.Center
        )
        if (name != null) Text(number, color = TextSecondary)
        Spacer(Modifier.height(8.dp))
        if (state == Call.STATE_ACTIVE) {
            Text(String.format("%02d:%02d", elapsed / 60, elapsed % 60), color = TextPrimary, fontSize = 20.sp)
        }
        Spacer(Modifier.weight(1f))

        if (ringing) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                RoundAction("Decline", Red) { call.reject(false, null) }
                RoundAction("Answer", Green) { call.answer(VideoProfile.STATE_AUDIO_ONLY) }
            }
        } else {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                ToggleAction("Mute", muted) { CallManager.service?.setMuted(!muted) }
                ToggleAction("Keypad", showKeypad) { showKeypad = !showKeypad }
                ToggleAction("Speaker", speaker) {
                    CallManager.service?.setAudioRoute(
                        if (speaker) CallAudioState.ROUTE_WIRED_OR_EARPIECE else CallAudioState.ROUTE_SPEAKER
                    )
                }
            }
            Spacer(Modifier.height(28.dp))
            RoundAction("End", Red) { call.disconnect() }
        }
        Spacer(Modifier.height(24.dp))
    }

    if (showKeypad) {
        DtmfDialog(call = call, onDismiss = { showKeypad = false })
    }
}

@Composable
private fun RoundAction(label: String, color: Color, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(76.dp).clip(CircleShape).background(color).clickable(onClick = onClick),
            contentAlignment = Alignment.Center
        ) { Text(label, color = Color.White, fontWeight = FontWeight.Bold) }
    }
}

@Composable
private fun ToggleAction(label: String, on: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.size(80.dp).clip(CircleShape).background(if (on) Blue else KeyColor).clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) { Text(label, color = TextPrimary, style = MaterialTheme.typography.labelLarge) }
}

@Composable
private fun DtmfDialog(call: Call, onDismiss: () -> Unit) {
    var pressed by remember { mutableStateOf<Char?>(null) }
    LaunchedEffect(pressed) {
        val c = pressed ?: return@LaunchedEffect
        call.playDtmfTone(c)
        delay(150)
        call.stopDtmfTone()
        pressed = null
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
        containerColor = CardColor,
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                for (row in listOf("123", "456", "789", "*0#")) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(vertical = 4.dp)) {
                        for (ch in row) {
                            Box(
                                Modifier.size(60.dp).clip(CircleShape).background(KeyColor).clickable { pressed = ch },
                                contentAlignment = Alignment.Center
                            ) { Text(ch.toString(), color = TextPrimary, fontSize = 22.sp) }
                        }
                    }
                }
            }
        }
    )
}
