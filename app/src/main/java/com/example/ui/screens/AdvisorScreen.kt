package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.rounded.AddLocationAlt
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import com.example.data.local.SavedSpotEntity
import com.example.domain.model.CellTowerSnapshot
import com.example.domain.model.LocationSurveyState
import com.example.domain.model.SignalQuality
import com.example.ui.components.AsiacellCard
import com.example.ui.components.MetricCellTile
import com.example.ui.components.TrendSparkline
import com.example.ui.theme.AsiacellCrimson
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianSurfaceElevated
import com.example.ui.theme.ObsidianSurfaceHighest
import com.example.ui.theme.SignalExcellent
import com.example.ui.theme.SignalFair
import com.example.ui.theme.SignalGood
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdvisorScreen(
    snapshot: CellTowerSnapshot,
    surveyState: LocationSurveyState,
    savedSpots: List<SavedSpotEntity>,
    onToggleSurvey: () -> Unit,
    onResetSurvey: () -> Unit,
    onSaveSpot: (String) -> Unit,
    onDeleteSpot: (Long) -> Unit,
) {
    var spotLabel by remember { mutableStateOf("قرب النافذة") }
    val presetLabels = listOf("قرب النافذة", "الصالة", "غرفة النوم", "المكتب", "السطح / الشرفة")

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            AsiacellCard {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Explore,
                        contentDescription = "مستشار المكان",
                        tint = SignalGood,
                        modifier = Modifier.size(28.dp),
                    )
                    Column {
                        Text(
                            text = "مستشار أفضل مكان للإشارة",
                            style = MaterialTheme.typography.titleLarge,
                            color = TextPrimary,
                        )
                        Text(
                            text = "تحرك داخل المنزل أو المكتب لمراقبة تغيّر dBm وتسجيل أقوى نقطة استقبال.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = onToggleSurvey,
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("advisor_toggle_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (surveyState.isActive) ObsidianSurfaceHighest else AsiacellCrimson,
                        ),
                    ) {
                        Icon(
                            imageVector = if (surveyState.isActive) Icons.Rounded.Stop else Icons.Rounded.MyLocation,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (surveyState.isActive) "إيقاف المراقبة" else "بدء المسح أثناء الحركة",
                            fontWeight = FontWeight.Bold,
                        )
                    }

                    OutlinedButton(
                        onClick = onResetSurvey,
                        modifier = Modifier
                            .height(50.dp)
                            .testTag("advisor_reset_button"),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.RestartAlt,
                            contentDescription = "تصفير",
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    val liveDbm = surveyState.currentDbm ?: snapshot.dbm
                    MetricCellTile(
                        title = "القراءة الحالية",
                        value = liveDbm?.let { "$it dBm" } ?: "غير متاح",
                        subtitle = snapshot.quality.arabicLabel,
                        valueColor = if (liveDbm != null) snapshot.quality.color else TextMuted,
                        modifier = Modifier.weight(1f),
                    )
                    MetricCellTile(
                        title = "أفضل قراءة مسجلة",
                        value = surveyState.peakDbm?.let { "$it dBm" } ?: "غير مسجل",
                        subtitle = if (surveyState.peakDbm != null) surveyState.peakQuality.arabicLabel else "ابدأ المسح",
                        valueColor = if (surveyState.peakDbm != null) SignalExcellent else TextMuted,
                        modifier = Modifier.weight(1f),
                    )
                }

                if (surveyState.startDbm != null && surveyState.peakDbm != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    val gain = surveyState.peakDbm - surveyState.startDbm
                    Text(
                        text = "التحسن من نقطة البداية: ${if (gain >= 0) "+$gain" else "$gain"} dBm (${surveyState.readingsCount} قراءة)",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (gain > 0) SignalExcellent else TextSecondary,
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))
                TrendSparkline(
                    valuesDbm = surveyState.recentTrendDbm,
                    accentColor = SignalGood,
                )
            }
        }

        // Save current spot for comparison
        item {
            AsiacellCard {
                Text(
                    text = "حفظ ومقارنة نقاط المنزل",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                )
                Spacer(modifier = Modifier.height(8.dp))

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    presetLabels.forEach { preset ->
                        FilterChip(
                            selected = spotLabel == preset,
                            onClick = { spotLabel = preset },
                            label = { Text(preset) },
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                OutlinedTextField(
                    value = spotLabel,
                    onValueChange = { spotLabel = it },
                    label = { Text("اسم المكان") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                Spacer(modifier = Modifier.height(10.dp))

                Button(
                    onClick = { onSaveSpot(spotLabel) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("save_spot_button"),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AddLocationAlt,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("حفظ قراءة هذا المكان (${snapshot.dbm?.let { "$it dBm" } ?: "غير متاح"})")
                }
            }
        }

        // Saved spots comparison list (sorted strongest to weakest)
        if (savedSpots.isNotEmpty()) {
            item {
                Text(
                    text = "مقارنة الأماكن المسجلة (من الأقوى للأضعف)",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                )
            }
            items(savedSpots, key = { it.id }) { spot ->
                val q = SignalQuality.fromCode(spot.qualityCode)
                val isBest = savedSpots.firstOrNull()?.id == spot.id
                Surface(
                    color = ObsidianSurfaceElevated,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, if (isBest) SignalExcellent.copy(alpha = 0.6f) else ObsidianBorder),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isBest) "★ ${spot.label} (الأقوى)" else spot.label,
                                style = MaterialTheme.typography.titleMedium,
                                color = if (isBest) SignalExcellent else TextPrimary,
                            )
                            Text(
                                text = "${spot.networkType} • ${q.arabicLabel} • Cell: ${spot.cellId ?: "غير متاح"}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary,
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = spot.dbm?.let { "$it dBm" } ?: "غير متاح",
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold,
                                color = q.color,
                            )
                            IconButton(onClick = { onDeleteSpot(spot.id) }) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "حذف المكان",
                                    tint = TextSecondary,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }
            }
        }

        // Practical indoor reception tips
        item {
            AsiacellCard(accentBorder = SignalFair.copy(alpha = 0.4f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lightbulb,
                        contentDescription = null,
                        tint = SignalFair,
                        modifier = Modifier.size(22.dp),
                    )
                    Text(
                        text = "نصائح عملية لتحسين الاستقبال داخل المنزل",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                val tips = listOf(
                    "1. النوافذ المواجهة للشارع تقلل توهين الجدران الخرسانية بمقدار 10 إلى 20 dB.",
                    "2. الطوابق المرتفعة غالباً ما تحصل على خط رؤية أوضح نحو برج آسياسيل وأقل تشويشاً.",
                    "3. ابتعد عن الزوايا المغلقة والمصاعد والأجهزة المعدنية الكبيرة التي تحجب موجات 1800/2600/3500 MHz.",
                    "4. إذا كان هاتفك يبدّل باستمرار بين 5G ضعيف و4G مستقر، فاختر وضع 4G/LTE في النقاط الداخلية لتحسين ثبات المكالمات والإنترنت.",
                )
                tips.forEach { tip ->
                    Text(
                        text = tip,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                        modifier = Modifier.padding(vertical = 3.dp),
                    )
                }
            }
        }
    }
}
