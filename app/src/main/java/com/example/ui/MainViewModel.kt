package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AlertPreferencesDataStore
import com.example.data.local.AppDatabase
import com.example.data.local.NetworkEventEntity
import com.example.data.local.SavedSpotEntity
import com.example.data.local.SignalReadingEntity
import com.example.data.local.SpeedTestEntity
import com.example.data.network.SpeedTestEngine
import com.example.data.network.TelephonyMonitor
import com.example.data.notifications.SignalNotificationManager
import com.example.data.repository.SignalRepository
import com.example.domain.model.AlertPreferences
import com.example.domain.model.CellTowerSnapshot
import com.example.domain.model.HistoryRange
import com.example.domain.model.LocationSurveyState
import com.example.domain.model.OptimizationReport
import com.example.domain.model.SignalQuality
import com.example.domain.model.SpeedTestPhase
import com.example.domain.model.SpeedTestState
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val database = AppDatabase.getInstance(application)
    private val telephonyMonitor = TelephonyMonitor(application)
    private val speedTestEngine = SpeedTestEngine()
    private val alertPrefsStore = AlertPreferencesDataStore(application)
    private val notificationManager = SignalNotificationManager(application)

    private val repository = SignalRepository(
        database = database,
        telephonyMonitor = telephonyMonitor,
        speedTestEngine = speedTestEngine,
        alertPreferencesStore = alertPrefsStore,
        notificationManager = notificationManager,
    )

    private val _snapshot = MutableStateFlow(CellTowerSnapshot())
    val snapshot: StateFlow<CellTowerSnapshot> = _snapshot.asStateFlow()

    private val _isOptimizing = MutableStateFlow(false)
    val isOptimizing: StateFlow<Boolean> = _isOptimizing.asStateFlow()

    private val _optimizationReport = MutableStateFlow<OptimizationReport?>(null)
    val optimizationReport: StateFlow<OptimizationReport?> = _optimizationReport.asStateFlow()

    private val _speedTestState = MutableStateFlow(SpeedTestState())
    val speedTestState: StateFlow<SpeedTestState> = _speedTestState.asStateFlow()

    private val _surveyState = MutableStateFlow(LocationSurveyState())
    val surveyState: StateFlow<LocationSurveyState> = _surveyState.asStateFlow()

    private val _historyRange = MutableStateFlow(HistoryRange.DAILY)
    val historyRange: StateFlow<HistoryRange> = _historyRange.asStateFlow()

    private val _exportPayload = MutableStateFlow<String?>(null)
    val exportPayload: StateFlow<String?> = _exportPayload.asStateFlow()

    val alertPreferences: StateFlow<AlertPreferences> = repository.alertPreferences
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AlertPreferences())

    val recentReadings: StateFlow<List<SignalReadingEntity>> = repository.observeLatestReadings(30)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentSpeedTests: StateFlow<List<SpeedTestEntity>> = repository.observeRecentSpeedTests()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val savedSpots: StateFlow<List<SavedSpotEntity>> = repository.observeSavedSpots()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val historyReadings: StateFlow<List<SignalReadingEntity>> = _historyRange
        .flatMapLatest { range ->
            repository.observeReadingsSince(sinceTimestampFor(range))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val historyEvents: StateFlow<List<NetworkEventEntity>> = _historyRange
        .flatMapLatest { range ->
            repository.observeEventsSince(sinceTimestampFor(range))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val historySpeedTests: StateFlow<List<SpeedTestEntity>> = _historyRange
        .flatMapLatest { range ->
            repository.observeSpeedTestsSince(sinceTimestampFor(range))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private var speedTestJob: Job? = null
    private var isForegroundActive = true

    init {
        startLiveMonitoring()
    }

    private fun startLiveMonitoring() {
        viewModelScope.launch {
            repository.observeTelephonyEvents().collectLatest {
                refreshNow(forceCellUpdate = false)
            }
        }
        // Lightweight battery-friendly foreground ticker (starts after initial delay)
        viewModelScope.launch {
            while (isActive) {
                delay(4_000L)
                if (isForegroundActive) {
                    refreshNow(forceCellUpdate = false)
                }
            }
        }
    }

    fun setForegroundActive(active: Boolean) {
        val wasInactive = !isForegroundActive
        isForegroundActive = active
        if (active && wasInactive) {
            viewModelScope.launch { refreshNow(forceCellUpdate = false) }
        }
    }

    fun onPermissionsResult() {
        viewModelScope.launch {
            refreshNow(forceCellUpdate = true, forcePersist = true)
        }
    }

    fun refreshNow(forceCellUpdate: Boolean = true, forcePersist: Boolean = false) {
        viewModelScope.launch {
            val latest = repository.captureAndProcessSnapshot(
                forceCellUpdate = forceCellUpdate,
                forcePersist = forcePersist,
            )
            val current = _snapshot.value
            if (forceCellUpdate || forcePersist || current.copy(timestamp = latest.timestamp) != latest) {
                _snapshot.value = latest
            }
            updateSurveyWithSnapshot(latest)
        }
    }

    fun runSmartOptimization() {
        if (_isOptimizing.value) return
        viewModelScope.launch {
            _isOptimizing.value = true
            try {
                val report = repository.runSmartOptimization()
                _snapshot.value = repository.captureAndProcessSnapshot(forceCellUpdate = false)
                _optimizationReport.value = report
            } finally {
                _isOptimizing.value = false
            }
        }
    }

    fun dismissOptimizationReport() {
        _optimizationReport.value = null
    }

    fun startOrStopSpeedTest() {
        val currentPhase = _speedTestState.value.phase
        if (currentPhase == SpeedTestPhase.PING ||
            currentPhase == SpeedTestPhase.DOWNLOAD ||
            currentPhase == SpeedTestPhase.UPLOAD
        ) {
            speedTestJob?.cancel()
            _speedTestState.value = SpeedTestState(phase = SpeedTestPhase.IDLE)
            return
        }

        speedTestJob?.cancel()
        speedTestJob = viewModelScope.launch {
            val snap = _snapshot.value
            repository.runSpeedTest().collect { testState ->
                _speedTestState.value = testState
                if (testState.phase == SpeedTestPhase.COMPLETED) {
                    repository.saveSpeedTestResult(testState, snap)
                }
            }
        }
    }

    fun toggleLocationSurvey() {
        val currentlyActive = _surveyState.value.isActive
        if (currentlyActive) {
            _surveyState.update { it.copy(isActive = false) }
        } else {
            val snap = _snapshot.value
            val initialDbm = snap.dbm
            _surveyState.value = LocationSurveyState(
                isActive = true,
                startDbm = initialDbm,
                currentDbm = initialDbm,
                peakDbm = initialDbm,
                peakTimestamp = initialDbm?.let { snap.timestamp },
                peakCellId = snap.cellId,
                peakQuality = snap.quality,
                readingsCount = if (initialDbm != null) 1 else 0,
                recentTrendDbm = listOfNotNull(initialDbm),
            )
            refreshNow(forceCellUpdate = true)
        }
    }

    fun resetLocationSurvey() {
        _surveyState.value = LocationSurveyState()
    }

    private fun updateSurveyWithSnapshot(snap: CellTowerSnapshot) {
        val dbm = snap.dbm ?: return
        _surveyState.update { current ->
            if (!current.isActive) return@update current
            val newPeak = if (current.peakDbm == null || dbm > current.peakDbm) dbm else current.peakDbm
            val peakChanged = current.peakDbm == null || dbm > current.peakDbm
            val updatedTrend = (current.recentTrendDbm + dbm).takeLast(24)
            current.copy(
                startDbm = current.startDbm ?: dbm,
                currentDbm = dbm,
                peakDbm = newPeak,
                peakTimestamp = if (peakChanged) snap.timestamp else current.peakTimestamp,
                peakCellId = if (peakChanged) snap.cellId else current.peakCellId,
                peakQuality = if (peakChanged) SignalQuality.classify(dbm, snap.rsrp) else current.peakQuality,
                readingsCount = current.readingsCount + 1,
                recentTrendDbm = updatedTrend,
            )
        }
    }

    fun saveCurrentSpot(label: String) {
        viewModelScope.launch {
            val fresh = repository.captureAndProcessSnapshot(forceCellUpdate = true)
            _snapshot.value = fresh
            repository.saveLocationSpot(label, fresh)
        }
    }

    fun deleteSpot(id: Long) {
        viewModelScope.launch {
            repository.deleteSpot(id)
        }
    }

    fun setHistoryRange(range: HistoryRange) {
        _historyRange.value = range
    }

    fun setWeakSignalAlert(enabled: Boolean) {
        viewModelScope.launch { repository.setWeakSignalAlert(enabled) }
    }

    fun setImprovedSignalAlert(enabled: Boolean) {
        viewModelScope.launch { repository.setImprovedSignalAlert(enabled) }
    }

    fun setConnectivityAlert(enabled: Boolean) {
        viewModelScope.launch { repository.setConnectivityAlert(enabled) }
    }

    fun clearAllHistory() {
        viewModelScope.launch { repository.clearAllHistory() }
    }

    fun prepareExportReport() {
        viewModelScope.launch {
            _exportPayload.value = repository.buildExportCsvReport()
        }
    }

    fun consumeExportPayload() {
        _exportPayload.value = null
    }

    private fun sinceTimestampFor(range: HistoryRange): Long {
        val now = System.currentTimeMillis()
        return when (range) {
            HistoryRange.DAILY -> now - 24L * 60L * 60L * 1000L
            HistoryRange.WEEKLY -> now - 7L * 24L * 60L * 60L * 1000L
        }
    }
}
