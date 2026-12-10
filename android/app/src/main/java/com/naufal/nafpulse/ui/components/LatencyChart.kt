package com.naufal.nafpulse.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.naufal.nafpulse.data.model.PingLogDto
import com.naufal.nafpulse.ui.theme.AmberAccent
import com.naufal.nafpulse.ui.theme.CoralDown
import com.naufal.nafpulse.ui.theme.EmeraldUp
import com.naufal.nafpulse.ui.theme.NavyBackground
import com.naufal.nafpulse.ui.theme.SlateBorder
import com.naufal.nafpulse.ui.theme.SlateSurface
import com.naufal.nafpulse.ui.theme.TextMuted
import com.naufal.nafpulse.ui.theme.TextPrimary
import com.naufal.nafpulse.ui.theme.TextSecondary
import kotlin.math.max

/**
 * Custom Canvas Line Chart untuk menampilkan tren response_time_ms
 * dari 30 - 50 pengecekan terakhir.
 */
@Composable
fun LatencyLineChart(
    logs: List<PingLogDto>,
    modifier: Modifier = Modifier
) {
    // Urutkan kronologis dari terlama (kiri) ke terbaru (kanan), ambil maks 50 titik
    val chronologicalLogs = remember(logs) {
        logs.take(50).reversed()
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(SlateSurface)
            .border(1.dp, SlateBorder, RoundedCornerShape(16.dp))
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Tren Latensi (Response Time)",
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = "${chronologicalLogs.size} pengecekan terakhir",
                    style = MaterialTheme.typography.bodyMedium,
                    fontSize = 12.sp
                )
            }

            if (chronologicalLogs.isNotEmpty()) {
                val avgMs = chronologicalLogs.map { it.responseTimeMs }.average().toInt()
                Text(
                    text = "Avg ${avgMs}ms",
                    color = AmberAccent,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        if (chronologicalLogs.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(160.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(NavyBackground.copy(alpha = 0.6f)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Belum ada data log pengecekan",
                    color = TextMuted,
                    fontSize = 13.sp
                )
            }
        } else {
            val latencies = chronologicalLogs.map { it.responseTimeMs }
            val minLatency = latencies.minOrNull() ?: 0
            val maxLatency = max(latencies.maxOrNull() ?: 100, 50)
            val midLatency = (minLatency + maxLatency) / 2

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(185.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(NavyBackground.copy(alpha = 0.65f))
                    .padding(horizontal = 12.dp, vertical = 14.dp)
            ) {
                Canvas(modifier = Modifier.matchParentSize()) {
                    val width = size.width
                    val height = size.height
                    val dashEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f)

                    // 3 Horizontal Grid Lines (Top = Max, Middle = Mid, Bottom = 0/Min)
                    val gridYs = listOf(0f, height * 0.5f, height)
                    gridYs.forEach { y ->
                        drawLine(
                            color = SlateBorder.copy(alpha = 0.6f),
                            start = Offset(0f, y),
                            end = Offset(width, y),
                            strokeWidth = 1.dp.toPx(),
                            pathEffect = dashEffect
                        )
                    }

                    val range = max(maxLatency - minLatency, 20).toFloat()
                    val stepX = if (chronologicalLogs.size > 1) {
                        width / (chronologicalLogs.size - 1).toFloat()
                    } else {
                        width / 2f
                    }

                    val points = chronologicalLogs.mapIndexed { index, item ->
                        val x = if (chronologicalLogs.size > 1) index * stepX else width / 2f
                        val normalized = ((item.responseTimeMs - minLatency).toFloat() / range)
                            .coerceIn(0f, 1f)
                        val y = height - (normalized * (height * 0.88f)) - (height * 0.06f)
                        Offset(x, y)
                    }

                    if (points.size >= 2) {
                        val linePath = Path().apply {
                            moveTo(points.first().x, points.first().y)
                            for (i in 1 until points.size) {
                                lineTo(points[i].x, points[i].y)
                            }
                        }

                        val fillPath = Path().apply {
                            addPath(linePath)
                            lineTo(points.last().x, height)
                            lineTo(points.first().x, height)
                            close()
                        }

                        drawPath(
                            path = fillPath,
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    EmeraldUp.copy(alpha = 0.32f),
                                    EmeraldUp.copy(alpha = 0.02f)
                                ),
                                startY = 0f,
                                endY = height
                            )
                        )

                        drawPath(
                            path = linePath,
                            color = EmeraldUp,
                            style = Stroke(
                                width = 2.5.dp.toPx(),
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round
                            )
                        )
                    }

                    // Titik indikator tiap hasil ping (Hijau = UP, Merah = DOWN)
                    points.forEachIndexed { idx, pt ->
                        val log = chronologicalLogs[idx]
                        val dotColor = if (log.isUp) EmeraldUp else CoralDown
                        val radius = if (log.isUp) 3.2.dp.toPx() else 4.8.dp.toPx()

                        if (!log.isUp) {
                            drawCircle(
                                color = CoralDown.copy(alpha = 0.28f),
                                radius = 8.dp.toPx(),
                                center = pt
                            )
                        }

                        drawCircle(
                            color = dotColor,
                            radius = radius,
                            center = pt
                        )
                    }
                }

                // Label Y-Axis (Max / Mid / Min) di sisi kiri dalam chart
                Column(
                    modifier = Modifier.matchParentSize(),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    ChartAxisLabel("${maxLatency}ms")
                    ChartAxisLabel("${midLatency}ms")
                    ChartAxisLabel("${minLatency}ms")
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                MetricMiniLabel(title = "MIN", value = "${minLatency} ms", color = EmeraldUp)
                MetricMiniLabel(
                    title = "AVG",
                    value = "${latencies.average().toInt()} ms",
                    color = AmberAccent
                )
                MetricMiniLabel(title = "MAX", value = "${maxLatency} ms", color = TextPrimary)
                val failCount = chronologicalLogs.count { !it.isUp }
                MetricMiniLabel(
                    title = "FAILS",
                    value = "$failCount/${chronologicalLogs.size}",
                    color = if (failCount > 0) CoralDown else EmeraldUp
                )
            }
        }
    }
}

@Composable
private fun ChartAxisLabel(text: String) {
    Text(
        text = text,
        color = TextMuted,
        fontSize = 10.sp,
        fontFamily = FontFamily.Monospace,
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(NavyBackground.copy(alpha = 0.75f))
            .padding(horizontal = 4.dp, vertical = 1.dp)
    )
}

@Composable
private fun MetricMiniLabel(title: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = title,
            color = TextSecondary,
            fontSize = 10.sp,
            fontFamily = FontFamily.Monospace
        )
        Text(
            text = value,
            color = color,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace
        )
    }
}
