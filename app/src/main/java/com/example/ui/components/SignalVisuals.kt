package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.model.SignalQuality
import com.example.domain.model.SpeedSample
import com.example.ui.theme.AsiacellCrimsonBright
import com.example.ui.theme.DownloadCyan
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceElevated
import com.example.ui.theme.ObsidianSurfaceHighest
import com.example.ui.theme.SignalUnavailable
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.UploadViolet
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

@Composable
fun AsiacellCard(
    modifier: Modifier = Modifier,
    accentBorder: Color? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = ObsidianSurface),
        border = BorderStroke(1.dp, accentBorder ?: ObsidianBorder),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            content = content,
        )
    }
}

@Composable
fun CircularSignalGauge(
    dbm: Int?,
    quality: SignalQuality,
    networkTypeLabel: String,
    modifier: Modifier = Modifier,
) {
    val targetFraction = if (dbm == null) {
        0f
    } else {
        // Map -130 dBm .. -55 dBm -> 0.05 .. 1.0
        ((dbm + 130f) / 75f).coerceIn(0.05f, 1f)
    }

    val animatedFraction by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow,
        ),
        label = "signal_gauge_fraction",
    )

    val activeColor = if (dbm == null) SignalUnavailable else quality.color
    val glowBrush = androidx.compose.runtime.remember(activeColor) {
        Brush.radialGradient(
            colors = listOf(activeColor.copy(alpha = 0.16f), Color.Transparent),
        )
    }
    val arcBrush = androidx.compose.runtime.remember(activeColor) {
        Brush.sweepGradient(
            colors = listOf(
                AsiacellCrimsonBright,
                activeColor,
                activeColor,
            ),
        )
    }

    Box(
        modifier = modifier.size(224.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokeWidth = 18.dp.toPx()
            val pad = strokeWidth / 2f + 8.dp.toPx()
            val arcSize = Size(size.width - pad * 2f, size.height - pad * 2f)
            val topLeft = Offset(pad, pad)
            val startAngle = 135f
            val sweepTotal = 270f

            // Ambient radial glow behind gauge
            drawCircle(
                brush = glowBrush,
                radius = size.minDimension * 0.48f,
                center = center,
            )

            // Background track arc
            drawArc(
                color = ObsidianSurfaceHighest,
                startAngle = startAngle,
                sweepAngle = sweepTotal,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
            )

            // Active animated arc
            if (animatedFraction > 0.01f) {
                val activeSweep = sweepTotal * animatedFraction
                drawArc(
                    brush = arcBrush,
                    startAngle = startAngle,
                    sweepAngle = activeSweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                )

                // Tip indicator dot
                val tipAngleRad = Math.toRadians((startAngle + activeSweep).toDouble())
                val radius = arcSize.width / 2f
                val tipX = center.x + (radius * cos(tipAngleRad)).toFloat()
                val tipY = center.y + (radius * sin(tipAngleRad)).toFloat()
                drawCircle(
                    color = TextPrimary,
                    radius = 5.dp.toPx(),
                    center = Offset(tipX, tipY),
                )
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Surface(
                color = activeColor.copy(alpha = 0.16f),
                shape = RoundedCornerShape(50),
            ) {
                Text(
                    text = networkTypeLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = activeColor,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = dbm?.toString() ?: "غير متاح",
                fontFamily = if (dbm != null) JetBrainsMonoFamily else MaterialTheme.typography.headlineMedium.fontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = if (dbm != null) 42.sp else 24.sp,
                color = TextPrimary,
            )
            if (dbm != null) {
                Text(
                    text = "dBm",
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 14.sp,
                    color = TextSecondary,
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "جودة الإشارة: ${quality.arabicLabel}",
                style = MaterialTheme.typography.labelLarge,
                color = activeColor,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
fun SpeedCurveChart(
    samples: List<SpeedSample>,
    modifier: Modifier = Modifier,
) {
    val downloadSamples = samples.filter { !it.isUpload }
    val uploadSamples = samples.filter { it.isUpload }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(170.dp)
            .background(ObsidianSurfaceElevated, RoundedCornerShape(16.dp))
            .padding(12.dp),
    ) {
        if (samples.isEmpty()) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = "ستظهر هنا منحنيات سرعة التنزيل والرفع الفعلية أثناء القياس",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextMuted,
                    textAlign = TextAlign.Center,
                )
            }
        } else {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val maxVal = max(10f, samples.maxOfOrNull { it.mbps } ?: 10f) * 1.15f

                // Horizontal grid lines
                for (i in 1..3) {
                    val y = size.height * (i / 4f)
                    drawLine(
                        color = ObsidianBorder.copy(alpha = 0.6f),
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1.dp.toPx(),
                    )
                }

                fun drawSeries(series: List<SpeedSample>, color: Color) {
                    if (series.isEmpty()) return
                    val path = Path()
                    val fillPath = Path()
                    val count = max(1, series.size - 1)
                    series.forEachIndexed { idx, sample ->
                        val x = if (series.size == 1) size.width / 2f else (idx.toFloat() / count) * size.width
                        val y = size.height - ((sample.mbps / maxVal) * size.height).coerceIn(0f, size.height)
                        if (idx == 0) {
                            path.moveTo(x, y)
                            fillPath.moveTo(x, size.height)
                            fillPath.lineTo(x, y)
                        } else {
                            path.lineTo(x, y)
                            fillPath.lineTo(x, y)
                        }
                        if (idx == series.lastIndex) {
                            fillPath.lineTo(x, size.height)
                            fillPath.close()
                        }
                    }
                    if (series.size > 1) {
                        drawPath(
                            path = fillPath,
                            brush = Brush.verticalGradient(
                                colors = listOf(color.copy(alpha = 0.25f), Color.Transparent),
                            ),
                        )
                    }
                    drawPath(
                        path = path,
                        color = color,
                        style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round),
                    )
                }

                drawSeries(downloadSamples, DownloadCyan)
                drawSeries(uploadSamples, UploadViolet)
            }

            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                LegendPill("التنزيل", DownloadCyan)
                LegendPill("الرفع", UploadViolet)
            }
        }
    }
}

@Composable
private fun LegendPill(label: String, color: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .background(color, CircleShape),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = TextSecondary,
        )
    }
}

@Composable
fun TrendSparkline(
    valuesDbm: List<Int>,
    accentColor: Color,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(92.dp)
            .background(ObsidianSurfaceElevated, RoundedCornerShape(14.dp))
            .padding(10.dp),
    ) {
        if (valuesDbm.size < 2) {
            Text(
                text = "جاري تجميع نقاط التغير...",
                style = MaterialTheme.typography.bodyMedium,
                color = TextMuted,
                modifier = Modifier.align(Alignment.Center),
            )
        } else {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val minDbm = -130f
                val maxDbm = -50f
                val path = Path()
                val stepX = size.width / (valuesDbm.size - 1).coerceAtLeast(1)
                valuesDbm.forEachIndexed { idx, value ->
                    val x = idx * stepX
                    val norm = ((value - minDbm) / (maxDbm - minDbm)).coerceIn(0f, 1f)
                    val y = size.height - norm * size.height
                    if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                drawPath(
                    path = path,
                    color = accentColor,
                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round),
                )
            }
        }
    }
}

@Composable
fun MetricCellTile(
    title: String,
    value: String,
    subtitle: String? = null,
    valueColor: Color = TextPrimary,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        color = ObsidianSurfaceElevated,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, ObsidianBorder),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = TextSecondary,
            )
            Text(
                text = value,
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                color = valueColor,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextMuted,
                )
            }
        }
    }
}
