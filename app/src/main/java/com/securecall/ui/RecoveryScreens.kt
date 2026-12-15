package com.securecall.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

/** 10-minute "urge surfing" screen: urges peak and fade; this just helps you outlast the peak. */
@Composable
fun UrgeScreen(
    streakDays: Int,
    onCallSomeone: () -> Unit,
    onSurvived: () -> Unit,
    onSlipped: () -> Unit,
    onBack: () -> Unit
) {
    val total = 10 * 60
    var left by remember { mutableIntStateOf(total) }
    var confirmSlip by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        while (left > 0) { delay(1000); left-- }
    }
    val elapsed = total - left
    val phase = elapsed % 14
    val breath = when {
        phase < 4 -> "Breathe in..."
        phase < 8 -> "Hold..."
        else -> "Breathe out slowly..."
    }

    ScreenScaffold("This will pass", onBack) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                "%d:%02d".format(left / 60, left % 60),
                color = Cyan, fontSize = 56.sp, fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(4.dp))
            Text(
                if (left > 0) breath else "You outlasted it.",
                color = TextPrimary, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(16.dp))
            ScCard {
                Text("Do one of these right now", color = TextPrimary, fontWeight = FontWeight.SemiBold)
                BodyText("1. Stand up and go where other people are (not your bedroom or bathroom).")
                BodyText("2. Drink a glass of water and walk for 5 minutes.")
                BodyText("3. Do 20 push-ups or squats.")
                BodyText("4. Call or message someone you trust.")
            }
            Spacer(Modifier.height(8.dp))
            BodyText(
                "An urge usually peaks and fades within 10 to 20 minutes, even if you do nothing. " +
                    "You are $streakDays day(s) in. Every urge you ride out makes the next one weaker.",
                modifier = Modifier.padding(horizontal = 4.dp)
            )
            Spacer(Modifier.height(16.dp))
            SecondaryButton("Call someone", onClick = onCallSomeone)
            Spacer(Modifier.height(8.dp))
            PrimaryButton("I got through it", onClick = onSurvived)
            Spacer(Modifier.height(8.dp))
            TextButton(onClick = { confirmSlip = true }) { Text("I slipped - restart my count", color = TextSecondary) }
            BodyText("A slip is not the end. Restart the count and keep going.", modifier = Modifier.padding(horizontal = 4.dp))
        }
    }
    if (confirmSlip) {
        AlertDialog(
            onDismissRequest = { confirmSlip = false },
            containerColor = CardColor,
            title = { Text("Restart your count?", color = TextPrimary) },
            text = { Text("That is okay. What matters is that you keep going.", color = TextSecondary) },
            confirmButton = { TextButton(onClick = { confirmSlip = false; onSlipped() }) { Text("Restart", color = Cyan) } },
            dismissButton = { TextButton(onClick = { confirmSlip = false }) { Text("Cancel") } }
        )
    }
}
