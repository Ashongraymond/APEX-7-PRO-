package com.example.data.model

enum class CorrelationGroup {
    EUR_GBP_AUD,
    JPY_CHF,
    XAU_SOLO
}

enum class PairSymbol(
    val display: String,
    val raw: String,
    val pipSize: Double,
    val tickValuePerLot: Double,
    val maxSpreadPoints: Int,
    val scalpSpreadPoints: Int,
    val atrMultiplier: Double,
    val commissionPerLot: Double,
    val correlationGroup: CorrelationGroup,
    val dukascopyStartYear: Int
) {
    EUR_USD("EUR/USD", "EURUSD", 0.0001, 10.0, 20, 15, 1.5, 7.0, CorrelationGroup.EUR_GBP_AUD, 2004),
    GBP_USD("GBP/USD", "GBPUSD", 0.0001, 10.0, 20, 15, 1.5, 7.0, CorrelationGroup.EUR_GBP_AUD, 2004),
    USD_JPY("USD/JPY", "USDJPY", 0.01, 9.1, 20, 15, 1.5, 7.0, CorrelationGroup.JPY_CHF, 2004),
    USD_CHF("USD/CHF", "USDCHF", 0.0001, 11.2, 20, 15, 1.5, 7.0, CorrelationGroup.JPY_CHF, 2004),
    AUD_USD("AUD/USD", "AUDUSD", 0.0001, 10.0, 20, 15, 1.5, 7.0, CorrelationGroup.EUR_GBP_AUD, 2004),
    XAU_USD("XAU/USD", "XAUUSD", 0.1, 10.0, 35, 30, 1.8, 9.0, CorrelationGroup.XAU_SOLO, 2009);

    companion object {
        fun fromString(value: String): PairSymbol? {
            val normalized = value.uppercase().replace("/", "").trim()
            return entries.firstOrNull { it.raw == normalized }
        }
    }
}

enum class LicenseType(val label: String) {
    TRIAL_7D("TRIAL-7D"),
    MONTHLY("MONTHLY"),
    YEARLY("YEARLY"),
    LIFETIME("LIFETIME")
}

enum class LicenseStatus {
    UNUSED,
    ACTIVE,
    EXPIRED,
    REVOKED
}

enum class TradingMode {
    PAPER,
    LIVE
}

enum class TradeDirection {
    BUY,
    SELL
}

enum class OrderState {
    PENDING,
    PARTIAL,
    FILLED,
    MANAGED,
    CLOSED
}

enum class SignalStatus {
    APPROVED,
    REJECTED,
    BLOCKED
}

enum class NotificationType(val label: String) {
    SIGNAL("SIGNAL"),
    REJECTED("REJECTED"),
    TRADE_CLOSED("TRADE CLOSED"),
    RISK_WARNING("RISK WARNING"),
    LICENSE_WARNING("LICENSE WARNING")
}

data class StrategyEvaluation(
    val number: Int,
    val name: String,
    val vote: Int, // +1, -1, 0
    val reason: String
)

data class MarketQuote(
    val pair: PairSymbol,
    val bid: Double,
    val ask: Double,
    val spreadPoints: Int,
    val commissionPerLot: Double,
    val atr14: Double,
    val ema20: Double,
    val ema50: Double,
    val ema200: Double,
    val rsi14: Double,
    val macdHistogram: Double,
    val volumeRatio: Double,
    val sourceLabel: String,
    val timestampMs: Long
) {
    val mid: Double get() = (bid + ask) / 2.0
}

data class ChartVisionResult(
    val pair: String,
    val timeframe: String,
    val detectedPrice: Double?,
    val livePrice: Double?,
    val trend: String,
    val pattern: String,
    val keyLevels: List<Double>,
    val bias: TradeDirection?,
    val entry: Double?,
    val sl: Double?,
    val tp1: Double?,
    val tp2: Double?,
    val confidence: Int,
    val score: Int,
    val netRr: Double,
    val reason: String,
    val warnings: List<String>,
    val isOutdated: Boolean,
    val priceUnreadable: Boolean,
    val engine: String,
    val errorMessage: String? = null
)

data class BacktestSummary(
    val pair: PairSymbol,
    val startYear: Int,
    val endYear: Int,
    val actualStartDate: String,
    val skippedYears: List<Int>,
    val totalTrades: Int,
    val winRatePct: Double,
    val profitFactor: Double,
    val maxDrawdownPct: Double,
    val sharpeRatio: Double,
    val netReturnPct: Double,
    val monteCarloMedianDdPct: Double,
    val monteCarloP95DdPct: Double,
    val monteCarloProfitableRunsPct: Double,
    val equityCurve: List<Double>,
    val strategyNeedsReview: Boolean
)

data class WhatsAppMessageItem(
    val id: String,
    val recipient: String,
    val body: String,
    val status: String,
    val createdAtMs: Long,
    val sentAtMs: Long? = null
)
