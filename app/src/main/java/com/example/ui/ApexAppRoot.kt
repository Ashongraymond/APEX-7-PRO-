package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.ApexTopHeader
import com.example.ui.components.GlassCard
import com.example.ui.components.LiveTickerStrip
import com.example.ui.components.SignalToastBanner
import com.example.ui.screens.ActivationScreen
import com.example.ui.screens.AgentsAndAccountsScreen
import com.example.ui.screens.BrokerLoginScreen
import com.example.ui.screens.ChartScanScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.JournalAndBacktestScreen
import com.example.ui.screens.LiveTradesScreen
import com.example.ui.screens.NotificationCenterScreen
import com.example.ui.screens.RulesAndSettingsScreen
import com.example.ui.screens.SignalsScreen
import com.example.ui.theme.ApexGold
import com.example.ui.theme.CrimsonRed
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

enum class TerminalTab(val label: String, val icon: ImageVector) {
    DASHBOARD("Dashboard", Icons.Default.Dashboard),
    TRADES("Trades", Icons.Default.SwapVert),
    SIGNALS("Signals", Icons.Default.Radar),
    CHART_SCAN("Scan", Icons.Default.CameraAlt),
    MORE("More", Icons.Default.Menu)
}

enum class SecondarySection {
    HUB,
    BROKER_LOGIN,
    JOURNAL_BACKTEST,
    AGENTS,
    RULES_SETTINGS,
    NOTIFICATIONS
}

@Composable
fun ApexAppRoot(viewModel: ApexViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var activeTab by rememberSaveable { mutableStateOf(TerminalTab.DASHBOARD) }
    var secondarySection by rememberSaveable { mutableStateOf(SecondarySection.HUB) }
    var showBrokerWizard by rememberSaveable { mutableStateOf(true) }
    var showKillConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(state.statusBanner) {
        val msg = state.statusBanner
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusBanner()
        }
    }

    if (!state.isInitialized) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ObsidianBg),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator(color = ApexGold)
        }
        return
    }

    // Screen 0: Hard Lock until valid license key is activated
    if (!state.isLicenseValid) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ObsidianBg)
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
            ActivationScreen(
                state = state,
                onActivate = viewModel::activateLicense
            )
        }
        return
    }

    if (activeTab != TerminalTab.DASHBOARD || secondarySection != SecondarySection.HUB) {
        BackHandler {
            if (activeTab == TerminalTab.MORE && secondarySection != SecondarySection.HUB) {
                secondarySection = SecondarySection.HUB
            } else {
                activeTab = TerminalTab.DASHBOARD
                secondarySection = SecondarySection.HUB
            }
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
    ) {
        val useWideRail = maxWidth >= 700.dp

        Scaffold(
            containerColor = ObsidianBg,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                Column {
                    ApexTopHeader(
                        licenseBadge = state.licenseHeaderBadge,
                        tradingMode = state.tradingMode,
                        unreadCount = state.unreadNotifications,
                        onNotificationsClick = {
                            activeTab = TerminalTab.MORE
                            secondarySection = SecondarySection.NOTIFICATIONS
                            showBrokerWizard = false
                        },
                        onKillSwitchClick = { showKillConfirm = true }
                    )
                    LiveTickerStrip(quotes = state.quotes)
                }
            },
            bottomBar = {
                if (!useWideRail && !showBrokerWizard) {
                    NavigationBar(
                        containerColor = ObsidianElevated,
                        modifier = Modifier.navigationBarsPadding()
                    ) {
                        TerminalTab.entries.forEach { tab ->
                            NavigationBarItem(
                                selected = activeTab == tab,
                                onClick = {
                                    activeTab = tab
                                    if (tab != TerminalTab.MORE) secondarySection = SecondarySection.HUB
                                },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = { Text(tab.label, maxLines = 1) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = ApexGold,
                                    selectedTextColor = ApexGold,
                                    indicatorColor = ApexGold.copy(alpha = 0.18f),
                                    unselectedIconColor = TextSecondary,
                                    unselectedTextColor = TextSecondary
                                ),
                                modifier = Modifier.testTag("nav_${tab.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                Row(modifier = Modifier.fillMaxSize()) {
                    if (useWideRail && !showBrokerWizard) {
                        NavigationRail(
                            containerColor = ObsidianElevated,
                            modifier = Modifier.fillMaxHeight()
                        ) {
                            TerminalTab.entries.forEach { tab ->
                                NavigationRailItem(
                                    selected = activeTab == tab,
                                    onClick = {
                                        activeTab = tab
                                        if (tab != TerminalTab.MORE) secondarySection = SecondarySection.HUB
                                    },
                                    icon = { Icon(tab.icon, contentDescription = tab.label) },
                                    label = { Text(tab.label) }
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                        if (showBrokerWizard) {
                            BrokerLoginScreen(
                                state = state,
                                onConnectBroker = viewModel::connectBroker,
                                onContinueToDashboard = { showBrokerWizard = false }
                            )
                        } else {
                            when (activeTab) {
                                TerminalTab.DASHBOARD -> DashboardScreen(
                                    state = state,
                                    onOpenChartScan = { activeTab = TerminalTab.CHART_SCAN },
                                    onOpenTrades = { activeTab = TerminalTab.TRADES },
                                    onOpenBrokerLogin = { showBrokerWizard = true }
                                )
                                TerminalTab.TRADES -> LiveTradesScreen(
                                    state = state,
                                    onClose50 = viewModel::closePartial50,
                                    onMoveBreakeven = viewModel::moveToBreakeven,
                                    onCloseTrade = viewModel::closeTrade,
                                    onCloseAll = viewModel::closeAllOpenTrades
                                )
                                TerminalTab.SIGNALS -> SignalsScreen(
                                    state = state,
                                    onEvaluatePair = viewModel::evaluateSignalNow
                                )
                                TerminalTab.CHART_SCAN -> ChartScanScreen(
                                    state = state,
                                    onSelectPair = viewModel::selectChartPair,
                                    onImageSelected = viewModel::processChartPhoto,
                                    onTradePhotoSignal = viewModel::tradePhotoSignal,
                                    onSaveToJournal = viewModel::savePhotoScanToJournal
                                )
                                TerminalTab.MORE -> when (secondarySection) {
                                    SecondarySection.HUB -> MoreMenuHub(
                                        onSelect = { target ->
                                            if (target == SecondarySection.BROKER_LOGIN) {
                                                showBrokerWizard = true
                                            } else {
                                                secondarySection = target
                                            }
                                        }
                                    )
                                    SecondarySection.BROKER_LOGIN -> BrokerLoginScreen(
                                        state = state,
                                        onConnectBroker = viewModel::connectBroker,
                                        onContinueToDashboard = {
                                            showBrokerWizard = false
                                            activeTab = TerminalTab.DASHBOARD
                                        }
                                    )
                                    SecondarySection.JOURNAL_BACKTEST -> JournalAndBacktestScreen(
                                        state = state,
                                        onUpdateNote = viewModel::updateJournalNote,
                                        onRunBacktest = viewModel::runBacktest
                                    )
                                    SecondarySection.AGENTS -> AgentsAndAccountsScreen(
                                        state = state,
                                        onToggleAgent = viewModel::toggleAgent,
                                        onPauseRobot = viewModel::setRobotPaused,
                                        onKillSwitch = { showKillConfirm = true },
                                        onAddChildAccount = viewModel::addChildAccount
                                    )
                                    SecondarySection.RULES_SETTINGS -> RulesAndSettingsScreen(
                                        state = state,
                                        onSaveRules = viewModel::updateRulesAndCredentials,
                                        onRollbackVersion = viewModel::rollbackConfigVersion,
                                        onDeactivateDevice = viewModel::deactivateCurrentDevice,
                                        onEnterNewKey = viewModel::lockToActivationForNewKey,
                                        onTestWhatsAppCommand = viewModel::processWhatsAppCommand,
                                        onGenerateKey = viewModel::generateAdminKey,
                                        onRevokeKey = viewModel::revokeAdminKey
                                    )
                                    SecondarySection.NOTIFICATIONS -> NotificationCenterScreen(
                                        state = state,
                                        onMarkAllRead = viewModel::markAllNotificationsRead,
                                        onViewTrade = {
                                            activeTab = TerminalTab.TRADES
                                            secondarySection = SecondarySection.HUB
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                // Live Signal / Alert In-App Toast Banner
                Box(modifier = Modifier.align(Alignment.TopCenter)) {
                    SignalToastBanner(notification = state.latestToast)
                }
            }
        }
    }

    if (showKillConfirm) {
        AlertDialog(
            onDismissRequest = { showKillConfirm = false },
            title = { Text("KILL SWITCH: STOP ALL TRADING", color = CrimsonRed) },
            text = {
                Text(
                    "This immediately closes ALL open trades across all accounts, cancels pending orders, pauses the robot, and sends App + WhatsApp alerts to +233 54 587 7775.",
                    color = TextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.triggerKillSwitch()
                        showKillConfirm = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonRed)
                ) { Text("STOP ALL NOW") }
            },
            dismissButton = {
                TextButton(onClick = { showKillConfirm = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun MoreMenuHub(onSelect: (SecondarySection) -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Terminal Modules", style = MaterialTheme.typography.headlineMedium, color = ApexGold)
        MoreRow("Screen 5 • Journal, Reports & Backtest", "Trade history, photo journal, 22:00 GMT reports, 1000-run Monte Carlo", Icons.Default.Book) {
            onSelect(SecondarySection.JOURNAL_BACKTEST)
        }
        MoreRow("Screen 7 • 9 Agents & Multi-Account", "Toggle agents, pause/resume robot, Exness child lot multipliers", Icons.Default.SmartToy) {
            onSelect(SecondarySection.AGENTS)
        }
        MoreRow("Screen 6 • Rules, Settings & Admin Keys", "Locked rules, 90-day system lock, WhatsApp commands, license & admin", Icons.Default.Settings) {
            onSelect(SecondarySection.RULES_SETTINGS)
        }
        MoreRow("Screen 1 • Exness MT5 Broker Setup", "MT5 login, VPS URL, Paper/Live mode & Risk Consent", Icons.Default.AccountBalance) {
            onSelect(SecondarySection.BROKER_LOGIN)
        }
    }
}

@Composable
private fun MoreRow(title: String, subtitle: String, icon: ImageVector, onClick: () -> Unit) {
    GlassCard(
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = title, tint = ApexGold)
            Spacer(Modifier.width(12.dp))
            Column {
                Text(title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Spacer(Modifier.height(2.dp))
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
            }
        }
    }
}
