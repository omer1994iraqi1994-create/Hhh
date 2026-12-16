package com.example.data.repository

import com.example.data.local.AlertPreferencesDataStore
import com.example.data.local.AppDatabase
import com.example.data.local.NetworkEventEntity
import com.example.data.local.SavedSpotEntity
import com.example.data.local.SignalReadingEntity
import com.example.data.local.SpeedTestEntity
import com.example.data.network.SpeedTestEngine
import com.example.data.network.TelephonyMonitor
import com.example.data.notifications.SignalNotificationManager
import com.example.domain.model.AlertPreferences
import com.example.domain.model.CellTowerSnapshot
import com.example.domain.model.OptimizationReport
import com.example.domain.model.OptimizationTip
import com.example.domain.model.SignalQuality
import com.example.domain.model.SpeedTestState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class SignalRepository(
    private val database: AppDatabase,
    private val telephonyMonitor: TelephonyMonitor,
    private val speedTestEngine: SpeedTestEngine,
    private val alertPreferencesStore: AlertPreferencesDataStore,
    private val notificationManager: SignalNotificationManager,
) {
    private val signalDao = database.signalReadingDao()
    private val speedDao = database.speedTestDao()
    private val eventDao = database.networkEventDao()
    private val spotDao = database.savedSpotDao()

    private var lastAlertTimestamp = 0L
    private var lastKnownConnected: Boolean? = null
    private var lastKnownDbm: Int? = null
    private var lastSavedReadingTimestamp = 0L

    val alertPreferences: Flow<AlertPreferences> = alertPreferencesStore.preferencesFlow

    fun observeTelephonyEvents(): Flow<Unit> = telephonyMonitor.observeTelephonyEvents()

    fun observeReadingsSince(sinceMs: Long): Flow<List<SignalReadingEntity>> =
        signalDao.observeReadingsSince(sinceMs)

    fun observeLatestReadings(limit: Int = 40): Flow<List<SignalReadingEntity>> =
        signalDao.observeLatestReadings(limit)

    fun observeRecentSpeedTests(): Flow<List<SpeedTestEntity>> =
        speedDao.observeRecentTests()

    fun observeSpeedTestsSince(sinceMs: Long): Flow<List<SpeedTestEntity>> =
        speedDao.observeTestsSince(sinceMs)

    fun observeEventsSince(sinceMs: Long): Flow<List<NetworkEventEntity>> =
        eventDao.observeEventsSince(sinceMs)

    fun observeSavedSpots(): Flow<List<SavedSpotEntity>> =
        spotDao.observeAllSpots()

    suspend fun captureAndProcessSnapshot(
        forceCellUpdate: Boolean = false,
        forcePersist: Boolean = false,
    ): CellTowerSnapshot {
        val snapshot = telephonyMonitor.captureSnapshot(forceCellUpdate = forceCellUpdate)
        val now = snapshot.timestamp
        val prefs = alertPreferencesStore.preferencesFlow.first()

        // Persist reading periodically (every >= 30s or when forced or dBm shifts >= 3 dB)
        val shouldPersist = forcePersist ||
            (now - lastSavedReadingTimestamp >= 30_000L) ||
            (snapshot.dbm != null && lastKnownDbm != null && kotlin.math.abs(snapshot.dbm - lastKnownDbm!!) >= 4)

        if (shouldPersist && (snapshot.dbm != null || snapshot.hasSim)) {
            signalDao.insert(snapshot.toEntity())
            lastSavedReadingTimestamp = now
        }

        evaluateTransitionsAndNotify(snapshot, prefs)
        return snapshot
    }

    private suspend fun evaluateTransitionsAndNotify(
        snapshot: CellTowerSnapshot,
        prefs: AlertPreferences,
    ) {
        val now = System.currentTimeMillis()
        val prevConnected = lastKnownConnected
        val currentConnected = snapshot.internetConnected && snapshot.internetValidated
        lastKnownConnected = currentConnected

        if (prevConnected != null && prevConnected != currentConnected) {
            val eventType = if (currentConnected) "INTERNET_RESTORED" else "INTERNET_LOST"
            val title = if (currentConnected) "عودة اتصال الإنترنت" else "انقطاع اتصال الإنترنت"
            val details = if (currentConnected) {
                "تم التحقق من عودة الإنترنت عبر ${snapshot.transportLabel}"
            } else {
                "فُقد الاتصال بالإنترنت (${snapshot.networkTypeLabel})"
            }
            eventDao.insert(
                NetworkEventEntity(
                    timestamp = now,
                    eventType = eventType,
                    title = title,
                    details = details,
                    dbm = snapshot.dbm,
                ),
            )
            if (prefs.connectivityAlert) {
                notificationManager.notifyConnectivityChanged(currentConnected)
            }
        }

        val currentDbm = snapshot.dbm
        val prevDbm = lastKnownDbm
        if (currentDbm != null) {
            lastKnownDbm = currentDbm
            val cooldownPassed = (now - lastAlertTimestamp) >= 120_000L
            if (snapshot.quality == SignalQuality.POOR && (prevDbm == null || prevDbm >= -109) && cooldownPassed) {
                lastAlertTimestamp = now
                eventDao.insert(
                    NetworkEventEntity(
                        timestamp = now,
                        eventType = "WEAK_SIGNAL",
                        title = "إشارة ضعيفة (${currentDbm} dBm)",
                        details = "انخفضت قوة الاستقبال على ${snapshot.networkTypeLabel}",
                        dbm = currentDbm,
                    ),
                )
                if (prefs.weakSignalAlert) {
                    notificationManager.notifyWeakSignal(currentDbm, snapshot.networkTypeLabel)
                }
            } else if (prevDbm != null &&
                prevDbm <= -105 &&
                currentDbm - prevDbm >= 10 &&
                (snapshot.quality == SignalQuality.GOOD || snapshot.quality == SignalQuality.EXCELLENT) &&
                cooldownPassed
            ) {
                lastAlertTimestamp = now
                eventDao.insert(
                    NetworkEventEntity(
                        timestamp = now,
                        eventType = "SIGNAL_IMPROVED",
                        title = "تحسن الإشارة (${currentDbm} dBm)",
                        details = "تحسّن الاستقبال بمقدار +${currentDbm - prevDbm} dBm",
                        dbm = currentDbm,
                    ),
                )
                if (prefs.improvedSignalAlert) {
                    notificationManager.notifySignalImproved(currentDbm, snapshot.networkTypeLabel)
                }
            }
        }
    }

    suspend fun runSmartOptimization(): OptimizationReport {
        val previous = signalDao.getLatestReading()
        val fresh = captureAndProcessSnapshot(forceCellUpdate = true, forcePersist = true)
        val latencyMs = telephonyMonitor.probeInternetLatencyMs()
        val internetReachable = latencyMs != null && fresh.internetConnected

        val tips = buildOptimizationTips(fresh, internetReachable, latencyMs)
        val summary = buildOptimizationSummary(fresh, internetReachable, latencyMs)

        eventDao.insert(
            NetworkEventEntity(
                timestamp = fresh.timestamp,
                eventType = "OPTIMIZATION",
                title = "فحص وتحسين الاتصال الذكي",
                details = summary,
                dbm = fresh.dbm,
            ),
        )

        return OptimizationReport(
            timestamp = fresh.timestamp,
            previousDbm = previous?.dbm,
            currentDbm = fresh.dbm,
            quality = fresh.quality,
            networkLabel = fresh.networkTypeLabel,
            internetReachable = internetReachable,
            latencyMs = latencyMs,
            cellId = fresh.cellId,
            summary = summary,
            tips = tips,
        )
    }

    private fun buildOptimizationTips(
        snapshot: CellTowerSnapshot,
        internetReachable: Boolean,
        latencyMs: Long?,
    ): List<OptimizationTip> {
        val tips = mutableListOf<OptimizationTip>()

        if (!snapshot.hasLocationPermission || !snapshot.hasPhonePermission) {
            tips.add(
                OptimizationTip(
                    title = "منح صلاحيات الشبكة والموقع",
                    description = "بعض قياسات البرج (RSRP / Cell ID) محجوبة بدون صلاحية الموقع الدقيق وحالة الهاتف.",
                    isCritical = true,
                ),
            )
        }

        if (!snapshot.hasSim) {
            tips.add(
                OptimizationTip(
                    title = "تحقق من شريحة SIM",
                    description = "لم يتم اكتشاف شريحة SIM جاهزة. تأكد من إدخال شريحة آسياسيل وتفعيلها.",
                    isCritical = true,
                ),
            )
            return tips
        }

        if (!internetReachable) {
            tips.add(
                OptimizationTip(
                    title = "تعذر الوصول الفعلي للإنترنت",
                    description = "قد تكون بيانات الجوال مطفأة أو نفد الرصيد أو إعدادات APN بحاجة لمراجعة. افتح إعدادات الشبكة الرسمية للتحقق.",
                    isCritical = true,
                ),
            )
        }

        val rsrpOrDbm = snapshot.rsrp ?: snapshot.dbm
        if (rsrpOrDbm != null && rsrpOrDbm < -105) {
            tips.add(
                OptimizationTip(
                    title = "إشارة البرج ضعيفة حالياً ($rsrpOrDbm dBm)",
                    description = "اقترب من نافذة أو شرفة مفتوحة وابتعد عن الجدران الخرسانية السميكة، واستخدم «مستشار أفضل مكان» لتحديد أقوى نقطة.",
                    isCritical = true,
                ),
            )
        } else if (rsrpOrDbm != null && rsrpOrDbm in -105..-95) {
            tips.add(
                OptimizationTip(
                    title = "إشارة متوسطة قابلة للتحسين ($rsrpOrDbm dBm)",
                    description = "تغيير موضع الهاتف بضعة أمتار نحو جهة البرج أو الطابق الأعلى قد يرفع الاستقرار وسرعة الرفع.",
                ),
            )
        }

        val rsrq = snapshot.rsrq
        val sinr = snapshot.sinr
        if ((rsrq != null && rsrq <= -15) || (sinr != null && sinr <= 3)) {
            tips.add(
                OptimizationTip(
                    title = "ازدحام أو تداخل في التردد الحالي",
                    description = "قيمة الجودة (RSRQ/SINR) تشير إلى تشويش على التردد. إذا كان الاتصال متقطعاً على 5G أو 4G+، جرّب التبديل مؤقتاً إلى وضع 4G LTE من إعدادات الشبكة الرسمية.",
                ),
            )
        }

        if (latencyMs != null && latencyMs > 180) {
            tips.add(
                OptimizationTip(
                    title = "زمن استجابة مرتفع (${latencyMs} ms)",
                    description = "تفعيل وضع الطيران لـ 5 ثوانٍ ثم إطفاؤه من لوحة النظام يجدد تسجيل الهاتف مع أقرب برج خفيف الضغط.",
                ),
            )
        }

        if (tips.isEmpty()) {
            tips.add(
                OptimizationTip(
                    title = "الاتصال في حالة جيدة ومستقرة",
                    description = "تم تحديث قراءات البرج والتحقق من صلاحية الإنترنت بنجاح. تذكر أن التطبيق يحلل الإشارة الحقيقية ولا يعدّل طاقة البرج أو الهوائي برمجياً.",
                ),
            )
        }

        return tips
    }

    private fun buildOptimizationSummary(
        snapshot: CellTowerSnapshot,
        internetReachable: Boolean,
        latencyMs: Long?,
    ): String {
        val dbmText = snapshot.dbm?.let { "$it dBm" } ?: "غير متاح"
        val netText = if (internetReachable) {
            "الإنترنت يعمل (${latencyMs ?: "--"} ms)"
        } else {
            "الإنترنت غير متاح"
        }
        return "الإشارة: $dbmText (${snapshot.quality.arabicLabel}) • الشبكة: ${snapshot.networkTypeLabel} • $netText"
    }

    fun runSpeedTest(): Flow<SpeedTestState> = speedTestEngine.runRealSpeedTest()

    suspend fun saveSpeedTestResult(
        state: SpeedTestState,
        snapshot: CellTowerSnapshot,
    ) {
        val down = state.downloadMbps ?: return
        val up = state.uploadMbps ?: return
        val ping = state.pingMs ?: return
        val jitter = state.jitterMs ?: 0L
        speedDao.insert(
            SpeedTestEntity(
                timestamp = System.currentTimeMillis(),
                downloadMbps = down,
                uploadMbps = up,
                pingMs = ping,
                jitterMs = jitter,
                networkType = snapshot.networkTypeLabel,
                operatorName = snapshot.operatorName ?: "غير محدد",
                serverHost = state.lastServerHost ?: "speed.cloudflare.com",
            ),
        )
    }

    suspend fun saveLocationSpot(label: String, snapshot: CellTowerSnapshot) {
        spotDao.insert(
            SavedSpotEntity(
                timestamp = System.currentTimeMillis(),
                label = label.trim().ifEmpty { "نقطة قياس" },
                dbm = snapshot.dbm,
                rsrp = snapshot.rsrp,
                networkType = snapshot.networkTypeLabel,
                cellId = snapshot.cellId,
                qualityCode = snapshot.quality.code,
            ),
        )
    }

    suspend fun deleteSpot(id: Long) = spotDao.deleteById(id)

    suspend fun setWeakSignalAlert(enabled: Boolean) = alertPreferencesStore.setWeakSignalAlert(enabled)

    suspend fun setImprovedSignalAlert(enabled: Boolean) = alertPreferencesStore.setImprovedSignalAlert(enabled)

    suspend fun setConnectivityAlert(enabled: Boolean) = alertPreferencesStore.setConnectivityAlert(enabled)

    suspend fun clearAllHistory() {
        signalDao.clearAll()
        speedDao.clearAll()
        eventDao.clearAll()
    }

    suspend fun buildExportCsvReport(): String {
        val formatter = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
        val readings = signalDao.getAllReadingsOnce()
        val tests = speedDao.getAllTestsOnce()
        val events = eventDao.getAllEventsOnce()

        return buildString {
            appendLine("=== Asiacell Ultra Signal Booster 4G/5G - Export Report ===")
            appendLine("Generated At: ${formatter.format(Date())}")
            appendLine()
            appendLine("[Signal Readings (${readings.size})]")
            appendLine("Timestamp,Operator,Generation,Type,dBm,RSRP,RSRQ,SINR,CellID,PCI,EARFCN,Quality,Internet")
            readings.take(500).forEach { r ->
                appendLine(
                    listOf(
                        formatter.format(Date(r.timestamp)),
                        r.operatorName,
                        r.networkGeneration,
                        r.networkTypeLabel,
                        r.dbm?.toString() ?: "N/A",
                        r.rsrp?.toString() ?: "N/A",
                        r.rsrq?.toString() ?: "N/A",
                        r.sinr?.toString() ?: "N/A",
                        r.cellId?.toString() ?: "N/A",
                        r.pci?.toString() ?: "N/A",
                        r.earfcn?.toString() ?: "N/A",
                        r.qualityCode,
                        r.internetConnected.toString(),
                    ).joinToString(","),
                )
            }
            appendLine()
            appendLine("[Speed Tests (${tests.size})]")
            appendLine("Timestamp,DownloadMbps,UploadMbps,PingMs,JitterMs,NetworkType,Operator,Server")
            tests.forEach { t ->
                appendLine(
                    listOf(
                        formatter.format(Date(t.timestamp)),
                        String.format(Locale.US, "%.2f", t.downloadMbps),
                        String.format(Locale.US, "%.2f", t.uploadMbps),
                        t.pingMs.toString(),
                        t.jitterMs.toString(),
                        t.networkType,
                        t.operatorName,
                        t.serverHost,
                    ).joinToString(","),
                )
            }
            appendLine()
            appendLine("[Network Events (${events.size})]")
            appendLine("Timestamp,EventType,Title,dBm,Details")
            events.take(300).forEach { e ->
                appendLine(
                    listOf(
                        formatter.format(Date(e.timestamp)),
                        e.eventType,
                        e.title.replace(",", " "),
                        e.dbm?.toString() ?: "N/A",
                        e.details.replace(",", " "),
                    ).joinToString(","),
                )
            }
        }
    }

    private fun CellTowerSnapshot.toEntity(): SignalReadingEntity =
        SignalReadingEntity(
            timestamp = timestamp,
            operatorName = operatorName ?: "غير محدد",
            isAsiacell = isAsiacell,
            networkGeneration = networkGeneration.name,
            networkTypeLabel = networkTypeLabel,
            dbm = dbm,
            rsrp = rsrp,
            rsrq = rsrq,
            sinr = sinr,
            rssi = rssi,
            cellId = cellId,
            pci = pci,
            tac = tacOrLac,
            earfcn = earfcn,
            qualityCode = quality.code,
            internetConnected = internetConnected,
        )
}
