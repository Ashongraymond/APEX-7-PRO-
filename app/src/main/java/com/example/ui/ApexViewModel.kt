package com.example.ui

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AccountEntity
import com.example.data.local.AgentStateEntity
import com.example.data.local.ApexDatabase
import com.example.data.local.AuditLogEntity
import com.example.data.local.ConfigVersionEntity
import com.example.data.local.ConsentRecordEntity
import com.example.data.local.JournalEntity
import com.example.data.local.LicenseEntity
import com.example.data.local.NotificationEntity
import com.example.data.local.PreferencesStore
import com.example.data.local.SignalEntity
import com.example.data.local.TradeEntity
import com.example.data.model.BacktestSummary
import com.example.data.model.ChartVisionResult
import com.example.data.model.LicenseActivateRequest
import com.example.data.model.LicenseType
import com.example.data.model.MarketQuote
import com.example.data.model.Mt5ConnectRequest
import com.example.data.model.OrderState
import com.example.data.model.PairSymbol
import com.example.data.model.WhatsAppMessageItem
import com.example.data.remote.ApexApiService
import com.example.data.remote.ApexWebSocketClient
import com.example.data.remote.MarketFeedClient
import com.example.data.remote.WsConnectionState
import com.example.domain.engine.ChartImageEnhancer
import com.example.domain.engine.ChartVisionEngine
import com.example.domain.engine.CryptoUtil
import com.example.domain.engine.ImageEnhanceResult
import com.example.domain.engine.LicenseEngine
import com.example.domain.engine.LicenseResult
import com.example.domain.engine.MasterAgentEngine
import com.example.domain.engine.NotificationDispatcher
import com.example.domain.engine.RiskAndMathEngine
import com.example.domain.engine.WhatsAppDispatcher
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ChartScanUiState(
    val selectedPair: PairSymbol = PairSymbol.XAU_USD,
    val originalBitmap: Bitmap? = null,
    val enhancedBitmap: Bitmap? = null,
    val originalPath: String? = null,
    val enhancedPath: String? = null,
    val isProcessing: Boolean = false,
    val errorMessage: String? = null,
    val analysis: ChartVisionResult? = null
)

data class ApexUiState(
    val isInitialized: Boolean = false,
    val isLicenseValid: Boolean = false,
    val activeLicense: LicenseEntity? = null,
    val licenseHeaderBadge: String = "License: LOCKED",
    val licenseError: String? = null,
    val isBrokerConnected: Boolean = false,
    val brokerError: String? = null,
    val brokerServerInfo: String = "Not connected",
    val tradingMode: String = "PAPER",
    val robotPaused: Boolean = false,
    val deviceId: String = "",
    val backendUrl: String = "",
    val userWhatsApp: String = "+233 54 587 7775",
    val openAiKey: String = "",
    val finnhubKey: String = "",
    val waToken: String = "",
    val waPhoneId: String = "",
    val waStatusText: String = "WhatsApp not connected - You will only get App Notifications",
    val wsState: WsConnectionState = WsConnectionState.DISCONNECTED,
    val quotes: Map<PairSymbol, MarketQuote> = emptyMap(),
    val accounts: List<AccountEntity> = emptyList(),
    val trades: List<TradeEntity> = emptyList(),
    val signals: List<SignalEntity> = emptyList(),
    val journal: List<JournalEntity> = emptyList(),
    val notifications: List<NotificationEntity> = emptyList(),
    val unreadNotifications: Int = 0,
    val agents: List<AgentStateEntity> = emptyList(),
    val config: ConfigVersionEntity? = null,
    val configVersions: List<ConfigVersionEntity> = emptyList(),
    val auditLogs: List<AuditLogEntity> = emptyList(),
    val allLicenses: List<LicenseEntity> = emptyList(),
    val whatsAppQueue: List<WhatsAppMessageItem> = emptyList(),
    val latestToast: NotificationEntity? = null,
    val chartScan: ChartScanUiState = ChartScanUiState(),
    val backtestResult: BacktestSummary? = null,
    val generatedMasterKeyPlain: String? = null,
    val statusBanner: String? = null
)

class ApexViewModel(application: Application) : AndroidViewModel(application) {
    private val db = ApexDatabase.getInstance(application)
    private val prefs = PreferencesStore(application)
    private val httpClient = ApexApiService.buildHttpClient()
    private val marketFeedClient = MarketFeedClient(httpClient)
    private val webSocketClient = ApexWebSocketClient(httpClient, viewModelScope)
    private val notificationDispatcher = NotificationDispatcher(application, db.notificationDao())
    private val whatsAppDispatcher = WhatsAppDispatcher(prefs, db.auditDao(), httpClient, viewModelScope)
    private val chartVisionEngine = ChartVisionEngine(httpClient)

    private val licenseEngine = LicenseEngine(
        licenseDao = db.licenseDao(),
        auditDao = db.auditDao(),
        prefs = prefs,
        onWhatsAppAlert = { msg -> whatsAppDispatcher.enqueueMessage(msg) },
        onAppAlert = { type, msg -> notificationDispatcher.dispatch(type, "LICENSE", msg, isCritical = true) }
    )

    private val masterAgent = MasterAgentEngine(
        accountDao = db.accountDao(),
        tradeDao = db.tradeDao(),
        signalDao = db.signalDao(),
        journalDao = db.journalDao(),
        agentDao = db.agentDao(),
        configDao = db.configDao(),
        auditDao = db.auditDao(),
        prefs = prefs,
        licenseEngine = licenseEngine,
        notificationDispatcher = notificationDispatcher,
        whatsAppDispatcher = whatsAppDispatcher
    )

    private val _uiState = MutableStateFlow(ApexUiState())
    val uiState: StateFlow<ApexUiState> = _uiState.asStateFlow()

    init {
        bootstrap()
        observeDatabaseFlows()
        startLiveFeedLoop()
    }

    private fun bootstrap() {
        viewModelScope.launch(Dispatchers.IO) {
            ApexDatabase.seedOnFirstStartup(db)
            val deviceId = prefs.getOrCreateDeviceId { CryptoUtil.buildDeviceFingerprint(getApplication()) }
            val snap = prefs.getSnapshot()
            val verified = licenseEngine.verifyActiveLicense(deviceId)
            whatsAppDispatcher.refreshConnectionStatus()

            _uiState.update {
                it.copy(
                    isInitialized = true,
                    deviceId = deviceId,
                    isLicenseValid = verified != null,
                    activeLicense = verified,
                    licenseHeaderBadge = licenseEngine.formatHeaderBadge(verified),
                    backendUrl = snap.backendUrl,
                    userWhatsApp = snap.userWhatsApp,
                    openAiKey = snap.openAiKey,
                    finnhubKey = snap.finnhubKey,
                    waToken = snap.waToken,
                    waPhoneId = snap.waPhoneId,
                    robotPaused = snap.robotPaused,
                    tradingMode = if (verified?.allowLive == true) snap.tradingMode else "PAPER"
                )
            }

            if (snap.backendUrl.isNotBlank() && snap.jwtToken.isNotBlank()) {
                webSocketClient.connect(snap.backendUrl, snap.jwtToken)
            }
        }
    }

    private fun observeDatabaseFlows() {
        viewModelScope.launch { db.accountDao().observeAccounts().collectLatest { list -> _uiState.update { it.copy(accounts = list, isBrokerConnected = list.any { a -> a.isConnected }) } } }
        viewModelScope.launch { db.tradeDao().observeAllTrades().collectLatest { list -> _uiState.update { it.copy(trades = list) } } }
        viewModelScope.launch { db.signalDao().observeAllSignals().collectLatest { list -> _uiState.update { it.copy(signals = list) } } }
        viewModelScope.launch { db.journalDao().observeAll().collectLatest { list -> _uiState.update { it.copy(journal = list) } } }
        viewModelScope.launch { db.notificationDao().observeAll().collectLatest { list -> _uiState.update { it.copy(notifications = list) } } }
        viewModelScope.launch { db.notificationDao().observeUnreadCount().collectLatest { cnt -> _uiState.update { it.copy(unreadNotifications = cnt) } } }
        viewModelScope.launch { db.agentDao().observeAll().collectLatest { list -> _uiState.update { it.copy(agents = list) } } }
        viewModelScope.launch { db.configDao().observeLatest().collectLatest { cfg -> _uiState.update { it.copy(config = cfg) } } }
        viewModelScope.launch { db.configDao().observeAllVersions().collectLatest { list -> _uiState.update { it.copy(configVersions = list) } } }
        viewModelScope.launch { db.auditDao().observeAll().collectLatest { list -> _uiState.update { it.copy(auditLogs = list) } } }
        viewModelScope.launch { db.licenseDao().observeAll().collectLatest { list -> _uiState.update { it.copy(allLicenses = list) } } }
        viewModelScope.launch { whatsAppDispatcher.history.collectLatest { list -> _uiState.update { it.copy(whatsAppQueue = list) } } }
        viewModelScope.launch { whatsAppDispatcher.connectionStatus.collectLatest { s -> _uiState.update { it.copy(waStatusText = s) } } }
        viewModelScope.launch { webSocketClient.state.collectLatest { s -> _uiState.update { it.copy(wsState = s) } } }
        viewModelScope.launch { prefs.robotPausedFlow.collectLatest { p -> _uiState.update { it.copy(robotPaused = p) } } }
        viewModelScope.launch { prefs.tradingModeFlow.collectLatest { m -> _uiState.update { it.copy(tradingMode = m) } } }
        viewModelScope.launch {
            notificationDispatcher.toastEvents.collectLatest { toast ->
                _uiState.update { it.copy(latestToast = toast) }
                delay(4500L)
                _uiState.update { current -> if (current.latestToast?.id == toast.id) current.copy(latestToast = null) else current }
            }
        }
    }

    private fun startLiveFeedLoop() {
        viewModelScope.launch(Dispatchers.IO) {
            while (true) {
                val quotes = marketFeedClient.fetchLiveQuotes()
                if (quotes.isNotEmpty()) {
                    _uiState.update { it.copy(quotes = quotes) }
                    updateOpenTradesPnl(quotes)
                }
                val deviceId = _uiState.value.deviceId
                if (deviceId.isNotEmpty() && _uiState.value.isLicenseValid) {
                    val verified = licenseEngine.verifyActiveLicense(deviceId)
                    if (verified == null) {
                        _uiState.update {
                            it.copy(
                                isLicenseValid = false,
                                activeLicense = null,
                                licenseHeaderBadge = "License: EXPIRED"
                            )
                        }
                    } else {
                        _uiState.update {
                            it.copy(
                                activeLicense = verified,
                                licenseHeaderBadge = licenseEngine.formatHeaderBadge(verified)
                            )
                        }
                    }
                }
                delay(10_000L)
            }
        }
    }

    private suspend fun updateOpenTradesPnl(quotes: Map<PairSymbol, MarketQuote>) {
        val openTrades = db.tradeDao().getOpenTrades()
        openTrades.forEach { t ->
            val pair = PairSymbol.fromString(t.pair) ?: return@forEach
            val q = quotes[pair] ?: return@forEach
            val cur = if (t.direction == "BUY") q.bid else q.ask
            val priceDiff = if (t.direction == "BUY") cur - t.entryPrice else t.entryPrice - cur
            val pips = priceDiff / pair.pipSize
            val rawPnl = pips * pair.tickValuePerLot * t.remainingLot
            val netPnl = rawPnl - t.commission - t.slippage - t.swap
            db.tradeDao().upsert(t.copy(currentPrice = cur, pnlNet = netPnl))
        }
    }

    fun activateLicense(keyInput: String) {
        viewModelScope.launch(Dispatchers.IO) {
            _uiState.update { it.copy(licenseError = null) }
            val deviceId = _uiState.value.deviceId.ifBlank {
                prefs.getOrCreateDeviceId { CryptoUtil.buildDeviceFingerprint(getApplication()) }
            }
            val deviceName = "${Build.MANUFACTURER} ${Build.MODEL}"

            // If remote VPS backend is configured, also notify remote /api/license/activate
            val backend = _uiState.value.backendUrl
            if (backend.isNotBlank()) {
                ApexApiService.create(backend, httpClient)?.let { api ->
                    runCatching {
                        api.activateLicense(LicenseActivateRequest(keyInput.trim().uppercase(), deviceId, deviceName))
                    }
                }
            }

            when (val res = licenseEngine.activateKey(keyInput, deviceId, deviceName)) {
                is LicenseResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isLicenseValid = true,
                            activeLicense = res.license,
                            licenseHeaderBadge = licenseEngine.formatHeaderBadge(res.license),
                            licenseError = null,
                            tradingMode = if (res.license.allowLive) it.tradingMode else "PAPER"
                        )
                    }
                }
                is LicenseResult.Error -> {
                    _uiState.update { it.copy(licenseError = res.message) }
                }
            }
        }
    }

    fun deactivateCurrentDevice() {
        viewModelScope.launch(Dispatchers.IO) {
            when (val res = licenseEngine.deactivateDevice(_uiState.value.deviceId)) {
                is LicenseResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isLicenseValid = false,
                            activeLicense = null,
                            licenseHeaderBadge = "License: LOCKED",
                            licenseError = null,
                            statusBanner = "Device deactivated. 1 license slot freed."
                        )
                    }
                }
                is LicenseResult.Error -> {
                    _uiState.update { it.copy(statusBanner = res.message) }
                }
            }
        }
    }

    fun lockToActivationForNewKey() {
        viewModelScope.launch(Dispatchers.IO) {
            prefs.setActiveLicense(null, System.currentTimeMillis())
            _uiState.update { it.copy(isLicenseValid = false, activeLicense = null, licenseError = null) }
        }
    }

    fun connectBroker(
        login: String,
        password: String,
        server: String,
        backendUrl: String,
        whatsAppNumber: String,
        requestLiveMode: Boolean,
        riskConsentPhrase: String
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            _uiState.update { it.copy(brokerError = null) }
            val license = _uiState.value.activeLicense
            if (requestLiveMode && license?.allowLive != true) {
                _uiState.update { it.copy(brokerError = "Current license is PAPER ONLY. Upgrade key for LIVE trading.") }
                return@launch
            }
            if (requestLiveMode && riskConsentPhrase.trim() != "I UNDERSTAND THE RISK") {
                _uiState.update { it.copy(brokerError = "Type exact phrase: I UNDERSTAND THE RISK") }
                return@launch
            }
            if (login.isBlank() || password.isBlank() || server.isBlank()) {
                _uiState.update { it.copy(brokerError = "Wrong login") }
                return@launch
            }

            val cleanUrl = backendUrl.trim().trimEnd('/')
            prefs.setBackendConnection(cleanUrl)
            prefs.setWhatsAppNumber(whatsAppNumber)

            val encPass = CryptoUtil.encryptSecret(password, _uiState.value.deviceId)
            val nowMs = System.currentTimeMillis()
            val utc = SimpleDateFormat("yyyy-MM-dd HH:mm:ss 'UTC'", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }.format(Date(nowMs))

            if (requestLiveMode) {
                db.auditDao().insertConsent(
                    ConsentRecordEntity(
                        id = UUID.randomUUID().toString(),
                        userId = login.trim(),
                        exactPhrase = "I UNDERSTAND THE RISK",
                        utcTimestamp = utc,
                        ipAddress = "mobile-client",
                        appVersion = "1.0"
                    )
                )
                db.auditDao().insert(
                    AuditLogEntity(
                        id = UUID.randomUUID().toString(),
                        eventType = "LIVE_RISK_CONSENT",
                        actor = login.trim(),
                        details = "Signed immutable risk consent for LIVE mode on $server",
                        timestampUtc = utc,
                        createdAtMs = nowMs
                    )
                )
            }

            // If user entered a VPS Backend URL, verify real MT5 connection over /api/mt5/connect
            var remoteConnected = false
            var remoteBalance = 10_000.0
            var remoteEquity = 10_000.0
            var remotePing = 24
            if (cleanUrl.isNotBlank()) {
                val api = ApexApiService.create(cleanUrl, httpClient)
                if (api == null) {
                    _uiState.update { it.copy(brokerError = "Server offline") }
                    return@launch
                }
                val resp = runCatching {
                    api.connectMt5(
                        bearer = "Bearer ${_uiState.value.deviceId}",
                        req = Mt5ConnectRequest(
                            server = server.trim(),
                            login = login.trim(),
                            encryptedPassword = encPass,
                            whatsappNumber = whatsAppNumber.trim(),
                            isPaper = !requestLiveMode,
                            riskConsentPhrase = if (requestLiveMode) riskConsentPhrase else null
                        )
                    )
                }.getOrElse {
                    _uiState.update { it.copy(brokerError = "Server offline") }
                    return@launch
                }
                if (!resp.ok || resp.data == null) {
                    _uiState.update { it.copy(brokerError = resp.error ?: "MT5 not running") }
                    return@launch
                }
                remoteConnected = resp.data.connected
                remoteBalance = resp.data.balance
                remoteEquity = resp.data.equity
                remotePing = resp.data.ping
                webSocketClient.connect(cleanUrl, _uiState.value.deviceId)
            } else if (requestLiveMode) {
                // LIVE mode strictly refuses to fake an MT5 connection without a running MT5 VPS backend!
                _uiState.update { it.copy(brokerError = "MT5 not running — Enter your Windows VPS Backend URL for LIVE MT5 execution") }
                return@launch
            }

            val existing = db.accountDao().getById("acct_master_paper")
            val updated = (existing ?: AccountEntity(
                id = "acct_master_paper",
                label = if (requestLiveMode) "Exness LIVE Primary" else "Exness Paper Primary",
                brokerServer = server.trim(),
                loginId = login.trim(),
                encryptedPassword = encPass,
                balance = remoteBalance,
                equity = remoteEquity,
                leverage = 500,
                pingMs = remotePing,
                isConnected = true,
                isPaper = !requestLiveMode,
                lotMultiplier = 1.0,
                isMasterAccount = true,
                dailyLossPct = 0.0,
                weeklyLossPct = 0.0,
                tradesToday = 0,
                consecutiveLosses = 0,
                consecutiveWins = 0,
                lastLossTimeMs = 0L,
                cooldownUntilMs = 0L,
                dayLocked = false,
                weekLocked = false
            )).copy(
                label = if (requestLiveMode) "Exness LIVE ($server)" else "Exness Paper ($server)",
                brokerServer = server.trim(),
                loginId = login.trim(),
                encryptedPassword = encPass,
                balance = remoteBalance,
                equity = remoteEquity,
                pingMs = if (remoteConnected) remotePing else 18,
                isConnected = true,
                isPaper = !requestLiveMode
            )
            db.accountDao().upsert(updated)
            prefs.setTradingMode(if (requestLiveMode) "LIVE" else "PAPER")
            _uiState.update {
                it.copy(
                    backendUrl = cleanUrl,
                    userWhatsApp = whatsAppNumber.trim(),
                    tradingMode = if (requestLiveMode) "LIVE" else "PAPER",
                    brokerServerInfo = "${server.trim()} • ${if (requestLiveMode) "LIVE" else "PAPER"}",
                    brokerError = null
                )
            }
        }
    }

    fun evaluateSignalNow(pair: PairSymbol) {
        viewModelScope.launch(Dispatchers.IO) {
            val quote = _uiState.value.quotes[pair]
            if (quote == null) {
                notificationDispatcher.dispatch("REJECTED", pair.display, "Live quote unavailable - check network")
                return@launch
            }
            val result = masterAgent.processMarketCandidate(quote, _uiState.value.deviceId)
            _uiState.update {
                it.copy(
                    statusBanner = if (result.status == "APPROVED") {
                        "Signal Approved & Executed: ${result.pair} ${result.direction}"
                    } else {
                        result.rejectionReason ?: "Signal Rejected"
                    }
                )
            }
        }
    }

    fun closePartial50(tradeId: String) {
        viewModelScope.launch(Dispatchers.IO) { masterAgent.closePartial50(tradeId) }
    }

    fun moveToBreakeven(tradeId: String) {
        viewModelScope.launch(Dispatchers.IO) { masterAgent.moveToBreakeven(tradeId) }
    }

    fun closeTrade(tradeId: String) {
        viewModelScope.launch(Dispatchers.IO) { masterAgent.closeTrade(tradeId) }
    }

    fun closeAllOpenTrades() {
        viewModelScope.launch(Dispatchers.IO) {
            db.tradeDao().getOpenTrades().forEach { masterAgent.closeTrade(it.id) }
        }
    }

    fun triggerKillSwitch() {
        viewModelScope.launch(Dispatchers.IO) {
            val closedCount = masterAgent.executeKillSwitch()
            _uiState.update { it.copy(statusBanner = "KILL SWITCH: Closed $closedCount trade(s) & paused robot.") }
        }
    }

    fun setRobotPaused(paused: Boolean) {
        viewModelScope.launch(Dispatchers.IO) { prefs.setRobotPaused(paused) }
    }

    fun toggleAgent(agentNumber: Int, enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            val agent = db.agentDao().getByNumber(agentNumber) ?: return@launch
            if (agent.isLockedOn) {
                _uiState.update { it.copy(statusBanner = "${agent.name} CANNOT be disabled.") }
                return@launch
            }
            db.agentDao().upsert(agent.copy(isEnabled = enabled, statusLabel = if (enabled) "ACTIVE" else "OFF"))
        }
    }

    fun addChildAccount(label: String, server: String, login: String, balance: Double, lotMultiplier: Double) {
        viewModelScope.launch(Dispatchers.IO) {
            val maxAcc = _uiState.value.activeLicense?.maxAccounts ?: 1
            if (_uiState.value.accounts.size >= maxAcc) {
                _uiState.update { it.copy(statusBanner = "License allows max $maxAcc account(s).") }
                return@launch
            }
            db.accountDao().upsert(
                AccountEntity(
                    id = "acct_${UUID.randomUUID().toString().take(8)}",
                    label = label.ifBlank { "Exness Child" },
                    brokerServer = server,
                    loginId = login,
                    encryptedPassword = "",
                    balance = balance.coerceAtLeast(100.0),
                    equity = balance.coerceAtLeast(100.0),
                    leverage = 500,
                    pingMs = 20,
                    isConnected = true,
                    isPaper = true,
                    lotMultiplier = lotMultiplier.coerceIn(0.25, 3.0),
                    isMasterAccount = false,
                    dailyLossPct = 0.0,
                    weeklyLossPct = 0.0,
                    tradesToday = 0,
                    consecutiveLosses = 0,
                    consecutiveWins = 0,
                    lastLossTimeMs = 0L,
                    cooldownUntilMs = 0L,
                    dayLocked = false,
                    weekLocked = false
                )
            )
        }
    }

    fun selectChartPair(pair: PairSymbol) {
        _uiState.update { it.copy(chartScan = it.chartScan.copy(selectedPair = pair)) }
    }

    fun processChartPhoto(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            _uiState.update {
                it.copy(chartScan = it.chartScan.copy(isProcessing = true, errorMessage = null, analysis = null))
            }
            val quality = _uiState.value.config?.cameraQuality ?: "HIGH"
            when (val enh = ChartImageEnhancer.enhanceFromUri(getApplication(), uri, quality)) {
                is ImageEnhanceResult.Unclear -> {
                    _uiState.update {
                        it.copy(
                            chartScan = it.chartScan.copy(
                                isProcessing = false,
                                errorMessage = enh.reason,
                                originalBitmap = null,
                                enhancedBitmap = null
                            )
                        )
                    }
                }
                is ImageEnhanceResult.Success -> {
                    val analysis = chartVisionEngine.analyzeChart(
                        enhancedBitmap = enh.enhancedBitmap,
                        openAiApiKey = _uiState.value.openAiKey,
                        selectedPairHint = _uiState.value.chartScan.selectedPair,
                        liveQuotes = _uiState.value.quotes
                    )
                    _uiState.update {
                        it.copy(
                            chartScan = it.chartScan.copy(
                                originalBitmap = enh.originalBitmap,
                                enhancedBitmap = enh.enhancedBitmap,
                                originalPath = enh.originalFile.absolutePath,
                                enhancedPath = enh.enhancedFile.absolutePath,
                                isProcessing = false,
                                errorMessage = analysis.errorMessage,
                                analysis = analysis
                            )
                        )
                    }
                    notificationDispatcher.dispatch(
                        type = "SIGNAL",
                        pair = analysis.pair,
                        message = "Chart Photo Scan done (${analysis.engine}): ${analysis.pattern} | Conf ${analysis.confidence}%"
                    )
                    whatsAppDispatcher.enqueueMessage(
                        "APEX-7 PRO CHART SCAN - ${analysis.pair} ${analysis.timeframe}: ${analysis.pattern} (${analysis.confidence}%)"
                    )
                }
            }
        }
    }

    fun tradePhotoSignal() {
        viewModelScope.launch(Dispatchers.IO) {
            val scan = _uiState.value.chartScan
            val analysis = scan.analysis ?: return@launch
            val pair = PairSymbol.fromString(analysis.pair) ?: scan.selectedPair
            val quote = _uiState.value.quotes[pair] ?: MarketQuote(
                pair = pair,
                bid = analysis.entry ?: 1.0,
                ask = analysis.entry ?: 1.0,
                spreadPoints = 12,
                commissionPerLot = pair.commissionPerLot,
                atr14 = pair.pipSize * 15.0,
                ema20 = analysis.entry ?: 1.0,
                ema50 = analysis.entry ?: 1.0,
                ema200 = analysis.entry ?: 1.0,
                rsi14 = 52.0,
                macdHistogram = 0.0002,
                volumeRatio = 1.2,
                sourceLabel = "Photo Scan",
                timestampMs = System.currentTimeMillis()
            )
            val result = masterAgent.processMarketCandidate(
                quote = quote,
                deviceId = _uiState.value.deviceId,
                source = "Photo Scan",
                visionOverride = analysis
            )
            _uiState.update {
                it.copy(
                    statusBanner = if (result.status == "APPROVED") {
                        "Photo Signal Approved: ${result.pair} ${result.direction}"
                    } else {
                        result.rejectionReason ?: "Photo Signal Rejected"
                    }
                )
            }
        }
    }

    fun savePhotoScanToJournal() {
        viewModelScope.launch(Dispatchers.IO) {
            val scan = _uiState.value.chartScan
            val analysis = scan.analysis ?: return@launch
            val gmt = SimpleDateFormat("yyyy-MM-dd HH:mm 'GMT'", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("GMT")
            }.format(Date())
            db.journalDao().upsert(
                JournalEntity(
                    id = UUID.randomUUID().toString(),
                    tradeId = null,
                    pair = analysis.pair,
                    direction = analysis.bias?.name ?: "STRUCTURE",
                    entry = analysis.entry ?: 0.0,
                    exitPrice = null,
                    sl = analysis.sl ?: 0.0,
                    tp1 = analysis.tp1 ?: 0.0,
                    tp2 = analysis.tp2 ?: 0.0,
                    lot = 0.0,
                    confidence = analysis.confidence,
                    score = analysis.score,
                    reasons = "${analysis.pattern} — ${analysis.reason}",
                    session = "Chart Scan",
                    news = "N/A",
                    slippage = 0.0,
                    commission = 0.0,
                    swap = 0.0,
                    result = "PHOTO_SCAN",
                    pnlNet = 0.0,
                    userNotes = analysis.warnings.joinToString("; "),
                    photoPath = scan.originalPath,
                    enhancedPhotoPath = scan.enhancedPath,
                    visionAnalysisJson = """{"engine":"${analysis.engine}","pattern":"${analysis.pattern}","confidence":${analysis.confidence}}""",
                    timestampGmt = gmt,
                    createdAtMs = System.currentTimeMillis()
                )
            )
            _uiState.update { it.copy(statusBanner = "Saved chart photo + analysis to Journal") }
        }
    }

    fun updateJournalNote(id: String, note: String) {
        viewModelScope.launch(Dispatchers.IO) { db.journalDao().updateNotes(id, note) }
    }

    fun runBacktest(pair: PairSymbol, startYear: Int, endYear: Int) {
        viewModelScope.launch(Dispatchers.Default) {
            val summary = masterAgent.runWalkForwardMonteCarlo(pair, startYear, endYear)
            _uiState.update { it.copy(backtestResult = summary) }
        }
    }

    fun updateRulesAndCredentials(
        pairsCsv: String,
        whatsAppNumber: String,
        killzoneEnabled: Boolean,
        cameraQuality: String,
        notifySignals: Boolean,
        notifyRejected: Boolean,
        notifyClosed: Boolean,
        notifyRisk: Boolean,
        openAiKey: String,
        finnhubKey: String,
        waToken: String,
        waPhoneId: String
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            prefs.setWhatsAppNumber(whatsAppNumber)
            prefs.setApiCredentials(openAiKey, finnhubKey, waToken, waPhoneId)
            whatsAppDispatcher.refreshConnectionStatus()

            val latest = db.configDao().getLatest()
            val nextVersion = (latest?.version ?: 0) + 1
            db.configDao().insert(
                ConfigVersionEntity(
                    version = nextVersion,
                    pairsCsv = pairsCsv,
                    whatsAppNumber = whatsAppNumber,
                    killzoneEnabled = killzoneEnabled,
                    fridayCloseEnabled = latest?.fridayCloseEnabled ?: true,
                    cameraQuality = cameraQuality,
                    notifySignals = notifySignals,
                    notifyRejected = notifyRejected,
                    notifyClosed = notifyClosed,
                    notifyRisk = notifyRisk,
                    sensitivityDeltaPct = latest?.sensitivityDeltaPct ?: 0,
                    systemLockStartMs = latest?.systemLockStartMs ?: System.currentTimeMillis(),
                    systemChangeUnlocked = latest?.systemChangeUnlocked ?: false,
                    createdAtMs = System.currentTimeMillis()
                )
            )
            _uiState.update {
                it.copy(
                    userWhatsApp = whatsAppNumber,
                    openAiKey = openAiKey,
                    finnhubKey = finnhubKey,
                    waToken = waToken,
                    waPhoneId = waPhoneId,
                    statusBanner = "Saved Config v$nextVersion"
                )
            }
        }
    }

    fun rollbackConfigVersion(version: Int) {
        viewModelScope.launch(Dispatchers.IO) {
            val target = db.configDao().getByVersion(version) ?: return@launch
            val latestVer = (db.configDao().getLatest()?.version ?: version) + 1
            db.configDao().insert(target.copy(version = latestVer, createdAtMs = System.currentTimeMillis()))
            _uiState.update { it.copy(statusBanner = "Rolled back to settings from v$version (saved as v$latestVer)") }
        }
    }

    fun processWhatsAppCommand(senderNumber: String, rawCommand: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val cmd = rawCommand.trim().uppercase()
            if (!whatsAppDispatcher.isAuthorizedCommandSender(senderNumber)) {
                whatsAppDispatcher.logUnauthorizedCommand(senderNumber, cmd)
                _uiState.update { it.copy(statusBanner = "Unauthorized sender $senderNumber ignored & audit-logged.") }
                return@launch
            }
            when (cmd) {
                "STOP" -> {
                    val closed = masterAgent.executeKillSwitch(actor = "WA:$senderNumber")
                    whatsAppDispatcher.enqueueMessage("APEX-7 PRO STOP executed: closed $closed trades, cancelled pending, robot paused.")
                }
                "START" -> {
                    val acct = _uiState.value.accounts.firstOrNull()
                    if (acct?.dayLocked == true || acct?.weekLocked == true || !_uiState.value.isLicenseValid) {
                        whatsAppDispatcher.enqueueMessage("APEX-7 PRO START blocked by Risk/License rules.")
                    } else {
                        prefs.setRobotPaused(false)
                        whatsAppDispatcher.enqueueMessage("APEX-7 PRO START: Robot resumed within rules.")
                    }
                }
                "PAUSE" -> {
                    prefs.setRobotPaused(true)
                    whatsAppDispatcher.enqueueMessage("APEX-7 PRO PAUSE: Robot paused, open trades kept with SL/TP.")
                }
                "STATUS" -> {
                    val acct = _uiState.value.accounts.firstOrNull()
                    val openCount = _uiState.value.trades.count { it.state != OrderState.CLOSED.name }
                    val msg = "STATUS: Bal $${"%.2f".format(acct?.balance ?: 0.0)} | Open $openCount/2 | DailyLoss ${"%.2f".format(acct?.dailyLossPct ?: 0.0)}% | ${_uiState.value.licenseHeaderBadge}"
                    whatsAppDispatcher.enqueueMessage(msg)
                }
                "CHANGE-SYSTEM" -> {
                    val latest = db.configDao().getLatest()
                    if (latest != null) {
                        db.configDao().insert(latest.copy(version = latest.version + 1, systemChangeUnlocked = true, createdAtMs = System.currentTimeMillis()))
                    }
                    whatsAppDispatcher.enqueueMessage("APEX-7 PRO: 90-day System Change unlocked by owner.")
                }
                else -> {
                    whatsAppDispatcher.enqueueMessage("Unknown command '$cmd'. Allowed: STOP, START, STATUS, PAUSE, CHANGE-SYSTEM")
                }
            }
            _uiState.update { it.copy(statusBanner = "Processed owner command: $cmd") }
        }
    }

    fun generateAdminKey(type: LicenseType, maxDevices: Int, allowLive: Boolean, maxAccounts: Int) {
        viewModelScope.launch(Dispatchers.IO) {
            if (_uiState.value.activeLicense?.isMaster != true) return@launch
            val (plain, _) = licenseEngine.generateKeyAsMaster(type, maxDevices, allowLive, maxAccounts)
            _uiState.update { it.copy(generatedMasterKeyPlain = plain) }
        }
    }

    fun revokeAdminKey(keyHash: String) {
        viewModelScope.launch(Dispatchers.IO) {
            if (_uiState.value.activeLicense?.isMaster != true) return@launch
            licenseEngine.revokeKeyAsMaster(keyHash)
        }
    }

    fun markAllNotificationsRead() {
        viewModelScope.launch(Dispatchers.IO) { db.notificationDao().markAllRead() }
    }

    fun clearStatusBanner() {
        _uiState.update { it.copy(statusBanner = null) }
    }

    override fun onCleared() {
        super.onCleared()
        webSocketClient.disconnect()
    }
}
