package com.naufal.nafpulse.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.naufal.nafpulse.ui.theme.AmberAccent
import com.naufal.nafpulse.ui.theme.AmberAccentSoft
import com.naufal.nafpulse.ui.theme.CoralDown
import com.naufal.nafpulse.ui.theme.CoralDownSoft
import com.naufal.nafpulse.ui.theme.EmeraldUp
import com.naufal.nafpulse.ui.theme.EmeraldUpSoft
import com.naufal.nafpulse.ui.theme.SkyInfo
import com.naufal.nafpulse.ui.theme.SlateBorder
import com.naufal.nafpulse.ui.theme.SlateElevated
import com.naufal.nafpulse.ui.theme.TextMuted
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun StatusBadge(
    status: String,
    isActive: Boolean = true,
    modifier: Modifier = Modifier
) {
    val (label, fgColor, bgColor) = when {
        !isActive -> Triple("PAUSED", TextMuted, SlateElevated)
        status.equals("UP", ignoreCase = true) -> Triple("UP", EmeraldUp, EmeraldUpSoft)
        status.equals("DOWN", ignoreCase = true) -> Triple("DOWN", CoralDown, CoralDownSoft)
        else -> Triple("PENDING", AmberAccent, AmberAccentSoft)
    }

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(bgColor)
            .border(1.dp, fgColor.copy(alpha = 0.4f), RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(fgColor)
        )
        Text(
            text = label,
            color = fgColor,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace
        )
    }
}

@Composable
fun MethodBadge(
    method: String,
    modifier: Modifier = Modifier
) {
    val isPost = method.equals("POST", ignoreCase = true)
    val accent = if (isPost) AmberAccent else SkyInfo

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(accent.copy(alpha = 0.14f))
            .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(6.dp))
            .padding(horizontal = 7.dp, vertical = 2.dp)
    ) {
        Text(
            text = method.uppercase(),
            color = accent,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace
        )
    }
}

@Composable
fun SslBadge(
    sslDaysRemaining: Int?,
    modifier: Modifier = Modifier
) {
    if (sslDaysRemaining == null) return

    val (label, fgColor, bgColor, icon) = when {
        sslDaysRemaining <= 0 -> Quadruple("SSL EXP", CoralDown, CoralDownSoft, Icons.Default.Warning)
        sslDaysRemaining <= 14 -> Quadruple("SSL ${sslDaysRemaining}d", AmberAccent, AmberAccentSoft, Icons.Default.Warning)
        else -> Quadruple("SSL ${sslDaysRemaining}d", EmeraldUp, EmeraldUpSoft, Icons.Default.Lock)
    }

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(bgColor)
            .border(1.dp, fgColor.copy(alpha = 0.35f), RoundedCornerShape(6.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = fgColor,
            modifier = Modifier.size(11.dp)
        )
        Text(
            text = label,
            color = fgColor,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace
        )
    }
}

private data class Quadruple<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

fun latencyColor(latencyMs: Int?): Color {
    return when {
        latencyMs == null || latencyMs <= 0 -> TextMuted
        latencyMs < 350 -> EmeraldUp
        latencyMs < 900 -> AmberAccent
        else -> CoralDown
    }
}

fun formatTimestampShort(isoTimestamp: String?): String {
    if (isoTimestamp.isNullOrBlank()) return "-"
    return try {
        val instant = Instant.parse(isoTimestamp)
        val formatter = DateTimeFormatter.ofPattern("dd MMM HH:mm:ss")
            .withZone(ZoneId.systemDefault())
        formatter.format(instant)
    } catch (_: Exception) {
        isoTimestamp.replace("T", " ").take(19)
    }
}
