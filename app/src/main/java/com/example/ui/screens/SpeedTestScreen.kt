package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.SpeedTestEntity
import com.example.domain.model.CellTowerSnapshot
import com.example.domain.model.SpeedTestPhase
import com.example.domain.model.SpeedTestState
import com.example.ui.components.AsiacellCard
import com.example.ui.components.MetricCellTile
import com.example.ui.components.SpeedCurveChart
import com.example.ui.theme.AsiacellCrimson
import com.example.ui.theme.DownloadCyan
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianSurfaceElevated
import com.example.ui.theme.ObsidianSurfaceHighest
import com.example.ui.theme.PingAmber
import com.example.ui.theme.SignalPoor
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.UploadViolet
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SpeedTestScreen(
    speedState: SpeedTestState,
    snapshot: CellTowerSnapshot,
    recentTests: List<SpeedTestEntity>,
    onStartOrStop: () -> Unit,
) {
    val isRunning = speedState.phase == SpeedTestPhase.PING ||
        speedState.phase == SpeedTestPhase.DOWNLOAD ||
        speedState.phase == SpeedTestPhase.UPLOAD

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            AsiacellCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = "اختبار سرعة الإنترنت الفعلي",
                            style = MaterialTheme.typography.titleLarge,
                            color = TextPrimary,
                        )
                        Text(
                            text = "${snapshot.transportLabel} • ${snapshot.networkTypeLabel}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.Speed,
                        contentDescription = "اختبار السرعة",
                        tint = DownloadCyan,
                        modifier = Modifier.size(28.dp),
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Live readout & phase status
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = speedState.phase.arabicLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (speedState.phase == SpeedTestPhase.FAILED) SignalPoor else DownloadCyan,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    val heroMbps = when (speedState.phase) {
                        SpeedTestPhase.DOWNLOAD, SpeedTestPhase.UPLOAD -> speedState.liveMbps
                        SpeedTestPhase.COMPLETED -> speedState.downloadMbps ?: 0.0
                        else -> speedState.downloadMbps ?: 0.0
                    }
                    Text(
                        text = if (speedState.phase == SpeedTestPhase.IDLE && speedState.downloadMbps == null) {
                            "--.-"
                        } else {
                            String.format(Locale.US, "%.2f", heroMbps)
                        },
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 44.sp,
                        color = TextPrimary,
                    )
                    Text(
                        text = "Mbps",
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 14.sp,
                        color = TextSecondary,
                    )
                }

                if (isRunning) {
                    Spacer(modifier = Modifier.height(12.dp))
                    LinearProgressIndicator(
                        progress = { speedState.progress.coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp),
                        color = if (speedState.phase == SpeedTestPhase.UPLOAD) UploadViolet else DownloadCyan,
                        trackColor = ObsidianSurfaceHighest,
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Button(
                    onClick = onStartOrStop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("speed_test_start_button"),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isRunning) ObsidianSurfaceHighest else AsiacellCrimson,
                        contentColor = TextPrimary,
                    ),
                ) {
                    Icon(
                        imageVector = if (isRunning) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isRunning) "إيقاف الاختبار" else "بدء قياس السرعة الحقيقي",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                }

                if (!speedState.errorMessage.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        color = SignalPoor.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, SignalPoor.copy(alpha = 0.5f)),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WarningAmber,
                                contentDescription = null,
                                tint = SignalPoor,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                text = speedState.errorMessage,
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextPrimary,
                            )
                        }
                    }
                }
            }
        }

        // Measured metrics cards
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                MetricCellTile(
                    title = "التنزيل (Download)",
                    value = speedState.downloadMbps?.let { String.format(Locale.US, "%.2f Mbps", it) } ?: "غير مقاس",
                    valueColor = if (speedState.downloadMbps != null) DownloadCyan else TextMuted,
                    modifier = Modifier.weight(1f),
                )
                MetricCellTile(
                    title = "الرفع (Upload)",
                    value = speedState.uploadMbps?.let { String.format(Locale.US, "%.2f Mbps", it) } ?: "غير مقاس",
                    valueColor = if (speedState.uploadMbps != null) UploadViolet else TextMuted,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                MetricCellTile(
                    title = "زمن الاستجابة (Ping)",
                    value = speedState.pingMs?.let { "$it ms" } ?: "غير مقاس",
                    valueColor = if (speedState.pingMs != null) PingAmber else TextMuted,
                    modifier = Modifier.weight(1f),
                )
                MetricCellTile(
                    title = "الارتعاش (Jitter)",
                    value = speedState.jitterMs?.let { "$it ms" } ?: "غير مقاس",
                    valueColor = if (speedState.jitterMs != null) TextPrimary else TextMuted,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // Live throughput chart
        item {
            AsiacellCard {
                Text(
                    text = "الرسم البياني المباشر للسرعة",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                )
                Spacer(modifier = Modifier.height(10.dp))
                SpeedCurveChart(samples = speedState.samples)
            }
        }

        // Saved test history
        item {
            Text(
                text = "سجل اختبارات السرعة المحفوظة (${recentTests.size})",
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
            )
        }

        if (recentTests.isEmpty()) {
            item {
                AsiacellCard {
                    Text(
                        text = "لا توجد اختبارات سرعة محفوظة بعد. ابدأ أول قياس فعلي لتظهر النتائج هنا.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                    )
                }
            }
        } else {
            items(recentTests) { item ->
                val fmt = SimpleDateFormat("dd/MM HH:mm", Locale.US)
                Surface(
                    color = ObsidianSurfaceElevated,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, ObsidianBorder),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "${item.networkType} • ${item.operatorName}",
                                style = MaterialTheme.typography.labelLarge,
                                color = TextPrimary,
                            )
                            Text(
                                text = fmt.format(Date(item.timestamp)),
                                fontFamily = JetBrainsMonoFamily,
                                style = MaterialTheme.typography.labelMedium,
                                color = TextSecondary,
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.ArrowDownward,
                                    contentDescription = "تنزيل",
                                    tint = DownloadCyan,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = String.format(Locale.US, "%.1f Mbps", item.downloadMbps),
                                    fontFamily = JetBrainsMonoFamily,
                                    color = DownloadCyan,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.ArrowUpward,
                                    contentDescription = "رفع",
                                    tint = UploadViolet,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = String.format(Locale.US, "%.1f Mbps", item.uploadMbps),
                                    fontFamily = JetBrainsMonoFamily,
                                    color = UploadViolet,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            Text(
                                text = "Ping ${item.pingMs}ms / Jitter ${item.jitterMs}ms",
                                fontFamily = JetBrainsMonoFamily,
                                style = MaterialTheme.typography.labelMedium,
                                color = PingAmber,
                            )
                        }
                    }
                }
            }
        }
    }
}
