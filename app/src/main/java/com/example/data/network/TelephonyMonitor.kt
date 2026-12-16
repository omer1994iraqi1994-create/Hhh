package com.example.data.network

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Build
import android.telephony.CellIdentityGsm
import android.telephony.CellIdentityLte
import android.telephony.CellIdentityNr
import android.telephony.CellIdentityWcdma
import android.telephony.CellInfo
import android.telephony.CellInfoGsm
import android.telephony.CellInfoLte
import android.telephony.CellInfoNr
import android.telephony.CellInfoWcdma
import android.telephony.CellSignalStrengthGsm
import android.telephony.CellSignalStrengthLte
import android.telephony.CellSignalStrengthNr
import android.telephony.CellSignalStrengthWcdma
import android.telephony.PhoneStateListener
import android.telephony.SignalStrength
import android.telephony.TelephonyCallback
import android.telephony.TelephonyDisplayInfo
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat
import com.example.domain.model.CellTowerSnapshot
import com.example.domain.model.NeighborCellInfo
import com.example.domain.model.NetworkGeneration
import com.example.domain.model.SignalQuality
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.InetSocketAddress
import java.net.Socket
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume

class TelephonyMonitor(
    private val context: Context,
) {
    private val telephonyManager: TelephonyManager? =
        context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager

    private val connectivityManager: ConnectivityManager? =
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager

    private val probeClient = OkHttpClient.Builder()
        .connectTimeout(4, TimeUnit.SECONDS)
        .readTimeout(4, TimeUnit.SECONDS)
        .build()

    @Volatile
    private var latestOverrideNetworkType: Int = TelephonyDisplayInfo.OVERRIDE_NETWORK_TYPE_NONE

    fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    fun hasFineLocationPermission(): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED

    fun hasPhonePermission(): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_PHONE_STATE,
        ) == PackageManager.PERMISSION_GRANTED

    fun observeTelephonyEvents(): Flow<Unit> = callbackFlow {
        val tm = telephonyManager
        val cm = connectivityManager

        val networkCallback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                trySend(Unit)
            }

            override fun onLost(network: Network) {
                trySend(Unit)
            }

            override fun onCapabilitiesChanged(
                network: Network,
                networkCapabilities: NetworkCapabilities,
            ) {
                trySend(Unit)
            }
        }

        try {
            cm?.registerDefaultNetworkCallback(networkCallback)
        } catch (_: Exception) {
        }

        var telephonyCallback: TelephonyCallback? = null
        var legacyListener: PhoneStateListener? = null

        if (tm != null) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val callback = object : TelephonyCallback(),
                    TelephonyCallback.SignalStrengthsListener,
                    TelephonyCallback.DisplayInfoListener {
                    override fun onSignalStrengthsChanged(signalStrength: SignalStrength) {
                        trySend(Unit)
                    }

                    override fun onDisplayInfoChanged(telephonyDisplayInfo: TelephonyDisplayInfo) {
                        latestOverrideNetworkType = telephonyDisplayInfo.overrideNetworkType
                        trySend(Unit)
                    }
                }
                try {
                    tm.registerTelephonyCallback(context.mainExecutor, callback)
                    telephonyCallback = callback
                } catch (_: SecurityException) {
                } catch (_: Exception) {
                }
            } else {
                @Suppress("DEPRECATION")
                val listener = object : PhoneStateListener() {
                    @Deprecated("Deprecated in Java")
                    override fun onSignalStrengthsChanged(signalStrength: SignalStrength?) {
                        trySend(Unit)
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onDisplayInfoChanged(telephonyDisplayInfo: TelephonyDisplayInfo) {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                            latestOverrideNetworkType = telephonyDisplayInfo.overrideNetworkType
                        }
                        trySend(Unit)
                    }
                }
                @Suppress("DEPRECATION")
                try {
                    val events = PhoneStateListener.LISTEN_SIGNAL_STRENGTHS or
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                            PhoneStateListener.LISTEN_DISPLAY_INFO_CHANGED
                        } else {
                            0
                        }
                    tm.listen(listener, events)
                    legacyListener = listener
                } catch (_: SecurityException) {
                } catch (_: Exception) {
                }
            }
        }

        trySend(Unit)

        awaitClose {
            try {
                cm?.unregisterNetworkCallback(networkCallback)
            } catch (_: Exception) {
            }
            if (tm != null) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && telephonyCallback != null) {
                    try {
                        tm.unregisterTelephonyCallback(telephonyCallback)
                    } catch (_: Exception) {
                    }
                } else if (legacyListener != null) {
                    @Suppress("DEPRECATION")
                    try {
                        tm.listen(legacyListener, PhoneStateListener.LISTEN_NONE)
                    } catch (_: Exception) {
                    }
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    suspend fun captureSnapshot(forceCellUpdate: Boolean = false): CellTowerSnapshot =
        withContext(Dispatchers.IO) {
            val tm = telephonyManager
            val hasLoc = hasLocationPermission()
            val hasFine = hasFineLocationPermission()
            val hasPhone = hasPhonePermission()

            val (internetConnected, internetValidated, isCellTransport, isWifiTransport, transportLabel) =
                readConnectivityState()

            if (tm == null) {
                return@withContext CellTowerSnapshot(
                    internetConnected = internetConnected,
                    internetValidated = internetValidated,
                    isCellularTransport = isCellTransport,
                    isWifiTransport = isWifiTransport,
                    transportLabel = transportLabel,
                    hasLocationPermission = hasLoc,
                    hasPhonePermission = hasPhone,
                    unavailableReason = "خدمة الهاتف غير متوفرة على هذا الجهاز",
                )
            }

            val simState = try {
                tm.simState
            } catch (_: Exception) {
                TelephonyManager.SIM_STATE_UNKNOWN
            }
            val hasSim = simState == TelephonyManager.SIM_STATE_READY

            val networkOperatorName = try {
                tm.networkOperatorName?.takeIf { it.isNotBlank() }
            } catch (_: Exception) {
                null
            }
            val simOperatorName = try {
                tm.simOperatorName?.takeIf { it.isNotBlank() }
            } catch (_: Exception) {
                null
            }
            val mccMnc = try {
                tm.networkOperator?.takeIf { it.length >= 5 }
                    ?: tm.simOperator?.takeIf { it.length >= 5 }
            } catch (_: Exception) {
                null
            }

            val isAsiacell = isAsiacellNetwork(networkOperatorName, simOperatorName, mccMnc)

            val rawDataNetworkType = if (hasPhone) {
                try {
                    tm.dataNetworkType
                } catch (_: SecurityException) {
                    TelephonyManager.NETWORK_TYPE_UNKNOWN
                } catch (_: Exception) {
                    TelephonyManager.NETWORK_TYPE_UNKNOWN
                }
            } else {
                try {
                    @Suppress("DEPRECATION")
                    tm.networkType
                } catch (_: Exception) {
                    TelephonyManager.NETWORK_TYPE_UNKNOWN
                }
            }

            val cellList: List<CellInfo> = if (hasLoc) {
                if (forceCellUpdate && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    requestFreshCellInfo(tm) ?: readAllCellInfoSafe(tm)
                } else {
                    readAllCellInfoSafe(tm)
                }
            } else {
                emptyList()
            }

            val registeredCell = cellList.firstOrNull { it.isRegistered } ?: cellList.firstOrNull()
            val neighbors = cellList
                .filter { it != registeredCell }
                .take(6)
                .mapNotNull { parseNeighborCell(it) }

            val parsed = registeredCell?.let { parseRegisteredCell(it) }

            // Fallback to TelephonyManager.signalStrength (API 28+) when CellInfo is empty/restricted
            val fallbackDbm = if (parsed?.dbm == null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                readFallbackSignalStrengthDbm(tm)
            } else {
                null
            }

            val finalDbm = parsed?.dbm ?: fallbackDbm
            val generation = resolveGeneration(
                cellGeneration = parsed?.generation,
                dataNetworkType = rawDataNetworkType,
                overrideType = latestOverrideNetworkType,
            )
            val networkTypeLabel = formatNetworkTypeLabel(generation, rawDataNetworkType, latestOverrideNetworkType)
            val quality = SignalQuality.classify(dbm = finalDbm, rsrp = parsed?.rsrp)

            val reason = buildUnavailableReason(
                hasSim = hasSim,
                hasLoc = hasLoc,
                hasFine = hasFine,
                hasPhone = hasPhone,
                registeredCell = registeredCell,
                finalDbm = finalDbm,
            )

            CellTowerSnapshot(
                timestamp = System.currentTimeMillis(),
                operatorName = networkOperatorName ?: simOperatorName,
                simOperatorName = simOperatorName,
                mccMnc = mccMnc,
                isAsiacell = isAsiacell,
                hasSim = hasSim,
                networkGeneration = generation,
                networkTypeLabel = networkTypeLabel,
                dbm = finalDbm,
                rsrp = parsed?.rsrp,
                rsrq = parsed?.rsrq,
                sinr = parsed?.sinr,
                rssi = parsed?.rssi,
                cqi = parsed?.cqi,
                timingAdvance = parsed?.timingAdvance,
                cellId = parsed?.cellId,
                pci = parsed?.pci,
                tacOrLac = parsed?.tacOrLac,
                earfcn = parsed?.earfcn,
                bandLabel = parsed?.bandLabel,
                quality = quality,
                internetConnected = internetConnected,
                internetValidated = internetValidated,
                transportLabel = transportLabel,
                isCellularTransport = isCellTransport,
                isWifiTransport = isWifiTransport,
                hasLocationPermission = hasLoc,
                hasPhonePermission = hasPhone,
                isRegisteredCellFound = registeredCell != null,
                unavailableReason = reason,
                neighboringCells = neighbors,
            )
        }

    suspend fun probeInternetLatencyMs(): Long? = withContext(Dispatchers.IO) {
        val start = System.nanoTime()
        try {
            val req = Request.Builder()
                .url("https://www.google.com/generate_204")
                .head()
                .build()
            probeClient.newCall(req).execute().use { resp ->
                if (resp.isSuccessful || resp.code in 200..399) {
                    return@withContext ((System.nanoTime() - start) / 1_000_000L).coerceAtLeast(1L)
                }
            }
        } catch (_: Exception) {
        }
        // Secondary TCP handshake fallback to 1.1.1.1:443
        try {
            val tcpStart = System.nanoTime()
            Socket().use { socket ->
                socket.connect(InetSocketAddress("1.1.1.1", 443), 3000)
                return@withContext ((System.nanoTime() - tcpStart) / 1_000_000L).coerceAtLeast(1L)
            }
        } catch (_: Exception) {
            null
        }
    }

    @SuppressLint("MissingPermission")
    private suspend fun requestFreshCellInfo(tm: TelephonyManager): List<CellInfo>? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        return withTimeoutOrNull(2500L) {
            suspendCancellableCoroutine { cont ->
                try {
                    tm.requestCellInfoUpdate(
                        context.mainExecutor,
                        object : TelephonyManager.CellInfoCallback() {
                            override fun onCellInfo(cellInfo: MutableList<CellInfo>) {
                                if (cont.isActive) cont.resume(cellInfo.toList())
                            }

                            override fun onError(errorCode: Int, detail: Throwable?) {
                                if (cont.isActive) cont.resume(null)
                            }
                        },
                    )
                } catch (_: SecurityException) {
                    if (cont.isActive) cont.resume(null)
                } catch (_: Exception) {
                    if (cont.isActive) cont.resume(null)
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun readAllCellInfoSafe(tm: TelephonyManager): List<CellInfo> =
        try {
            tm.allCellInfo ?: emptyList()
        } catch (_: SecurityException) {
            emptyList()
        } catch (_: Exception) {
            emptyList()
        }

    private fun readFallbackSignalStrengthDbm(tm: TelephonyManager): Int? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        return try {
            val strength = tm.signalStrength ?: return null
            val firstDbm = strength.cellSignalStrengths
                .map { it.dbm }
                .firstOrNull { it in -150..-30 }
            firstDbm
        } catch (_: Exception) {
            null
        }
    }

    private data class ConnectivityTuple(
        val connected: Boolean,
        val validated: Boolean,
        val isCell: Boolean,
        val isWifi: Boolean,
        val label: String,
    )

    private fun readConnectivityState(): ConnectivityTuple {
        val cm = connectivityManager ?: return ConnectivityTuple(
            connected = false,
            validated = false,
            isCell = false,
            isWifi = false,
            label = "غير متصل",
        )
        val network = cm.activeNetwork ?: return ConnectivityTuple(
            connected = false,
            validated = false,
            isCell = false,
            isWifi = false,
            label = "لا يوجد اتصال بالإنترنت",
        )
        val caps = cm.getNetworkCapabilities(network) ?: return ConnectivityTuple(
            connected = false,
            validated = false,
            isCell = false,
            isWifi = false,
            label = "لا يوجد اتصال بالإنترنت",
        )
        val hasInternet = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        val validated = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        val isCell = caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)
        val isWifi = caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
        val label = when {
            !hasInternet -> "غير متصل"
            isCell && validated -> "بيانات الجوال (متصل)"
            isCell -> "بيانات الجوال (قيد التحقق)"
            isWifi && validated -> "Wi-Fi (متصل)"
            isWifi -> "Wi-Fi (بدون إنترنت)"
            validated -> "متصل بالشبكة"
            else -> "متصل جزئياً"
        }
        return ConnectivityTuple(hasInternet, validated, isCell, isWifi, label)
    }

    private data class ParsedCell(
        val generation: NetworkGeneration,
        val dbm: Int?,
        val rsrp: Int?,
        val rsrq: Int?,
        val sinr: Int?,
        val rssi: Int?,
        val cqi: Int?,
        val timingAdvance: Int?,
        val cellId: Long?,
        val pci: Int?,
        val tacOrLac: Int?,
        val earfcn: Int?,
        val bandLabel: String?,
    )

    private fun parseRegisteredCell(cell: CellInfo): ParsedCell? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && cell is CellInfoNr) {
            val id = cell.cellIdentity as? CellIdentityNr
            val sig = cell.cellSignalStrength as? CellSignalStrengthNr
            val ssRsrp = sig?.ssRsrp?.validInRange(-156, -31)
            val ssRsrq = sig?.ssRsrq?.validInRange(-43, 20)
            val ssSinr = sig?.ssSinr?.validInRange(-23, 40)
            val dbm = sig?.dbm?.validInRange(-156, -31) ?: ssRsrp
            val nrarfcn = id?.nrarfcn?.validPositive()
            return ParsedCell(
                generation = NetworkGeneration.GEN_5G,
                dbm = dbm,
                rsrp = ssRsrp,
                rsrq = ssRsrq,
                sinr = ssSinr,
                rssi = null,
                cqi = null,
                timingAdvance = null,
                cellId = id?.nci?.validCellId(),
                pci = id?.pci?.validInRange(0, 1007),
                tacOrLac = id?.tac?.validPositive(),
                earfcn = nrarfcn,
                bandLabel = estimateNrBand(nrarfcn),
            )
        }

        return when (cell) {
            is CellInfoLte -> {
                val id: CellIdentityLte = cell.cellIdentity
                val sig: CellSignalStrengthLte = cell.cellSignalStrength
                val rsrp = sig.rsrp.validInRange(-150, -35)
                val rsrq = sig.rsrq.validInRange(-35, 5)
                val rawRssnr = sig.rssnr.validInRange(-200, 300)
                val sinr = rawRssnr?.let { if (it > 40 || it < -25) it / 10 else it }
                val rssi = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    sig.rssi.validInRange(-130, -30)
                } else {
                    null
                }
                val cqi = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    sig.cqi.validInRange(0, 15)
                } else {
                    null
                }
                val ta = sig.timingAdvance.validInRange(0, 1282)
                val dbm = sig.dbm.validInRange(-150, -35) ?: rsrp
                val earfcn = id.earfcn.validPositive()
                ParsedCell(
                    generation = NetworkGeneration.GEN_4G,
                    dbm = dbm,
                    rsrp = rsrp,
                    rsrq = rsrq,
                    sinr = sinr,
                    rssi = rssi,
                    cqi = cqi,
                    timingAdvance = ta,
                    cellId = id.ci.toLong().validCellId(),
                    pci = id.pci.validInRange(0, 503),
                    tacOrLac = id.tac.validPositive(),
                    earfcn = earfcn,
                    bandLabel = estimateLteBand(earfcn),
                )
            }

            is CellInfoWcdma -> {
                val id: CellIdentityWcdma = cell.cellIdentity
                val sig: CellSignalStrengthWcdma = cell.cellSignalStrength
                val dbm = sig.dbm.validInRange(-140, -30)
                val uarfcn = id.uarfcn.validPositive()
                ParsedCell(
                    generation = NetworkGeneration.GEN_3G,
                    dbm = dbm,
                    rsrp = null,
                    rsrq = null,
                    sinr = null,
                    rssi = dbm,
                    cqi = null,
                    timingAdvance = null,
                    cellId = id.cid.toLong().validCellId(),
                    pci = id.psc.validInRange(0, 511),
                    tacOrLac = id.lac.validPositive(),
                    earfcn = uarfcn,
                    bandLabel = uarfcn?.let { "3G UARFCN $it" },
                )
            }

            is CellInfoGsm -> {
                val id: CellIdentityGsm = cell.cellIdentity
                val sig: CellSignalStrengthGsm = cell.cellSignalStrength
                val dbm = sig.dbm.validInRange(-130, -30)
                val arfcn = id.arfcn.validPositive()
                ParsedCell(
                    generation = NetworkGeneration.GEN_2G,
                    dbm = dbm,
                    rsrp = null,
                    rsrq = null,
                    sinr = null,
                    rssi = dbm,
                    cqi = null,
                    timingAdvance = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        sig.timingAdvance.validInRange(0, 63)
                    } else {
                        null
                    },
                    cellId = id.cid.toLong().validCellId(),
                    pci = id.bsic.validInRange(0, 63),
                    tacOrLac = id.lac.validPositive(),
                    earfcn = arfcn,
                    bandLabel = arfcn?.let { "2G ARFCN $it" },
                )
            }

            else -> null
        }
    }

    private fun parseNeighborCell(cell: CellInfo): NeighborCellInfo? {
        val parsed = parseRegisteredCell(cell) ?: return null
        return NeighborCellInfo(
            generation = parsed.generation,
            pciOrPsc = parsed.pci,
            earfcn = parsed.earfcn,
            dbm = parsed.dbm,
            rsrp = parsed.rsrp,
        )
    }

    private fun buildUnavailableReason(
        hasSim: Boolean,
        hasLoc: Boolean,
        hasFine: Boolean,
        hasPhone: Boolean,
        registeredCell: CellInfo?,
        finalDbm: Int?,
    ): String? {
        if (!hasSim) return "لا توجد شريحة SIM نشطة في الهاتف"
        if (!hasLoc) return "يرجى منح صلاحية الموقع لقراءة بيانات برج الاتصال وقوة الإشارة التفصيلية"
        if (!hasFine) return "الموقع التقريبي قد يحجب تفاصيل البرج (Cell ID / PCI)؛ الصلاحية الدقيقة مطلوبة"
        if (!hasPhone) return "صلاحية حالة الهاتف تساعد في تحديد نوع الشبكة 4G/5G بدقة"
        if (registeredCell == null && finalDbm == null) {
            return "النظام أو الجهاز لم يزود بيانات الخلية حالياً (قد يكون وضع الطيران مفعلاً)"
        }
        return null
    }

    companion object {
        fun isAsiacellNetwork(
            networkOperatorName: String?,
            simOperatorName: String?,
            mccMnc: String?,
        ): Boolean {
            if (mccMnc == "41805" || mccMnc == "4185") return true
            val combined = "${networkOperatorName.orEmpty()} ${simOperatorName.orEmpty()}".lowercase()
            return combined.contains("asiacell") ||
                combined.contains("asia cell") ||
                combined.contains("آسياسيل") ||
                combined.contains("اسياسيل") ||
                combined.contains("iq 05")
        }

        fun resolveGeneration(
            cellGeneration: NetworkGeneration?,
            dataNetworkType: Int,
            overrideType: Int,
        ): NetworkGeneration {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                if (overrideType == TelephonyDisplayInfo.OVERRIDE_NETWORK_TYPE_NR_NSA ||
                    overrideType == TelephonyDisplayInfo.OVERRIDE_NETWORK_TYPE_NR_ADVANCED ||
                    overrideType == TelephonyDisplayInfo.OVERRIDE_NETWORK_TYPE_NR_NSA_MMWAVE
                ) {
                    return NetworkGeneration.GEN_5G
                }
            }
            if (dataNetworkType == TelephonyManager.NETWORK_TYPE_NR) {
                return NetworkGeneration.GEN_5G
            }
            if (cellGeneration != null && cellGeneration != NetworkGeneration.UNKNOWN) {
                return cellGeneration
            }
            return when (dataNetworkType) {
                TelephonyManager.NETWORK_TYPE_LTE -> NetworkGeneration.GEN_4G
                TelephonyManager.NETWORK_TYPE_UMTS,
                TelephonyManager.NETWORK_TYPE_HSDPA,
                TelephonyManager.NETWORK_TYPE_HSUPA,
                TelephonyManager.NETWORK_TYPE_HSPA,
                TelephonyManager.NETWORK_TYPE_HSPAP,
                TelephonyManager.NETWORK_TYPE_TD_SCDMA -> NetworkGeneration.GEN_3G
                TelephonyManager.NETWORK_TYPE_GPRS,
                TelephonyManager.NETWORK_TYPE_EDGE,
                TelephonyManager.NETWORK_TYPE_GSM -> NetworkGeneration.GEN_2G
                else -> NetworkGeneration.UNKNOWN
            }
        }

        fun formatNetworkTypeLabel(
            generation: NetworkGeneration,
            dataNetworkType: Int,
            overrideType: Int,
        ): String {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                when (overrideType) {
                    TelephonyDisplayInfo.OVERRIDE_NETWORK_TYPE_NR_NSA -> return "5G NSA"
                    TelephonyDisplayInfo.OVERRIDE_NETWORK_TYPE_NR_ADVANCED -> return "5G+"
                    TelephonyDisplayInfo.OVERRIDE_NETWORK_TYPE_LTE_CA -> return "4G+ LTE-A"
                    TelephonyDisplayInfo.OVERRIDE_NETWORK_TYPE_LTE_ADVANCED_PRO -> return "4.5G LTE Pro"
                }
            }
            return when (dataNetworkType) {
                TelephonyManager.NETWORK_TYPE_NR -> "5G NR"
                TelephonyManager.NETWORK_TYPE_LTE -> "4G LTE"
                TelephonyManager.NETWORK_TYPE_HSPAP -> "3G H+"
                TelephonyManager.NETWORK_TYPE_HSPA,
                TelephonyManager.NETWORK_TYPE_HSDPA,
                TelephonyManager.NETWORK_TYPE_HSUPA -> "3G HSPA"
                TelephonyManager.NETWORK_TYPE_UMTS -> "3G UMTS"
                TelephonyManager.NETWORK_TYPE_EDGE -> "2G EDGE"
                TelephonyManager.NETWORK_TYPE_GPRS -> "2G GPRS"
                TelephonyManager.NETWORK_TYPE_GSM -> "2G GSM"
                else -> generation.shortLabel
            }
        }

        fun estimateLteBand(earfcn: Int?): String? {
            earfcn ?: return null
            return when (earfcn) {
                in 0..599 -> "Band 1 (2100 MHz)"
                in 1200..1949 -> "Band 3 (1800 MHz)"
                in 2750..3449 -> "Band 7 (2600 MHz)"
                in 3450..3799 -> "Band 8 (900 MHz)"
                in 6150..6449 -> "Band 20 (800 MHz)"
                in 9210..9659 -> "Band 28 (700 MHz)"
                in 37750..38249 -> "Band 38 (2600 TDD)"
                in 38650..39649 -> "Band 40 (2300 TDD)"
                in 39650..41589 -> "Band 41 (2500 TDD)"
                else -> "EARFCN $earfcn"
            }
        }

        fun estimateNrBand(nrarfcn: Int?): String? {
            nrarfcn ?: return null
            return when (nrarfcn) {
                in 620000..653333 -> "n78 (3500 MHz)"
                in 499200..537999 -> "n41 (2500 MHz)"
                in 422000..434000 -> "n1 (2100 MHz)"
                in 361000..376000 -> "n3 (1800 MHz)"
                in 151600..160600 -> "n28 (700 MHz)"
                else -> "NR-ARFCN $nrarfcn"
            }
        }
    }
}

private fun Int.validInRange(min: Int, max: Int): Int? =
    if (this != Int.MAX_VALUE && this != Int.MIN_VALUE && this in min..max) this else null

private fun Int.validPositive(): Int? =
    if (this != Int.MAX_VALUE && this > 0) this else null

private fun Long.validCellId(): Long? =
    if (this != Long.MAX_VALUE && this != Int.MAX_VALUE.toLong() && this > 0L) this else null
