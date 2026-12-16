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
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.NetworkEventEntity
import com.example.data.local.SignalReadingEntity
import com.example.data.local.SpeedTestEntity
import com.example.domain.model.AlertPreferences
import com.example.domain.model.HistoryRange
import com.example.domain.model.SignalQuality
import com.example.ui.components.AsiacellCard
import com.example.ui.components.MetricCellTile
import com.example.ui.theme.AsiacellCrimson
import com.example.ui.theme.DownloadCyan
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianSurfaceElevated
import com.example.ui.theme.SignalExcellent
import com.example.ui.theme.SignalFair
import com.example.ui.theme.SignalGood
import com.example.ui.theme.SignalPoor
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun HistoryAlertsScreen(
    selectedRange: HistoryRange,
    readings: List<SignalReadingEntity>,
    events: List<NetworkEventEntity>,
    speedTests: List<SpeedTestEntity>,
    alertPreferences: AlertPreferences,
    onSelectRange: (HistoryRange) -> Unit,
    onToggleWeakSignalAlert: (Boolean) -> Unit,
    onToggleImprovedSignalAlert: (Boolean) -> Unit,
    onToggleConnectivityAlert: (Boolean) -> Unit,
    onExportReport: () -> Unit,
    onClearAllHistory: () -> Unit,
) {
    var showClearDialog by remember { mutableStateOf(false) }

    val validDbms = readings.mapNotNull { it.dbm }
    val avgDbm = if (validDbms.isNotEmpty()) validDbms.average().roundToInt() else null
    val bestDbm = validDbms.maxOrNull()
    val worstDbm = validDbms.minOrNull()
    val outageCount = events.count { it.eventType == "INTERNET_LOST" || it.eventType == "WEAK_SIGNAL" }
    val avgDownload = if (speedTests.isNotEmpty()) speedTests.map { it.downloadMbps }.average() else null

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("history_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Notification toggles card
        item {
            AsiacellCard {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.NotificationsActive,
                        contentDescription = "التنبيهات",
                        tint = AsiacellCrimson,
                        modifier = Modifier.size(24.dp),
                    )
                    Text(
                        text = "إعدادات التنبيهات الذكية",
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary,
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))

                AlertToggleRow(
                    title = "تنبيه ضعف الإشارة",
                    subtitle = "إشعار عند هبوط الإشارة دون -110 dBm",
                    checked = alertPreferences.weakSignalAlert,
                    onCheckedChange = onToggleWeakSignalAlert,
                )
                AlertToggleRow(
                    title = "تنبيه تحسن الإشارة",
                    subtitle = "إشعار عند تحسن جودة الاستقبال بشكل ملحوظ",
                    checked = alertPreferences.improvedSignalAlert,
                    onCheckedChange = onToggleImprovedSignalAlert,
                )
                AlertToggleRow(
                    title = "تنبيه انقطاع وعودة الإنترنت",
                    subtitle = "إشعار فوري عند فقدان أو استعادة الاتصال",
                    checked = alertPreferences.connectivityAlert,
                    onCheckedChange = onToggleConnectivityAlert,
                )
            }
        }

        // Daily / Weekly Range Selector & Actions
        item {
            AsiacellCard {
                Text(
                    text = "سجل الشبكة والمقارنة",
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary,
                )
                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    HistoryRange.entries.forEach { range ->
                        FilterChip(
                            selected = selectedRange == range,
                            onClick = { onSelectRange(range) },
                            label = { Text(range.arabicLabel) },
                            modifier = Modifier.height(48.dp),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    MetricCellTile(
                        title = "متوسط الإشارة",
                        value = avgDbm?.let { "$it dBm" } ?: "غير متاح",
                        subtitle = if (bestDbm != null && worstDbm != null) "أفضل $bestDbm / أضعف $worstDbm" else "لا توجد قراءات",
                        valueColor = avgDbm?.let { SignalQuality.classify(it).color } ?: TextMuted,
                        modifier = Modifier.weight(1f),
                    )
                    MetricCellTile(
                        title = "حالات الضعف/الانقطاع",
                        value = "$outageCount",
                        subtitle = avgDownload?.let {
                            String.format(Locale.US, "متوسط تنزيل %.1f Mbps", it)
                        } ?: "لا توجد اختبارات سرعة",
                        valueColor = if (outageCount == 0) SignalExcellent else SignalFair,
                        modifier = Modifier.weight(1f),
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = onExportReport,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("export_report_button"),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("تصدير التقرير")
                    }

                    OutlinedButton(
                        onClick = { showClearDialog = true },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("clear_history_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = SignalPoor),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteSweep,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("مسح السجل")
                    }
                }
            }
        }

        // Network Events Timeline (weakness / outages / improvements)
        item {
            Text(
                text = "أحداث الشبكة والانقطاعات (${events.size})",
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
            )
        }

        if (events.isEmpty()) {
            item {
                AsiacellCard {
                    Text(
                        text = "لم تُسجّل أحداث انقطاع أو ضعف في هذه الفترة.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                    )
                }
            }
        } else {
            items(events.take(25)) { event ->
                val fmt = SimpleDateFormat("dd/MM HH:mm:ss", Locale.US)
                val badgeColor = when (event.eventType) {
                    "INTERNET_LOST", "WEAK_SIGNAL" -> SignalPoor
                    "INTERNET_RESTORED", "SIGNAL_IMPROVED" -> SignalExcellent
                    else -> SignalGood
                }
                Surface(
                    color = ObsidianSurfaceElevated,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.4f)),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = event.title,
                                style = MaterialTheme.typography.labelLarge,
                                color = badgeColor,
                            )
                            Text(
                                text = event.details,
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary,
                            )
                            Text(
                                text = fmt.format(Date(event.timestamp)),
                                fontFamily = JetBrainsMonoFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = TextMuted,
                            )
                        }
                        if (event.dbm != null) {
                            Text(
                                text = "${event.dbm} dBm",
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary,
                            )
                        }
                    }
                }
            }
        }

        // Recorded Signal Readings Timeline
        item {
            Text(
                text = "سجل قراءات الإشارة (${readings.size})",
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
            )
        }

        if (readings.isEmpty()) {
            item {
                AsiacellCard {
                    Text(
                        text = "لا توجد قراءات مسجلة خلال الفترة المختارة.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                    )
                }
            }
        } else {
            items(readings.take(30)) { reading ->
                val fmt = SimpleDateFormat("dd/MM HH:mm", Locale.US)
                val q = SignalQuality.fromCode(reading.qualityCode)
                Surface(
                    color = ObsidianSurfaceElevated,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, ObsidianBorder),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text(
                                text = "${reading.networkTypeLabel} • ${reading.operatorName}",
                                style = MaterialTheme.typography.labelLarge,
                                color = TextPrimary,
                            )
                            Text(
                                text = "${fmt.format(Date(reading.timestamp))} • ${if (reading.internetConnected) "إنترنت متصل" else "بدون إنترنت"}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (reading.internetConnected) DownloadCyan else SignalPoor,
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = reading.dbm?.let { "$it dBm" } ?: "غير متاح",
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold,
                                color = q.color,
                            )
                            Text(
                                text = q.arabicLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = q.color,
                            )
                        }
                    }
                }
            }
        }
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text("مسح سجل الشبكة؟") },
            text = { Text("سيتم حذف جميع قراءات الإشارة ونتائج اختبارات السرعة وأحداث الشبكة المحفوظة محلياً.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearDialog = false
                        onClearAllHistory()
                    },
                ) {
                    Text("مسح نهائي", color = SignalPoor)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) {
                    Text("إلغاء")
                }
            },
        )
    }
}

@Composable
private fun AlertToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = TextPrimary,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
        )
    }
}
