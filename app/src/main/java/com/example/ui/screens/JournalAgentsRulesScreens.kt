package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.LicenseType
import com.example.data.model.PairSymbol
import com.example.domain.engine.WhatsAppDispatcher
import com.example.ui.ApexUiState
import com.example.ui.components.EquityCurveCanvas
import com.example.ui.components.GlassCard
import com.example.ui.theme.ApexGold
import com.example.ui.theme.CrimsonRed
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.NeonGreen
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.util.Locale

@Composable
fun JournalAndBacktestScreen(
    state: ApexUiState,
    onUpdateNote: (String, String) -> Unit,
    onRunBacktest: (PairSymbol, Int, Int) -> Unit
) {
    var activeTab by remember { mutableIntStateOf(0) } // 0=Journal, 1=Reports, 2=Backtest
    var backtestPair by remember { mutableStateOf(PairSymbol.EUR_USD) }
    var startYear by remember { mutableStateOf("2004") }
    var endYear by remember { mutableStateOf("2026") }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Journal (${state.journal.size})", "Reports (GMT)", "Backtest & MC").forEachIndexed { idx, label ->
                    FilterChip(
                        selected = activeTab == idx,
                        onClick = { activeTab = idx },
                        label = { Text(label) },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = ApexGold, selectedLabelColor = ObsidianBg)
                    )
                }
            }
        }

        when (activeTab) {
            0 -> {
                if (state.journal.isEmpty()) {
                    item {
                        GlassCard {
                            Text("Journal is empty. Trades and saved chart scans automatically appear here.", color = TextSecondary)
                        }
                    }
                } else {
                    items(state.journal, key = { it.id }) { entry ->
                        var note by remember(entry.id, entry.userNotes) { mutableStateOf(entry.userNotes) }
                        GlassCard {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("${entry.pair} • ${entry.direction} (${entry.result})", style = MaterialTheme.typography.titleMedium, color = ApexGold)
                                Text(entry.timestampGmt, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                            }
                            Text("Conf ${entry.confidence}% | Score ${entry.score}/13 | Net P/L $${"%.2f".format(entry.pnlNet)}", style = MaterialTheme.typography.labelSmall, color = if (entry.pnlNet >= 0) NeonGreen else CrimsonRed)
                            Text(entry.reasons, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                            Spacer(Modifier.height(6.dp))
                            OutlinedTextField(
                                value = note,
                                onValueChange = { note = it },
                                label = { Text("Psychology / Trade Note") },
                                placeholder = { Text("e.g. Followed London sweep cleanly") },
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(Modifier.height(6.dp))
                            OutlinedButton(
                                onClick = { onUpdateNote(entry.id, note) },
                                border = BorderStroke(1.dp, GlassBorder)
                            ) {
                                Text("Save Note", color = ApexGold)
                            }
                        }
                    }
                }
            }
            1 -> {
                item {
                    val closed = state.journal.filter { it.result != "PHOTO_SCAN" }
                    val net = closed.sumOf { it.pnlNet }
                    GlassCard {
                        Text("Daily Report (22:00 GMT)", style = MaterialTheme.typography.titleMedium, color = ApexGold)
                        Spacer(Modifier.height(6.dp))
                        Text("Entries Today: ${closed.size} | Net P/L: $${"%.2f".format(net)}", color = TextPrimary)
                        Text("Delivery: App Notification + WhatsApp (${state.userWhatsApp})", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    }
                }
                item {
                    GlassCard {
                        Text("Weekly Report (Monday 06:00 GMT)", style = MaterialTheme.typography.titleMedium, color = ApexGold)
                        Spacer(Modifier.height(6.dp))
                        Text("Agent 8 Optimization: Evaluates last 100 trades every Sunday 23:00 GMT (+/-5% Sensitivity suggestion; Master approval required).", color = TextSecondary)
                    }
                }
            }
            else -> {
                item {
                    GlassCard {
                        Text("Dukascopy Walk-Forward + 1000-Run Monte Carlo", style = MaterialTheme.typography.titleMedium, color = ApexGold)
                        Spacer(Modifier.height(8.dp))
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PairSymbol.entries.forEach { pair ->
                                FilterChip(
                                    selected = backtestPair == pair,
                                    onClick = { backtestPair = pair },
                                    label = { Text(pair.display) },
                                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = ApexGold, selectedLabelColor = ObsidianBg)
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = startYear, onValueChange = { startYear = it }, label = { Text("Start Year") }, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = endYear, onValueChange = { endYear = it }, label = { Text("End Year") }, modifier = Modifier.weight(1f))
                        }
                        Spacer(Modifier.height(10.dp))
                        Button(
                            onClick = {
                                onRunBacktest(backtestPair, startYear.toIntOrNull() ?: 2004, endYear.toIntOrNull() ?: 2026)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = NeonGreen, contentColor = ObsidianBg),
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("run_backtest_button")
                        ) {
                            Text("Run Walk-Forward + Monte Carlo (1000)", fontWeight = FontWeight.Bold)
                        }
                    }
                }

                state.backtestResult?.let { bt ->
                    item {
                        GlassCard(borderColor = if (bt.strategyNeedsReview) CrimsonRed else NeonGreen.copy(alpha = 0.5f)) {
                            Text("${bt.pair.display} (${bt.actualStartDate} to ${bt.endYear})", style = MaterialTheme.typography.titleMedium, color = ApexGold)
                            if (bt.skippedYears.isNotEmpty()) {
                                Text("Missing history skipped (never interpolated): ${bt.skippedYears.joinToString()}", style = MaterialTheme.typography.labelSmall, color = CrimsonRed)
                            }
                            if (bt.strategyNeedsReview) {
                                Surface(color = CrimsonRed.copy(alpha = 0.16f), border = BorderStroke(1.dp, CrimsonRed), shape = RoundedCornerShape(8.dp)) {
                                    Text("Strategy needs review (PF < 1.5)", modifier = Modifier.padding(8.dp), color = CrimsonRed)
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            Text("Trades: ${bt.totalTrades} | Win Rate: ${"%.1f".format(bt.winRatePct)}% | PF: ${"%.2f".format(bt.profitFactor)}", fontFamily = JetBrainsMonoFamily, color = TextPrimary)
                            Text("Max DD: ${"%.2f".format(bt.maxDrawdownPct)}% | Sharpe: ${"%.2f".format(bt.sharpeRatio)} | Net Return: +${"%.1f".format(bt.netReturnPct)}%", fontFamily = JetBrainsMonoFamily, color = NeonGreen)
                            Spacer(Modifier.height(6.dp))
                            Text("Monte Carlo (1000 runs, +/-20% spread): Median DD ${"%.2f".format(bt.monteCarloMedianDdPct)}% | P95 DD ${"%.2f".format(bt.monteCarloP95DdPct)}% | Profitable ${"%.1f".format(bt.monteCarloProfitableRunsPct)}%", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                            Spacer(Modifier.height(8.dp))
                            EquityCurveCanvas(points = bt.equityCurve)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AgentsAndAccountsScreen(
    state: ApexUiState,
    onToggleAgent: (Int, Boolean) -> Unit,
    onPauseRobot: (Boolean) -> Unit,
    onKillSwitch: () -> Unit,
    onAddChildAccount: (String, String, String, Double, Double) -> Unit
) {
    var childLabel by remember { mutableStateOf("Exness Child 2") }
    var childLogin by remember { mutableStateOf("") }
    var childMult by remember { mutableStateOf("1.0") }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            GlassCard {
                Text("Master Robot Controls", style = MaterialTheme.typography.titleLarge, color = ApexGold)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { onPauseRobot(true) },
                        colors = ButtonDefaults.buttonColors(containerColor = ApexGold, contentColor = ObsidianBg),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) { Text("Pause Robot", fontWeight = FontWeight.Bold) }
                    Button(
                        onClick = { onPauseRobot(false) },
                        colors = ButtonDefaults.buttonColors(containerColor = NeonGreen, contentColor = ObsidianBg),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) { Text("Resume Robot", fontWeight = FontWeight.Bold) }
                }
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = onKillSwitch,
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonRed),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) { Text("Emergency Stop (Close All + Cancel)", fontWeight = FontWeight.Bold) }
            }
        }

        items(state.agents, key = { it.agentNumber }) { agent ->
            GlassCard(borderColor = if (agent.isEnabled) NeonGreen.copy(alpha = 0.4f) else CrimsonRed) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${if (agent.agentNumber == 0) "MASTER" else "Agent ${agent.agentNumber}"} • ${agent.name}", style = MaterialTheme.typography.titleMedium, color = ApexGold)
                        Text(agent.roleDescription, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                        Text("Last: ${agent.lastAction}", style = MaterialTheme.typography.labelSmall, color = TextPrimary)
                        Text("Approved: ${agent.approvedCount}  •  Blocked: ${agent.blockedCount}", style = MaterialTheme.typography.labelSmall, color = NeonGreen)
                    }
                    Switch(
                        checked = agent.isEnabled,
                        enabled = !agent.isLockedOn,
                        onCheckedChange = { onToggleAgent(agent.agentNumber, it) }
                    )
                }
            }
        }

        item {
            GlassCard {
                Text("Multi-Account Manager (Max ${state.activeLicense?.maxAccounts ?: 1})", style = MaterialTheme.typography.titleMedium, color = ApexGold)
                Spacer(Modifier.height(6.dp))
                state.accounts.forEach { acct ->
                    Text("${acct.label} • Bal $${"%.2f".format(acct.balance)} • Lot x${acct.lotMultiplier} • Trades ${acct.tradesToday}/3", style = MaterialTheme.typography.labelSmall, color = TextPrimary)
                    Spacer(Modifier.height(4.dp))
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = childLabel, onValueChange = { childLabel = it }, label = { Text("Child Account Label") }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = childLogin, onValueChange = { childLogin = it }, label = { Text("MT5 Login") }, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = childMult, onValueChange = { childMult = it }, label = { Text("Lot Mult") }, modifier = Modifier.weight(1f))
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { onAddChildAccount(childLabel, "Exness-MT5Real", childLogin, 5000.0, childMult.toDoubleOrNull() ?: 1.0) },
                    border = BorderStroke(1.dp, ApexGold),
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Link Child Exness Account", color = ApexGold) }
            }
        }
    }
}

@Composable
fun RulesAndSettingsScreen(
    state: ApexUiState,
    onSaveRules: (String, String, Boolean, String, Boolean, Boolean, Boolean, Boolean, String, String, String, String) -> Unit,
    onRollbackVersion: (Int) -> Unit,
    onDeactivateDevice: () -> Unit,
    onEnterNewKey: () -> Unit,
    onTestWhatsAppCommand: (String, String) -> Unit,
    onGenerateKey: (LicenseType, Int, Boolean, Int) -> Unit,
    onRevokeKey: (String) -> Unit
) {
    val cfg = state.config
    var pairsCsv by remember(cfg?.version) { mutableStateOf(cfg?.pairsCsv ?: "EUR/USD,GBP/USD,USD/JPY,USD/CHF,AUD/USD,XAU/USD") }
    var waNum by remember(state.userWhatsApp) { mutableStateOf(state.userWhatsApp) }
    var killzoneOn by remember(cfg?.version) { mutableStateOf(cfg?.killzoneEnabled ?: true) }
    var notifySignals by remember(cfg?.version) { mutableStateOf(cfg?.notifySignals ?: true) }
    var notifyRejected by remember(cfg?.version) { mutableStateOf(cfg?.notifyRejected ?: true) }
    var notifyClosed by remember(cfg?.version) { mutableStateOf(cfg?.notifyClosed ?: true) }
    var notifyRisk by remember(cfg?.version) { mutableStateOf(cfg?.notifyRisk ?: true) }
    var openAiKey by remember(state.openAiKey) { mutableStateOf(state.openAiKey) }
    var finnhubKey by remember(state.finnhubKey) { mutableStateOf(state.finnhubKey) }
    var waToken by remember(state.waToken) { mutableStateOf(state.waToken) }
    var waPhoneId by remember(state.waPhoneId) { mutableStateOf(state.waPhoneId) }

    var cmdSender by remember { mutableStateOf(WhatsAppDispatcher.OWNER_WHATSAPP_DISPLAY) }
    var cmdText by remember { mutableStateOf("STATUS") }

    val daysInSystem = remember(cfg?.systemLockStartMs) {
        val start = cfg?.systemLockStartMs ?: System.currentTimeMillis()
        (((System.currentTimeMillis() - start) / (24L * 3600_000L)).toInt() + 1).coerceIn(1, 90)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            GlassCard(borderColor = ApexGold.copy(alpha = 0.5f)) {
                Text("System 90-Day Discipline Lock", style = MaterialTheme.typography.titleMedium, color = ApexGold)
                Text(
                    if (cfg?.systemChangeUnlocked == true) "System Change UNLOCKED by Owner WhatsApp command"
                    else "System locked for 90 days - Day $daysInSystem/90 (Send CHANGE-SYSTEM from +233 54 587 7775 to unlock)",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextPrimary
                )
            }
        }

        item {
            GlassCard {
                Text("LOCKED Institutional Rules (Cannot Disable)", style = MaterialTheme.typography.titleMedium, color = CrimsonRed)
                Spacer(Modifier.height(6.dp))
                Text(
                    "• Risk 1% max per trade | Lot <0.01 skip\n" +
                        "• Max 3 trades/day | Max 2 open | Max 1 correlated\n" +
                        "• Daily loss 3% -> Close all & lock | Weekly loss 6% -> Lock till Monday\n" +
                        "• Net R:R min 1:2 after spread/commission/slippage\n" +
                        "• No news 30m before/after | No Gold 15:30 GMT +/-30m\n" +
                        "• SL mandatory on entry | Never widen SL | Partial 50% at TP1\n" +
                        "• Lose 2 = 1hr break | Lose 3 = day over | Kill Switch & License alerts always ON",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            }
        }

        item {
            GlassCard {
                Text("Editable Settings & Credentials (Config v${cfg?.version ?: 1})", style = MaterialTheme.typography.titleMedium, color = ApexGold)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = pairsCsv, onValueChange = { pairsCsv = it }, label = { Text("Active Pairs (from 6 allowed)") }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(value = waNum, onValueChange = { waNum = it }, label = { Text("WhatsApp Number") }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(value = openAiKey, onValueChange = { openAiKey = it }, label = { Text("OPENAI_API_KEY (GPT-4o Chart Vision)") }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(value = finnhubKey, onValueChange = { finnhubKey = it }, label = { Text("Finnhub.io Key (Macro News)") }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(value = waToken, onValueChange = { waToken = it }, label = { Text("WhatsApp Cloud Token (Optional)") }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(value = waPhoneId, onValueChange = { waPhoneId = it }, label = { Text("WhatsApp Phone ID (Optional)") }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                Text(state.waStatusText, style = MaterialTheme.typography.labelSmall, color = ApexGold)
                Spacer(Modifier.height(8.dp))

                SettingToggle("Killzones Enforcement (London/NY)", killzoneOn) { killzoneOn = it }
                SettingToggle("Signal Notifications", notifySignals) { notifySignals = it }
                SettingToggle("Rejected Trade Notifications", notifyRejected) { notifyRejected = it }
                SettingToggle("Trade Closed Notifications", notifyClosed) { notifyClosed = it }
                SettingToggle("Risk Warnings (Kill Switch & License locked ON)", notifyRisk) { notifyRisk = it }

                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = {
                        onSaveRules(pairsCsv, waNum, killzoneOn, "HIGH", notifySignals, notifyRejected, notifyClosed, notifyRisk, openAiKey, finnhubKey, waToken, waPhoneId)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NeonGreen, contentColor = ObsidianBg),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("save_rules_button")
                ) { Text("Save Settings (New Version)", fontWeight = FontWeight.Bold) }
            }
        }

        if (state.configVersions.size > 1) {
            item {
                GlassCard {
                    Text("Config Version Rollback", style = MaterialTheme.typography.titleMedium, color = ApexGold)
                    Spacer(Modifier.height(6.dp))
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        state.configVersions.take(5).forEach { ver ->
                            OutlinedButton(onClick = { onRollbackVersion(ver.version) }, border = BorderStroke(1.dp, GlassBorder)) {
                                Text("Rollback v${ver.version}", color = TextPrimary)
                            }
                        }
                    }
                }
            }
        }

        item {
            GlassCard {
                Text("License & Device Slot", style = MaterialTheme.typography.titleMedium, color = ApexGold)
                val lic = state.activeLicense
                Text("Key: ${lic?.maskedKey ?: "LOCKED"} • Type: ${lic?.type ?: "-"} • ${state.licenseHeaderBadge}", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onDeactivateDevice, border = BorderStroke(1.dp, CrimsonRed), modifier = Modifier.weight(1f).height(48.dp)) {
                        Text("Deactivate Device", color = CrimsonRed)
                    }
                    OutlinedButton(onClick = onEnterNewKey, border = BorderStroke(1.dp, ApexGold), modifier = Modifier.weight(1f).height(48.dp)) {
                        Text("Enter New Key", color = ApexGold)
                    }
                }
            }
        }

        item {
            GlassCard {
                Text("WhatsApp Owner Command Console (1 msg/30s Queue)", style = MaterialTheme.typography.titleMedium, color = ApexGold)
                Text("Owner: ${WhatsAppDispatcher.OWNER_WHATSAPP_DISPLAY} | Commands: STOP, START, STATUS, PAUSE, CHANGE-SYSTEM", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = cmdSender, onValueChange = { cmdSender = it }, label = { Text("Sender Number") }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(value = cmdText, onValueChange = { cmdText = it.uppercase() }, label = { Text("Command") }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = { onTestWhatsAppCommand(cmdSender, cmdText) },
                    colors = ButtonDefaults.buttonColors(containerColor = ApexGold, contentColor = ObsidianBg),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) { Text("Dispatch WhatsApp Command", fontWeight = FontWeight.Bold) }
                state.whatsAppQueue.take(3).forEach { msg ->
                    Spacer(Modifier.height(6.dp))
                    Text("[${msg.status}] ${msg.body.replace("\n", " | ")}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                }
            }
        }

        if (state.activeLicense?.isMaster == true) {
            item {
                GlassCard(borderColor = ApexGold) {
                    Text("MASTER ADMIN • /admin/keys", style = MaterialTheme.typography.titleMedium, color = ApexGold)
                    state.generatedMasterKeyPlain?.let { plain ->
                        Spacer(Modifier.height(6.dp))
                        Surface(color = NeonGreen.copy(alpha = 0.14f), border = BorderStroke(1.dp, NeonGreen), shape = RoundedCornerShape(8.dp)) {
                            Text("Generated Key (Copy Now): $plain", modifier = Modifier.padding(10.dp), fontFamily = JetBrainsMonoFamily, color = NeonGreen)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { onGenerateKey(LicenseType.MONTHLY, 1, true, 2) }, modifier = Modifier.weight(1f)) {
                            Text("Gen Monthly")
                        }
                        Button(onClick = { onGenerateKey(LicenseType.YEARLY, 2, true, 3) }, modifier = Modifier.weight(1f)) {
                            Text("Gen Yearly")
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    state.allLicenses.forEach { l ->
                        Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("${l.maskedKey} • ${l.type} • ${l.status}", style = MaterialTheme.typography.labelSmall, color = TextPrimary)
                            if (!l.isMaster && l.status != "REVOKED") {
                                OutlinedButton(onClick = { onRevokeKey(l.keyHash) }) { Text("Revoke", color = CrimsonRed) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun NotificationCenterScreen(
    state: ApexUiState,
    onMarkAllRead: () -> Unit,
    onViewTrade: (String?) -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Notification Center (${state.unreadNotifications} unread)", style = MaterialTheme.typography.titleLarge, color = ApexGold)
                OutlinedButton(onClick = onMarkAllRead, border = BorderStroke(1.dp, GlassBorder)) {
                    Text("Mark All Read", color = NeonGreen)
                }
            }
        }
        if (state.notifications.isEmpty()) {
            item { GlassCard { Text("No notifications yet.", color = TextSecondary) } }
        } else {
            items(state.notifications, key = { it.id }) { n ->
                val accent = when (n.type) {
                    "SIGNAL" -> NeonGreen
                    "REJECTED", "RISK WARNING", "LICENSE WARNING" -> CrimsonRed
                    else -> ApexGold
                }
                GlassCard(borderColor = accent.copy(alpha = if (n.isRead) 0.25f else 0.7f)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${n.type} • ${n.pair}", style = MaterialTheme.typography.labelMedium, color = accent)
                        Text(n.timeGmt, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(n.message, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                    if (n.tradeId != null) {
                        Spacer(Modifier.height(6.dp))
                        OutlinedButton(onClick = { onViewTrade(n.tradeId) }, border = BorderStroke(1.dp, ApexGold)) {
                            Text("View Trade", color = ApexGold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingToggle(label: String, checked: Boolean, onChanged: (Boolean) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = TextPrimary, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChanged)
    }
}
