package com.securecall.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap

val Navy = Color(0xFF070B1A)
val CardColor = Color(0xFF111A38)
val Blue = Color(0xFF2F6BFF)
val Cyan = Color(0xFF22D3EE)
val Green = Color(0xFF22C55E)
val Red = Color(0xFFEF4444)
val Amber = Color(0xFFF59E0B)
val TextPrimary = Color(0xFFEAF0FF)
val TextSecondary = Color(0xFF9AA7C7)
val KeyColor = Color(0xFF1A2548)

@Composable
fun SecureCallTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Blue, onPrimary = Color.White, secondary = Cyan,
            background = Navy, onBackground = TextPrimary,
            surface = CardColor, onSurface = TextPrimary, error = Red
        ),
        content = content
    )
}

@Composable
fun ScreenScaffold(
    title: String,
    onBack: (() -> Unit)? = null,
    trailing: @Composable RowScope.() -> Unit = {},
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        Modifier
            .fillMaxSize()
            .background(Navy)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Row(Modifier.fillMaxWidth().height(52.dp), verticalAlignment = Alignment.CenterVertically) {
            if (onBack != null) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TextPrimary)
                }
            }
            Text(
                title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold,
                color = TextPrimary, modifier = Modifier.weight(1f)
            )
            trailing()
        }
        Spacer(Modifier.height(8.dp))
        content()
    }
}

@Composable
fun ScCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    var m = modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(CardColor)
    if (onClick != null) m = m.clickable(onClick = onClick)
    Column(m.padding(16.dp), content = content)
}

@Composable
fun PrimaryButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    Button(
        onClick = onClick, enabled = enabled,
        modifier = modifier.fillMaxWidth().height(52.dp),
        shape = RoundedCornerShape(14.dp)
    ) { Text(text, fontWeight = FontWeight.SemiBold) }
}

@Composable
fun SecondaryButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick, modifier = modifier.fillMaxWidth().height(48.dp),
        shape = RoundedCornerShape(14.dp)
    ) { Text(text, color = TextPrimary) }
}

@Composable
fun StatusPill(text: String, color: Color) {
    Box(
        Modifier.clip(RoundedCornerShape(50)).background(color.copy(alpha = 0.18f))
            .padding(horizontal = 14.dp, vertical = 6.dp)
    ) { Text(text, color = color, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge) }
}

@Composable
fun Section(title: String) {
    Text(
        title.uppercase(), color = TextSecondary, style = MaterialTheme.typography.labelMedium,
        modifier = Modifier.padding(top = 16.dp, bottom = 6.dp)
    )
}

@Composable
fun BodyText(text: String, modifier: Modifier = Modifier, color: Color = TextSecondary) {
    Text(text, color = color, style = MaterialTheme.typography.bodyMedium, modifier = modifier)
}

@Composable
fun AppIcon(pkg: String, size: Dp = 40.dp) {
    val ctx = LocalContext.current
    val bmp = remember(pkg) {
        runCatching { ctx.packageManager.getApplicationIcon(pkg).toBitmap(96, 96).asImageBitmap() }.getOrNull()
    }
    if (bmp != null) Image(bmp, contentDescription = null, modifier = Modifier.size(size))
    else Spacer(Modifier.size(size))
}

@Composable
private fun KeyButton(label: String, onClick: () -> Unit) {
    Box(
        Modifier.size(72.dp).clip(CircleShape).background(KeyColor).clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) { Text(label, style = MaterialTheme.typography.headlineSmall, color = TextPrimary) }
}

/**
 * 6-digit PIN pad. [onComplete] is called with the PIN once 6 digits are entered; return an
 * error message to show (and clear the dots), or null when the PIN was accepted.
 */
@Composable
fun PinEntry(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    onComplete: (String) -> String?,
    extra: @Composable () -> Unit = {}
) {
    var digits by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = TextPrimary)
        Spacer(Modifier.height(6.dp))
        Text(subtitle, color = TextSecondary, textAlign = TextAlign.Center)
        Spacer(Modifier.height(24.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            repeat(6) { i ->
                Box(
                    Modifier.size(16.dp).clip(CircleShape)
                        .background(if (i < digits.length) Cyan else Color(0xFF2A3560))
                )
            }
        }
        Box(Modifier.height(36.dp), contentAlignment = Alignment.Center) {
            error?.let { Text(it, color = Red, textAlign = TextAlign.Center) }
        }
        val keys = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "", "0", "⌫")
        for (row in keys.chunked(3)) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.padding(vertical = 6.dp)) {
                for (k in row) {
                    if (k.isEmpty()) Spacer(Modifier.size(72.dp))
                    else KeyButton(k) {
                        error = null
                        if (k == "⌫") {
                            digits = digits.dropLast(1)
                        } else if (digits.length < 6) {
                            val next = digits + k
                            digits = next
                            if (next.length == 6) {
                                val result = onComplete(next)
                                digits = ""
                                error = result
                            }
                        }
                    }
                }
            }
        }
        extra()
    }
}
