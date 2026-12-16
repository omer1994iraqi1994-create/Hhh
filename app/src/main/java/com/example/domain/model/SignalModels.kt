package com.example.domain.model

import androidx.compose.ui.graphics.Color
import com.example.ui.theme.SignalExcellent
import com.example.ui.theme.SignalFair
import com.example.ui.theme.SignalGood
import com.example.ui.theme.SignalPoor
import com.example.ui.theme.SignalUnavailable

enum class NetworkGeneration(val shortLabel: String, val arabicLabel: String) {
    GEN_5G("5G NR", "الجيل الخامس 5G"),
    GEN_4G("4G LTE", "الجيل الرابع 4G LTE"),
    GEN_3G("3G UMTS", "الجيل الثالث 3G"),
    GEN_2G("2G GSM", "الجيل الثاني 2G"),
    UNKNOWN("غير محدد", "غير محدد"),
}

enum class SignalQuality(
    val code: String,
    val arabicLabel: String,
    val color: Color,
    val scorePercent: Int,
) {
    EXCELLENT("EXCELLENT", "ممتازة", SignalExcellent, 95),
    GOOD("GOOD", "جيدة", SignalGood, 75),
    FAIR("FAIR", "متوسطة", SignalFair, 50),
    POOR("POOR", "ضعيفة", SignalPoor, 22),
    UNAVAILABLE("UNAVAILABLE", "غير متاح", SignalUnavailable, 0);

    companion object {
        fun fromCode(code: String): SignalQuality =
            entries.firstOrNull { it.code == code } ?: UNAVAILABLE

        fun classify(dbm: Int?, rsrp: Int? = null): SignalQuality {
            val primary = rsrp ?: dbm ?: return UNAVAILABLE
            return when {
                primary >= -85 -> EXCELLENT
                primary >= -99 -> GOOD
                primary >= -110 -> FAIR
                else -> POOR
            }
        }
    }
}

data class NeighborCellInfo(
    val generation: NetworkGeneration,
    val pciOrPsc: Int?,
    val earfcn: Int?,
    val dbm: Int?,
    val rsrp: Int?,
)

data class CellTowerSnapshot(
    val timestamp: Long = System.currentTimeMillis(),
    val operatorName: String? = null,
    val simOperatorName: String? = null,
    val mccMnc: String? = null,
    val isAsiacell: Boolean = false,
    val hasSim: Boolean = false,
    val networkGeneration: NetworkGeneration = NetworkGeneration.UNKNOWN,
    val networkTypeLabel: String = "غير متاح",
    val dbm: Int? = null,
    val rsrp: Int? = null,
    val rsrq: Int? = null,
    val sinr: Int? = null,
    val rssi: Int? = null,
    val cqi: Int? = null,
    val timingAdvance: Int? = null,
    val cellId: Long? = null,
    val pci: Int? = null,
    val tacOrLac: Int? = null,
    val earfcn: Int? = null,
    val bandLabel: String? = null,
    val quality: SignalQuality = SignalQuality.UNAVAILABLE,
    val internetConnected: Boolean = false,
    val internetValidated: Boolean = false,
    val transportLabel: String = "غير متصل",
    val isCellularTransport: Boolean = false,
    val isWifiTransport: Boolean = false,
    val hasLocationPermission: Boolean = false,
    val hasPhonePermission: Boolean = false,
    val isRegisteredCellFound: Boolean = false,
    val unavailableReason: String? = null,
    val neighboringCells: List<NeighborCellInfo> = emptyList(),
)

data class OptimizationTip(
    val title: String,
    val description: String,
    val isCritical: Boolean = false,
)

data class OptimizationReport(
    val timestamp: Long,
    val previousDbm: Int?,
    val currentDbm: Int?,
    val quality: SignalQuality,
    val networkLabel: String,
    val internetReachable: Boolean,
    val latencyMs: Long?,
    val cellId: Long?,
    val summary: String,
    val tips: List<OptimizationTip>,
)

enum class SpeedTestPhase(val arabicLabel: String) {
    IDLE("جاهز للاختبار"),
    PING("قياس زمن الاستجابة والارتعاش..."),
    DOWNLOAD("قياس سرعة التنزيل الفعلية..."),
    UPLOAD("قياس سرعة الرفع الفعلية..."),
    COMPLETED("اكتمل القياس الفعلي"),
    FAILED("تعذر إكمال القياس"),
}

data class SpeedSample(
    val elapsedSeconds: Float,
    val mbps: Float,
    val isUpload: Boolean,
)

data class SpeedTestState(
    val phase: SpeedTestPhase = SpeedTestPhase.IDLE,
    val progress: Float = 0f,
    val liveMbps: Double = 0.0,
    val downloadMbps: Double? = null,
    val uploadMbps: Double? = null,
    val pingMs: Long? = null,
    val jitterMs: Long? = null,
    val samples: List<SpeedSample> = emptyList(),
    val errorMessage: String? = null,
    val lastServerHost: String? = null,
)

data class LocationSurveyState(
    val isActive: Boolean = false,
    val startDbm: Int? = null,
    val currentDbm: Int? = null,
    val peakDbm: Int? = null,
    val peakTimestamp: Long? = null,
    val peakCellId: Long? = null,
    val peakQuality: SignalQuality = SignalQuality.UNAVAILABLE,
    val readingsCount: Int = 0,
    val recentTrendDbm: List<Int> = emptyList(),
)

data class AlertPreferences(
    val weakSignalAlert: Boolean = true,
    val improvedSignalAlert: Boolean = true,
    val connectivityAlert: Boolean = true,
    val autoRefreshSeconds: Int = 4,
)

enum class HistoryRange(val arabicLabel: String) {
    DAILY("اليوم (24 ساعة)"),
    WEEKLY("أسبوعي (7 أيام)"),
}
