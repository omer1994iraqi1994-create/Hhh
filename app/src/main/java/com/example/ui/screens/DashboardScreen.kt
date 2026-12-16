package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.CellTower
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.SimCard
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.domain.model.CellTowerSnapshot
import com.example.domain.model.NetworkGeneration
import com.example.domain.model.OptimizationReport
import com.example.domain.model.SignalQuality
import com.example.ui.components.AsiacellCard
import com.example.ui.components.CircularSignalGauge
import com.example.ui.components.MetricCellTile
import com.example.ui.theme.AsiacellCrimson
import com.example.ui.theme.AsiacellCrimsonBright
import com.example.ui.theme.AsiacellCrimsonContainer
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianSurfaceElevated
import com.example.ui.theme.ObsidianSurfaceHighest
import com.example.ui.theme.SignalExcellent
import com.example.ui.theme.SignalFair
import com.example.ui.theme.SignalGood
import com.example.ui.theme.SignalPoor
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    snapshot: CellTowerSnapshot,
    isOptimizing: Boolean,
    optimizationReport: OptimizationReport?,
    onRefreshNow: () -> Unit,
    onOptimizeNow: () -> Unit,
    onDismissReport: () -> Unit,
    onRequestPermissions: () -> Unit,
    onOpenNetworkSettings: () -> Unit,
    onOpenMobileOperatorSettings: () -> Unit,
    onNavigateToSpeedTest: () -> Unit,
    onNavigateToTowerAnalysis: () -> Unit,
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("dashboard_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // 1. Carrier Status Hero Banner
        item {
            CarrierHeaderCard(
                snapshot = snapshot,
                onRefreshNow = onRefreshNow,
            )
        }

        // 2. Permission Guidance Banner (if Location or Phone State missing)
        if (!snapshot.hasLocationPermission || !snapshot.hasPhonePermission) {
            item {
                PermissionNoticeCard(
                    hasLocation = snapshot.hasLocationPermission,
                    hasPhone = snapshot.hasPhonePermission,
                    onRequestPermissions = onRequestPermissions,
                )
            }
        }

        // 3. Main Circular Signal Gauge + Network Generation Selector Indicators (2G / 3G / 4G / 5G)
        item {
            AsiacellCard {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    CircularSignalGauge(
                        dbm = snapshot.dbm,
                        quality = snapshot.quality,
                        networkTypeLabel = snapshot.networkTypeLabel,
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    NetworkGenerationStrip(activeGeneration = snapshot.networkGeneration)

                    if (!snapshot.unavailableReason.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Surface(
                            color = ObsidianSurfaceElevated,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, ObsidianBorder),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Info,
                                    contentDescription = "معلومة",
                                    tint = SignalFair,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = snapshot.unavailableReason,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary,
                                )
                            }
                        }
                    }
                }
            }
        }

        // 4. Primary Smart Optimization Button («تحسين الاتصال الآن»)
        item {
            Button(
                onClick = onOptimizeNow,
                enabled = !isOptimizing,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(58.dp)
                    .testTag("optimize_button"),
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = AsiacellCrimson,
                    contentColor = TextPrimary,
                ),
            ) {
                if (isOptimizing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        strokeWidth = 2.5.dp,
                        color = TextPrimary,
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "جاري تحديث الإشارة وفحص البرج والإنترنت...",
                        style = MaterialTheme.typography.titleMedium,
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.AutoFixHigh,
                        contentDescription = null,
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "تحسين الاتصال الآن",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }

        // 5. Real-time Telemetry Quick Grid
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                MetricCellTile(
                    title = "حالة الإنترنت",
                    value = if (snapshot.internetConnected && snapshot.internetValidated) "متصل" else if (snapshot.internetConnected) "مقيد" else "منقطع",
                    subtitle = snapshot.transportLabel,
                    valueColor = if (snapshot.internetConnected && snapshot.internetValidated) SignalExcellent else SignalPoor,
                    modifier = Modifier.weight(1f),
                )
                MetricCellTile(
                    title = "مؤشر RSRP",
                    value = snapshot.rsrp?.let { "$it dBm" } ?: "غير متاح",
                    subtitle = snapshot.bandLabel ?: "التردد غير متاح",
                    valueColor = if (snapshot.rsrp != null) snapshot.quality.color else TextMuted,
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
                    title = "جودة SINR",
                    value = snapshot.sinr?.let { "$it dB" } ?: "غير متاح",
                    subtitle = "نسبة الإشارة للتشويش",
                    valueColor = if (snapshot.sinr != null) SignalGood else TextMuted,
                    modifier = Modifier.weight(1f),
                )
                MetricCellTile(
                    title = "معرف الخلية Cell ID",
                    value = snapshot.cellId?.toString() ?: "غير متاح",
                    subtitle = snapshot.pci?.let { "PCI: $it" } ?: "PCI غير متاح",
                    valueColor = if (snapshot.cellId != null) TextPrimary else TextMuted,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // 6. Quick Functional Actions (Official Android Settings + Shortcuts)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                FilledTonalButton(
                    onClick = onNavigateToSpeedTest,
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("quick_speed_test_button"),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Speed,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("اختبار السرعة")
                }

                FilledTonalButton(
                    onClick = onNavigateToTowerAnalysis,
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("quick_tower_button"),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CellTower,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("تحليل البرج")
                }
            }
        }

        item {
            OutlinedButton(
                onClick = onOpenNetworkSettings,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("open_network_settings_button"),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, ObsidianBorder),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("فتح إعدادات الشبكة الرسمية في Android")
            }
        }

        item {
            Spacer(modifier = Modifier.height(6.dp))
        }
    }

    // Smart Optimization Result Modal Sheet
    if (optimizationReport != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = onDismissReport,
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = TextPrimary,
        ) {
            OptimizationReportSheetContent(
                report = optimizationReport,
                onOpenNetworkSettings = onOpenNetworkSettings,
                onOpenMobileOperatorSettings = onOpenMobileOperatorSettings,
                onClose = onDismissReport,
            )
        }
    }
}

@Composable
private fun CarrierHeaderCard(
    snapshot: CellTowerSnapshot,
    onRefreshNow: () -> Unit,
) {
    val carrierTitle = when {
        snapshot.isAsiacell -> "شبكة آسياسيل العراقية (Asiacell)"
        !snapshot.hasSim -> "لا توجد شريحة SIM نشطة"
        !snapshot.operatorName.isNullOrBlank() -> snapshot.operatorName
        else -> "شركة الاتصالات غير معروفة"
    }
    val carrierSubtitle = buildString {
        if (snapshot.isAsiacell) {
            append("مشغل معتمد • MCC/MNC: ${snapshot.mccMnc ?: "41805"}")
        } else if (snapshot.hasSim) {
            append("MCC/MNC: ${snapshot.mccMnc ?: "غير متاح"} • يرجى إدخال شريحة آسياسيل للتحليل المخصص")
        } else {
            append("أدخل شريحة آسياسيل لقراءة بيانات برج الشبكة")
        }
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(
            1.dp,
            if (snapshot.isAsiacell) AsiacellCrimsonBright.copy(alpha = 0.6f) else ObsidianBorder,
        ),
        color = Color.Transparent,
    ) {
        Row(
            modifier = Modifier
                .background(
                    Brush.horizontalGradient(
                        colors = if (snapshot.isAsiacell) {
                            listOf(AsiacellCrimsonContainer, ObsidianSurfaceElevated)
                        } else {
                            listOf(ObsidianSurfaceElevated, ObsidianSurfaceHighest)
                        },
                    ),
                )
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f),
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .background(
                            color = if (snapshot.isAsiacell) AsiacellCrimson else ObsidianSurfaceHighest,
                            shape = CircleShape,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (snapshot.isAsiacell) Icons.Rounded.SignalCellularAlt else Icons.Rounded.SimCard,
                        contentDescription = "شعار الشبكة",
                        tint = TextPrimary,
                        modifier = Modifier.size(24.dp),
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = carrierTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = carrierSubtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                    )
                }
            }

            IconButton(
                onClick = onRefreshNow,
                modifier = Modifier.testTag("refresh_signal_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = "تحديث القراءة الآن",
                    tint = TextPrimary,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
}

@Composable
private fun PermissionNoticeCard(
    hasLocation: Boolean,
    hasPhone: Boolean,
    onRequestPermissions: () -> Unit,
) {
    AsiacellCard(accentBorder = SignalFair.copy(alpha = 0.6f)) {
        Row(
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.LockOpen,
                contentDescription = "صلاحيات مطلوبة",
                tint = SignalFair,
                modifier = Modifier.size(22.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "صلاحيات لازمة لقراءة البرج الحقيقي",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                )
                Spacer(modifier = Modifier.height(4.dp))
                val missingText = buildString {
                    if (!hasLocation) {
                        append("• صلاحية الموقع: يشترط نظام Android وجودها لقراءة قوة الإشارة dBm وCell ID وRSRP من البرج (لا يتم تتبع موقعك أو إرساله لأي جهة).\n")
                    }
                    if (!hasPhone) {
                        append("• صلاحية حالة الهاتف: مطلوبة لمعرفة الجيل الفعلي للشبكة (4G LTE / 5G NR) واسم المشغل.")
                    }
                }
                Text(
                    text = missingText.trim(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                )
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = onRequestPermissions,
                    modifier = Modifier.testTag("grant_permissions_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = SignalFair, contentColor = Color.Black),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text("منح الصلاحيات الآن", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun NetworkGenerationStrip(activeGeneration: NetworkGeneration) {
    val generations = listOf(
        NetworkGeneration.GEN_2G to "2G",
        NetworkGeneration.GEN_3G to "3G",
        NetworkGeneration.GEN_4G to "4G LTE",
        NetworkGeneration.GEN_5G to "5G",
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        generations.forEach { (gen, label) ->
            val isActive = activeGeneration == gen
            Surface(
                modifier = Modifier.weight(1f),
                color = if (isActive) AsiacellCrimsonContainer else ObsidianSurfaceElevated,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(
                    1.dp,
                    if (isActive) AsiacellCrimsonBright else ObsidianBorder,
                ),
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (isActive) TextPrimary else TextMuted,
                    textAlign = TextAlign.Center,
                    fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                    modifier = Modifier.padding(vertical = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun OptimizationReportSheetContent(
    report: OptimizationReport,
    onOpenNetworkSettings: () -> Unit,
    onOpenMobileOperatorSettings: () -> Unit,
    onClose: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 8.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = if (report.internetReachable && report.quality != SignalQuality.POOR) {
                    Icons.Rounded.CheckCircle
                } else {
                    Icons.Rounded.NetworkCheck
                },
                contentDescription = null,
                tint = if (report.internetReachable) SignalExcellent else SignalFair,
                modifier = Modifier.size(28.dp),
            )
            Column {
                Text(
                    text = "نتيجة فحص وتحسين الاتصال",
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary,
                )
                Text(
                    text = report.summary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                )
            }
        }

        // Comparison row
        val deltaText = if (report.previousDbm != null && report.currentDbm != null) {
            val diff = report.currentDbm - report.previousDbm
            when {
                diff > 0 -> "+$diff dBm تحسن"
                diff < 0 -> "$diff dBm تغير"
                else -> "مستقر (${report.currentDbm} dBm)"
            }
        } else {
            report.currentDbm?.let { "$it dBm" } ?: "غير متاح"
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            MetricCellTile(
                title = "القراءة والمقارنة",
                value = deltaText,
                valueColor = report.quality.color,
                modifier = Modifier.weight(1f),
            )
            MetricCellTile(
                title = "زمن استجابة الإنترنت",
                value = report.latencyMs?.let { "$it ms" } ?: "غير متصل",
                valueColor = if (report.internetReachable) SignalExcellent else SignalPoor,
                modifier = Modifier.weight(1f),
            )
        }

        Text(
            text = "التوصيات المخصصة لاتصالك",
            style = MaterialTheme.typography.titleMedium,
            color = TextPrimary,
        )

        report.tips.forEach { tip ->
            Surface(
                color = ObsidianSurfaceElevated,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(
                    1.dp,
                    if (tip.isCritical) SignalFair.copy(alpha = 0.6f) else ObsidianBorder,
                ),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Icon(
                        imageVector = if (tip.isCritical) Icons.Rounded.WarningAmber else Icons.Rounded.Info,
                        contentDescription = null,
                        tint = if (tip.isCritical) SignalFair else SignalGood,
                        modifier = Modifier.size(20.dp),
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = tip.title,
                            style = MaterialTheme.typography.labelLarge,
                            color = TextPrimary,
                        )
                        Text(
                            text = tip.description,
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Button(
                onClick = onOpenNetworkSettings,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp),
                colors = ButtonDefaults.buttonColors(containerColor = AsiacellCrimson),
                shape = RoundedCornerShape(12.dp),
            ) {
                Text("لوحة الإنترنت")
            }
            OutlinedButton(
                onClick = onOpenMobileOperatorSettings,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp),
                shape = RoundedCornerShape(12.dp),
            ) {
                Text("الشبكة والمشغل")
            }
        }

        AnimatedVisibility(visible = true) {
            OutlinedButton(
                onClick = onClose,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(12.dp),
            ) {
                Text("إغلاق")
            }
        }
    }
}
