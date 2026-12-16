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
import androidx.compose.material.icons.rounded.CellTower
import androidx.compose.material.icons.rounded.CompareArrows
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.SignalReadingEntity
import com.example.domain.model.CellTowerSnapshot
import com.example.domain.model.SignalQuality
import com.example.ui.components.AsiacellCard
import com.example.ui.components.MetricCellTile
import com.example.ui.theme.AsiacellCrimson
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

@Composable
fun TowerAnalysisScreen(
    snapshot: CellTowerSnapshot,
    recentReadings: List<SignalReadingEntity>,
    onRefreshAndSave: () -> Unit,
    onRequestPermissions: () -> Unit,
) {
    val previousReading = recentReadings.firstOrNull()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Header + Refresh/Save snapshot
        item {
            AsiacellCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CellTower,
                            contentDescription = "برج الاتصال",
                            tint = snapshot.quality.color,
                            modifier = Modifier.size(28.dp),
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "تحليل الأبراج وإشارة الخلية",
                                style = MaterialTheme.typography.titleLarge,
                                color = TextPrimary,
                            )
                            Text(
                                text = "${snapshot.networkTypeLabel} • جودة ${snapshot.quality.arabicLabel}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = snapshot.quality.color,
                            )
                        }
                    }

                    IconButton(
                        onClick = onRefreshAndSave,
                        modifier = Modifier.testTag("tower_refresh_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "تحديث وحفظ القراءة",
                            tint = TextPrimary,
                        )
                    }
                }

                if (!snapshot.hasLocationPermission) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = onRequestPermissions,
                        colors = ButtonDefaults.buttonColors(containerColor = AsiacellCrimson),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Text("منح صلاحية الموقع لقراءة Cell ID وRSRP")
                    }
                }
            }
        }

        // Comparison with previous saved reading
        if (previousReading != null) {
            item {
                AsiacellCard(accentBorder = SignalGood.copy(alpha = 0.4f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CompareArrows,
                            contentDescription = null,
                            tint = SignalGood,
                            modifier = Modifier.size(22.dp),
                        )
                        Text(
                            text = "مقارنة مع آخر قراءة محفوظة",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    val dbmDiff = if (snapshot.dbm != null && previousReading.dbm != null) {
                        snapshot.dbm - previousReading.dbm
                    } else null

                    val diffLabel = when {
                        dbmDiff == null -> "غير متاح للمقارنة"
                        dbmDiff > 0 -> "+$dbmDiff dBm (تحسن)"
                        dbmDiff < 0 -> "$dbmDiff dBm (انخفاض)"
                        else -> "0 dBm (ثابت)"
                    }
                    val diffColor = when {
                        dbmDiff == null -> TextMuted
                        dbmDiff > 0 -> SignalExcellent
                        dbmDiff < 0 -> SignalPoor
                        else -> SignalGood
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        MetricCellTile(
                            title = "الفارق في dBm",
                            value = diffLabel,
                            subtitle = "السابق: ${previousReading.dbm ?: "غير متاح"} dBm",
                            valueColor = diffColor,
                            modifier = Modifier.weight(1f),
                        )
                        MetricCellTile(
                            title = "تغيّر البرج",
                            value = when {
                                snapshot.cellId == null || previousReading.cellId == null -> "غير متاح"
                                snapshot.cellId == previousReading.cellId -> "نفس الخلية"
                                else -> "تم التحويل"
                            },
                            subtitle = "السابق: ${previousReading.cellId ?: "غير متاح"}",
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        // Core RF Signal Parameters
        item {
            Text(
                text = "قياسات الإشارة الفيزيائية (Telephony API)",
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                MetricCellTile(
                    title = "RSRP",
                    value = snapshot.rsrp?.let { "$it dBm" } ?: "غير متاح",
                    subtitle = "قدرة الإشارة المرجعية",
                    valueColor = if (snapshot.rsrp != null) snapshot.quality.color else TextMuted,
                    modifier = Modifier.weight(1f),
                )
                MetricCellTile(
                    title = "RSRQ",
                    value = snapshot.rsrq?.let { "$it dB" } ?: "غير متاح",
                    subtitle = "جودة الإشارة المستقبلة",
                    valueColor = when {
                        snapshot.rsrq == null -> TextMuted
                        snapshot.rsrq >= -10 -> SignalExcellent
                        snapshot.rsrq >= -15 -> SignalFair
                        else -> SignalPoor
                    },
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
                    title = "SINR / SNR",
                    value = snapshot.sinr?.let { "$it dB" } ?: "غير متاح",
                    subtitle = "نقاء الإشارة من الضوضاء",
                    valueColor = when {
                        snapshot.sinr == null -> TextMuted
                        snapshot.sinr >= 13 -> SignalExcellent
                        snapshot.sinr >= 5 -> SignalGood
                        else -> SignalPoor
                    },
                    modifier = Modifier.weight(1f),
                )
                MetricCellTile(
                    title = "RSSI",
                    value = snapshot.rssi?.let { "$it dBm" } ?: "غير متاح",
                    subtitle = "إجمالي طاقة التردد المستلم",
                    valueColor = if (snapshot.rssi != null) TextPrimary else TextMuted,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // Tower Identity Parameters
        item {
            Text(
                text = "هوية برج الاتصال (Cell Identity)",
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                MetricCellTile(
                    title = "Cell ID (CI / NCI)",
                    value = snapshot.cellId?.toString() ?: "غير متاح",
                    subtitle = "معرف الخلية المسجلة",
                    modifier = Modifier.weight(1f),
                )
                MetricCellTile(
                    title = "PCI / PSC",
                    value = snapshot.pci?.toString() ?: "غير متاح",
                    subtitle = "المعرف الفيزيائي للقطاع",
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
                    title = "EARFCN / NR-ARFCN",
                    value = snapshot.earfcn?.toString() ?: "غير متاح",
                    subtitle = snapshot.bandLabel ?: "النطاق الترددي غير متاح",
                    modifier = Modifier.weight(1f),
                )
                MetricCellTile(
                    title = "TAC / LAC",
                    value = snapshot.tacOrLac?.toString() ?: "غير متاح",
                    subtitle = "رمز منطقة التتبع",
                    modifier = Modifier.weight(1f),
                )
            }
        }

        if (snapshot.cqi != null || snapshot.timingAdvance != null) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    MetricCellTile(
                        title = "CQI",
                        value = snapshot.cqi?.toString() ?: "غير متاح",
                        subtitle = "مؤشر جودة القناة (0-15)",
                        modifier = Modifier.weight(1f),
                    )
                    MetricCellTile(
                        title = "Timing Advance",
                        value = snapshot.timingAdvance?.toString() ?: "غير متاح",
                        subtitle = "تقدير تزامن المسافة للبرج",
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        // Neighboring cells if provided by modem
        if (snapshot.neighboringCells.isNotEmpty()) {
            item {
                Text(
                    text = "خلايا مجاورة مرصودة (${snapshot.neighboringCells.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                )
            }
            items(snapshot.neighboringCells) { neighbor ->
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
                                text = "${neighbor.generation.shortLabel} • PCI: ${neighbor.pciOrPsc ?: "غير متاح"}",
                                style = MaterialTheme.typography.labelLarge,
                                color = TextPrimary,
                            )
                            Text(
                                text = "ARFCN: ${neighbor.earfcn ?: "غير متاح"}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary,
                            )
                        }
                        Text(
                            text = neighbor.rsrp?.let { "$it dBm" }
                                ?: neighbor.dbm?.let { "$it dBm" }
                                ?: "غير متاح",
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            color = SignalQuality.classify(neighbor.dbm, neighbor.rsrp).color,
                        )
                    }
                }
            }
        }

        // Recent saved snapshots list
        item {
            Text(
                text = "آخر القراءات المسجلة (${recentReadings.size})",
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
            )
        }

        if (recentReadings.isEmpty()) {
            item {
                AsiacellCard {
                    Text(
                        text = "لم يتم حفظ قراءات سابقة بعد. اضغط على أيقونة التحديث بالأعلى لتسجيل قراءة فورية.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                    )
                }
            }
        } else {
            items(recentReadings.take(8)) { item ->
                val timeFmt = SimpleDateFormat("HH:mm:ss • dd/MM", Locale.US)
                val q = SignalQuality.fromCode(item.qualityCode)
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
                                text = "${item.networkTypeLabel} • ${q.arabicLabel}",
                                style = MaterialTheme.typography.labelLarge,
                                color = q.color,
                            )
                            Text(
                                text = "${timeFmt.format(Date(item.timestamp))} • Cell: ${item.cellId ?: "غير متاح"}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary,
                            )
                        }
                        Text(
                            text = item.dbm?.let { "$it dBm" } ?: "غير متاح",
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary,
                        )
                    }
                }
            }
        }
    }
}
