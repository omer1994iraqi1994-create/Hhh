package com.example.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CellTower
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.rounded.CellTower
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.screens.AdvisorScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.HistoryAlertsScreen
import com.example.ui.screens.SpeedTestScreen
import com.example.ui.screens.TowerAnalysisScreen
import com.example.ui.theme.AsiacellCrimson
import com.example.ui.theme.AsiacellCrimsonBright
import com.example.ui.theme.AsiacellCrimsonContainer
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceHighest
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

enum class AppTab(
    val title: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    DASHBOARD("الرئيسية", Icons.Rounded.Dashboard, Icons.Outlined.Dashboard),
    TOWER("الأبراج", Icons.Rounded.CellTower, Icons.Outlined.CellTower),
    SPEED("السرعة", Icons.Rounded.Speed, Icons.Outlined.Speed),
    ADVISOR("المستشار", Icons.Rounded.Explore, Icons.Outlined.Explore),
    HISTORY("السجل", Icons.Rounded.History, Icons.Outlined.History),
}

@Composable
fun AsiacellSignalApp(
    viewModel: MainViewModel = viewModel(),
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var currentTab by rememberSaveable { mutableStateOf(AppTab.DASHBOARD) }
    var showPermissionRationaleDialog by remember { mutableStateOf(false) }

    val snapshot by viewModel.snapshot.collectAsStateWithLifecycle()
    val isOptimizing by viewModel.isOptimizing.collectAsStateWithLifecycle()
    val optimizationReport by viewModel.optimizationReport.collectAsStateWithLifecycle()
    val speedTestState by viewModel.speedTestState.collectAsStateWithLifecycle()
    val recentSpeedTests by viewModel.recentSpeedTests.collectAsStateWithLifecycle()
    val recentReadings by viewModel.recentReadings.collectAsStateWithLifecycle()
    val surveyState by viewModel.surveyState.collectAsStateWithLifecycle()
    val savedSpots by viewModel.savedSpots.collectAsStateWithLifecycle()
    val historyRange by viewModel.historyRange.collectAsStateWithLifecycle()
    val historyReadings by viewModel.historyReadings.collectAsStateWithLifecycle()
    val historyEvents by viewModel.historyEvents.collectAsStateWithLifecycle()
    val historySpeedTests by viewModel.historySpeedTests.collectAsStateWithLifecycle()
    val alertPreferences by viewModel.alertPreferences.collectAsStateWithLifecycle()
    val exportPayload by viewModel.exportPayload.collectAsStateWithLifecycle()

    // Lifecycle awareness to minimize battery usage in background
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> viewModel.setForegroundActive(true)
                Lifecycle.Event.ON_PAUSE -> viewModel.setForegroundActive(false)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val telephonyPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        viewModel.onPermissionsResult()
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { }

    fun launchTelephonyPermissions() {
        telephonyPermissionLauncher.launch(
            arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION,
                Manifest.permission.READ_PHONE_STATE,
            ),
        )
    }

    fun ensureNotificationPermissionIfNeeded(turningOn: Boolean) {
        if (turningOn && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    // Export CSV via Android Share Sheet (zero storage permissions needed)
    LaunchedEffect(exportPayload) {
        val payload = exportPayload ?: return@LaunchedEffect
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "تقرير تحليل شبكة آسياسيل - Asiacell Signal 5G")
            putExtra(Intent.EXTRA_TEXT, payload)
        }
        context.startActivity(Intent.createChooser(sendIntent, "تصدير تقرير الشبكة"))
        viewModel.consumeExportPayload()
    }

    // Custom state switching BackHandler for secondary tabs
    BackHandler(enabled = currentTab != AppTab.DASHBOARD) {
        currentTab = AppTab.DASHBOARD
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(ObsidianBg),
        ) {
            val useNavigationRail = maxWidth >= 700.dp

            Scaffold(
                containerColor = ObsidianBg,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                topBar = {
                    TopBrandingBar(currentTab = currentTab)
                },
                bottomBar = {
                    if (!useNavigationRail) {
                        NavigationBar(
                            containerColor = ObsidianSurface,
                            modifier = Modifier.navigationBarsPadding(),
                        ) {
                            AppTab.entries.forEach { tab ->
                                val selected = currentTab == tab
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { currentTab = tab },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.title,
                                        )
                                    },
                                    label = { Text(tab.title) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = AsiacellCrimsonBright,
                                        selectedTextColor = TextPrimary,
                                        indicatorColor = AsiacellCrimsonContainer,
                                        unselectedIconColor = TextSecondary,
                                        unselectedTextColor = TextSecondary,
                                    ),
                                )
                            }
                        }
                    }
                },
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    if (useNavigationRail) {
                        NavigationRail(
                            containerColor = ObsidianSurface,
                            modifier = Modifier
                                .fillMaxHeight()
                                .navigationBarsPadding(),
                        ) {
                            AppTab.entries.forEach { tab ->
                                val selected = currentTab == tab
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { currentTab = tab },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.title,
                                        )
                                    },
                                    label = { Text(tab.title) },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = AsiacellCrimsonBright,
                                        selectedTextColor = TextPrimary,
                                        indicatorColor = AsiacellCrimsonContainer,
                                        unselectedIconColor = TextSecondary,
                                        unselectedTextColor = TextSecondary,
                                    ),
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        contentAlignment = Alignment.TopCenter,
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .widthIn(max = 840.dp),
                        ) {
                            when (currentTab) {
                                AppTab.DASHBOARD -> DashboardScreen(
                                    snapshot = snapshot,
                                    isOptimizing = isOptimizing,
                                    optimizationReport = optimizationReport,
                                    onRefreshNow = { viewModel.refreshNow(forceCellUpdate = true, forcePersist = true) },
                                    onOptimizeNow = { viewModel.runSmartOptimization() },
                                    onDismissReport = { viewModel.dismissOptimizationReport() },
                                    onRequestPermissions = { showPermissionRationaleDialog = true },
                                    onOpenNetworkSettings = { openInternetPanelOrWirelessSettings(context) },
                                    onOpenMobileOperatorSettings = { openMobileNetworkSettings(context) },
                                    onNavigateToSpeedTest = { currentTab = AppTab.SPEED },
                                    onNavigateToTowerAnalysis = { currentTab = AppTab.TOWER },
                                )

                                AppTab.TOWER -> TowerAnalysisScreen(
                                    snapshot = snapshot,
                                    recentReadings = recentReadings,
                                    onRefreshAndSave = { viewModel.refreshNow(forceCellUpdate = true, forcePersist = true) },
                                    onRequestPermissions = { showPermissionRationaleDialog = true },
                                )

                                AppTab.SPEED -> SpeedTestScreen(
                                    speedState = speedTestState,
                                    snapshot = snapshot,
                                    recentTests = recentSpeedTests,
                                    onStartOrStop = { viewModel.startOrStopSpeedTest() },
                                )

                                AppTab.ADVISOR -> AdvisorScreen(
                                    snapshot = snapshot,
                                    surveyState = surveyState,
                                    savedSpots = savedSpots,
                                    onToggleSurvey = { viewModel.toggleLocationSurvey() },
                                    onResetSurvey = { viewModel.resetLocationSurvey() },
                                    onSaveSpot = { label -> viewModel.saveCurrentSpot(label) },
                                    onDeleteSpot = { id -> viewModel.deleteSpot(id) },
                                )

                                AppTab.HISTORY -> HistoryAlertsScreen(
                                    selectedRange = historyRange,
                                    readings = historyReadings,
                                    events = historyEvents,
                                    speedTests = historySpeedTests,
                                    alertPreferences = alertPreferences,
                                    onSelectRange = { viewModel.setHistoryRange(it) },
                                    onToggleWeakSignalAlert = { enabled ->
                                        ensureNotificationPermissionIfNeeded(enabled)
                                        viewModel.setWeakSignalAlert(enabled)
                                    },
                                    onToggleImprovedSignalAlert = { enabled ->
                                        ensureNotificationPermissionIfNeeded(enabled)
                                        viewModel.setImprovedSignalAlert(enabled)
                                    },
                                    onToggleConnectivityAlert = { enabled ->
                                        ensureNotificationPermissionIfNeeded(enabled)
                                        viewModel.setConnectivityAlert(enabled)
                                    },
                                    onExportReport = { viewModel.prepareExportReport() },
                                    onClearAllHistory = { viewModel.clearAllHistory() },
                                )
                            }
                        }
                    }
                }
            }
        }

        if (showPermissionRationaleDialog) {
            AlertDialog(
                onDismissRequest = { showPermissionRationaleDialog = false },
                containerColor = ObsidianSurfaceHighest,
                title = { Text("توضيح صلاحيات النظام المطلوبة") },
                text = {
                    Text(
                        "• الموقع الدقيق (Location): يشترط نظام Android منحه للوصول إلى معلومات برج الاتصال الحقيقية (Cell ID, PCI, RSRP, RSRQ) من Android Telephony API. التطبيق لا يجمع موقعك الجغرافي ولا يشاركه.\n\n" +
                            "• حالة الهاتف (Phone State): مطلوبة لمعرفة نوع الشبكة الفعلي (2G/3G/4G/5G) واسم المشغل بدقة.",
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            showPermissionRationaleDialog = false
                            launchTelephonyPermissions()
                        },
                    ) {
                        Text("موافق، طلب الصلاحية", color = AsiacellCrimsonBright, fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showPermissionRationaleDialog = false }) {
                        Text("لاحقاً")
                    }
                },
            )
        }
    }
}

@Composable
private fun TopBrandingBar(currentTab: AppTab) {
    Surface(
        color = ObsidianSurface,
        tonalElevation = 2.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .background(AsiacellCrimson, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.SignalCellularAlt,
                    contentDescription = "Asiacell",
                    tint = TextPrimary,
                    modifier = Modifier.size(22.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Asiacell Ultra Signal Booster 4G/5G",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = currentTab.title,
                    style = MaterialTheme.typography.labelMedium,
                    color = AsiacellCrimsonBright,
                )
            }
        }
    }
}

private fun openInternetPanelOrWirelessSettings(context: Context) {
    val intents = buildList {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            add(Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY))
        }
        add(Intent(Settings.ACTION_WIRELESS_SETTINGS))
        add(Intent(Settings.ACTION_SETTINGS))
    }
    for (intent in intents) {
        try {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            return
        } catch (_: Exception) {
        }
    }
}

private fun openMobileNetworkSettings(context: Context) {
    val intents = listOf(
        Intent(Settings.ACTION_NETWORK_OPERATOR_SETTINGS),
        Intent(Settings.ACTION_DATA_ROAMING_SETTINGS),
        Intent(Settings.ACTION_WIRELESS_SETTINGS),
        Intent(Settings.ACTION_SETTINGS),
    )
    for (intent in intents) {
        try {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            return
        } catch (_: Exception) {
        }
    }
}
