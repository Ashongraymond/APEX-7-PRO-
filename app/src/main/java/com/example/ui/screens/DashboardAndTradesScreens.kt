package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.TradeEntity
import com.example.data.model.OrderState
import com.example.ui.ApexUiState
import com.example.ui.components.DrawdownGaugeCanvas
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
fun DashboardScreen(
    state: ApexUiState,
    onOpenChartScan: () -> Unit,
    onOpenTrades: () -> Unit,
    onOpenBrokerLogin: () -> Unit
) {
    val acct = state.accounts.firstOrNull()
    val balance = acct?.balance ?: 10_000.0
    val equity = acct?.equity ?: balance
    val openTrades = state.trades.filter { it.state != OrderState.CLOSED.name }
    val closedTrades = state.trades.filter { it.state == OrderState.CLOSED.name }
    val todayPnl = state.trades.sumOf { it.pnlNet }
    val wins = closedTrades.count { it.pnlNet > 0.0 }
    val winRate = if (closedTrades.isNotEmpty()) (wins.toDouble() / closedTrades.size) * 100.0 else 0.0
    val grossProfit = closedTrades.filter { it.pnlNet > 0.0 }.sumOf { it.pnlNet }
    val grossLoss = kotlin.math.abs(closedTrades.filter { it.pnlNet < 0.0 }.sumOf { it.pnlNet })
    val profitFactor = if (grossLoss > 0.0) grossProfit / grossLoss else if (grossProfit > 0.0) 2.5 else 0.0
    val expectancy = if (closedTrades.isNotEmpty()) closedTrades.sumOf { it.pnlNet } / closedTrades.size else 0.0
    val drawdownPct = if (balance > 0.0 && equity < balance) ((balance - equity) / balance) * 100.0 else (acct?.dailyLossPct ?: 0.0)

    val equityPoints = remember(state.trades) {
        var running = 10_000.0
        val pts = mutableListOf(running)
        state.trades.sortedBy { it.openedAtMs }.forEach {
            running += it.pnlNet
            pts.add(running)
        }
        pts
    }
    val latestSignal = state.signals.firstOrNull()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            GlassCard(borderColor = ApexGold.copy(alpha = 0.45f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Account Equity", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                        Text(
                            "$${"%.2f".format(Locale.US, equity)}",
                            style = MaterialTheme.typography.displaySmall,
                            fontFamily = JetBrainsMonoFamily,
                            color = TextPrimary
                        )
                        Text(
                            "Balance: $${"%.2f".format(Locale.US, balance)}  •  Today P/L: ${if (todayPnl >= 0) "+" else ""}$${"%.2f".format(Locale.US, todayPnl)}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (todayPnl >= 0) NeonGreen else CrimsonRed
                        )
                    }
                    DrawdownGaugeCanvas(drawdownPct = drawdownPct)
                }

                Spacer(Modifier.height(12.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    KpiCell("Win Rate", "${"%.1f".format(winRate)}%", NeonGreen)
                    KpiCell("Open", "${openTrades.size}/2", ApexGold)
                    KpiCell("Today", "${acct?.tradesToday ?: 0}/3", TextPrimary)
                    KpiCell("Daily Loss", "${"%.1f".format(acct?.dailyLossPct ?: 0.0)}%/3%", TextSecondary)
                }
                Spacer(Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    KpiCell("Profit Factor", "${"%.2f".format(profitFactor)}", ApexGold)
                    KpiCell("Expectancy", "$${"%.2f".format(expectancy)}", if (expectancy >= 0) NeonGreen else CrimsonRed)
                    KpiCell("Broker", if (acct?.isConnected == true) "Connected" else "Standby", if (acct?.isConnected == true) NeonGreen else TextSecondary)
                }

                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = onOpenChartScan,
                        colors = ButtonDefaults.buttonColors(containerColor = ApexGold, contentColor = ObsidianBg),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("dashboard_scan_chart_button")
                    ) {
                        Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Scan Chart Photo", fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = onOpenBrokerLogin,
                        border = BorderStroke(1.dp, GlassBorder),
                        modifier = Modifier.height(48.dp).testTag("dashboard_broker_button")
                    ) {
                        Text("MT5 Setup", color = TextPrimary)
                    }
                }
            }
        }

        item {
            GlassCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.TrendingUp, contentDescription = null, tint = NeonGreen)
                    Spacer(Modifier.width(6.dp))
                    Text("Live Equity Curve", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                }
                Spacer(Modifier.height(8.dp))
                EquityCurveCanvas(points = equityPoints)
            }
        }

        item {
            GlassCard {
                Text("Live Agent Status (9 Agents + Master)", style = MaterialTheme.typography.titleMedium, color = ApexGold)
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    state.agents.forEach { agent ->
                        val activeColor = if (agent.isEnabled) NeonGreen else CrimsonRed
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = ObsidianBg,
                            border = BorderStroke(1.dp, activeColor.copy(alpha = 0.5f))
                        ) {
                            Column(modifier = Modifier.padding(10.dp).width(142.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(activeColor))
                                    Spacer(Modifier.width(6.dp))
                                    Text(agent.name, style = MaterialTheme.typography.labelMedium, color = TextPrimary, maxLines = 1)
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(agent.lastAction, style = MaterialTheme.typography.labelSmall, color = TextSecondary, maxLines = 2)
                            }
                        }
                    }
                }
            }
        }

        item {
            GlassCard {
                Text("Latest Signal", style = MaterialTheme.typography.titleMedium, color = ApexGold)
                Spacer(Modifier.height(6.dp))
                if (latestSignal == null) {
                    Text(
                        "No signals evaluated yet. Open Signals tab to evaluate live pairs or use Scan Chart Photo.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                } else {
                    val dirColor = if (latestSignal.direction == "BUY") NeonGreen else CrimsonRed
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${latestSignal.pair} ${latestSignal.direction}", style = MaterialTheme.typography.titleMedium, color = dirColor)
                        Text("Conf ${latestSignal.confidence}% • ${latestSignal.score}/13", style = MaterialTheme.typography.labelSmall, color = ApexGold)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Entry ${latestSignal.entry} | SL ${latestSignal.sl} | TP1 ${latestSignal.tp1} | TP2 ${latestSignal.tp2} | Net R:R 1:${latestSignal.netRr}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextPrimary
                    )
                    Text(
                        latestSignal.rejectionReason ?: latestSignal.reason,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (latestSignal.status == "APPROVED") NeonGreen else CrimsonRed
                    )
                }
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Recent Trades", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                OutlinedButton(onClick = onOpenTrades, border = BorderStroke(1.dp, GlassBorder)) {
                    Text("View All (${state.trades.size})", color = ApexGold)
                }
            }
        }

        if (state.trades.isEmpty()) {
            item {
                GlassCard {
                    Text("No trades recorded yet. Signals passing all 9 Agents appear here.", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                }
            }
        } else {
            items(state.trades.take(4), key = { it.id }) { trade ->
                CompactTradeRow(trade)
            }
        }
    }
}

@Composable
fun LiveTradesScreen(
    state: ApexUiState,
    onClose50: (String) -> Unit,
    onMoveBreakeven: (String) -> Unit,
    onCloseTrade: (String) -> Unit,
    onCloseAll: () -> Unit
) {
    val openCount = state.trades.count { it.state != OrderState.CLOSED.name }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Live Trades ($openCount Open)", style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
                    Text("PENDING -> PARTIAL -> FILLED -> MANAGED -> CLOSED", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                }
                Button(
                    onClick = onCloseAll,
                    enabled = openCount > 0,
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonRed),
                    modifier = Modifier.height(48.dp).testTag("close_all_trades_button")
                ) {
                    Text("Close All", fontWeight = FontWeight.Bold)
                }
            }
        }

        if (state.trades.isEmpty()) {
            item {
                GlassCard {
                    Text("No active or historical trades yet.", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                }
            }
        } else {
            items(state.trades, key = { it.id }) { trade ->
                var showLog by remember { mutableStateOf(false) }
                val dirColor = if (trade.direction == "BUY") NeonGreen else CrimsonRed
                val isOpen = trade.state != OrderState.CLOSED.name

                GlassCard(borderColor = if (isOpen) dirColor.copy(alpha = 0.45f) else GlassBorder) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(trade.pair, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Spacer(Modifier.width(8.dp))
                            Text(trade.direction, style = MaterialTheme.typography.labelMedium, color = dirColor, fontWeight = FontWeight.Bold)
                        }
                        Surface(
                            color = ObsidianBg,
                            border = BorderStroke(1.dp, ApexGold.copy(alpha = 0.5f)),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(trade.state, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp), style = MaterialTheme.typography.labelSmall, color = ApexGold)
                        }
                    }

                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Entry ${trade.entryPrice} | Cur ${trade.currentPrice} | Lot ${trade.remainingLot}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextPrimary
                    )
                    Text(
                        "SL ${trade.sl} | TP1 ${trade.tp1} | TP2 ${trade.tp2}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "P/L Net: ${if (trade.pnlNet >= 0) "+" else ""}$${"%.2f".format(Locale.US, trade.pnlNet)}",
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        color = if (trade.pnlNet >= 0) NeonGreen else CrimsonRed
                    )

                    if (isOpen) {
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { onClose50(trade.id) },
                                border = BorderStroke(1.dp, ApexGold),
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                Text("Close 50%", color = ApexGold, style = MaterialTheme.typography.labelMedium)
                            }
                            OutlinedButton(
                                onClick = { onMoveBreakeven(trade.id) },
                                border = BorderStroke(1.dp, NeonGreen),
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                Text("Breakeven", color = NeonGreen, style = MaterialTheme.typography.labelMedium)
                            }
                            Button(
                                onClick = { onCloseTrade(trade.id) },
                                colors = ButtonDefaults.buttonColors(containerColor = CrimsonRed),
                                modifier = Modifier.height(48.dp)
                            ) {
                                Text("Close", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }

                    Spacer(Modifier.height(6.dp))
                    OutlinedButton(
                        onClick = { showLog = !showLog },
                        border = BorderStroke(1.dp, GlassBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (showLog) "Hide Agent Log" else "Per-Trade Agent Log", color = TextSecondary)
                    }
                    if (showLog) {
                        Spacer(Modifier.height(6.dp))
                        Text(trade.agentLog, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactTradeRow(trade: TradeEntity) {
    val isBuy = trade.direction == "BUY"
    GlassCard {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column {
                Text("${trade.pair} • ${trade.direction} (${trade.state})", style = MaterialTheme.typography.titleMedium, color = if (isBuy) NeonGreen else CrimsonRed)
                Text("Entry ${trade.entryPrice} | SL ${trade.sl} | Lot ${trade.remainingLot}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            }
            Text(
                "${if (trade.pnlNet >= 0) "+" else ""}$${"%.2f".format(Locale.US, trade.pnlNet)}",
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                color = if (trade.pnlNet >= 0) NeonGreen else CrimsonRed
            )
        }
    }
}

@Composable
private fun KpiCell(label: String, value: String, color: Color) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        Text(value, fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold, color = color)
    }
}
