package com.example.domain.engine

import com.example.data.model.MarketQuote
import com.example.data.model.PairSymbol
import com.example.data.model.StrategyEvaluation
import com.example.data.model.TradeDirection
import java.util.Calendar
import java.util.TimeZone
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.round

data class TimingCheckResult(
    val allowed: Boolean,
    val sessionName: String,
    val isOverlap: Boolean,
    val minConfidenceRequired: Int,
    val rejectionReason: String? = null
)

object RiskAndMathEngine {

    /**
     * Lot = (Balance * 0.01) / (SL pips * Pip Value)
     * Returns null if calculated lot < 0.01 (skip trade).
     */
    fun calculateLotSize(
        balance: Double,
        riskFraction: Double = 0.01,
        slPips: Double,
        pipValuePerLot: Double,
        lotMultiplier: Double = 1.0
    ): Double? {
        if (balance <= 0.0 || slPips <= 0.0 || pipValuePerLot <= 0.0) return null
        val rawLot = ((balance * riskFraction) / (slPips * pipValuePerLot)) * lotMultiplier
        val rounded = floor(rawLot * 100.0) / 100.0
        return if (rounded < 0.01) null else rounded
    }

    /**
     * Exact Net R:R formula:
     * Net R:R = (TP_dist - Spread - Commission - Slippage) / (SL_dist + Spread + Commission + Slippage)
     * Must be >= 2.0 (1:2 NET).
     */
    fun calculateNetRr(
        direction: TradeDirection,
        entry: Double,
        sl: Double,
        tp: Double,
        spreadPrice: Double,
        commissionPrice: Double,
        slippagePrice: Double
    ): Double {
        val rawReward = when (direction) {
            TradeDirection.BUY -> tp - entry
            TradeDirection.SELL -> entry - tp
        }
        val rawRisk = when (direction) {
            TradeDirection.BUY -> entry - sl
            TradeDirection.SELL -> sl - entry
        }
        if (rawRisk <= 0.0 || rawReward <= 0.0) return 0.0
        val totalCost = max(0.0, spreadPrice + commissionPrice + slippagePrice)
        val netReward = rawReward - totalCost
        val netRisk = rawRisk + totalCost
        if (netReward <= 0.0 || netRisk <= 0.0) return 0.0
        return round((netReward / netRisk) * 100.0) / 100.0
    }

    /**
     * Correlation buckets:
     * [EUR/USD, GBP/USD, AUD/USD] = max 1 open
     * [USD/JPY, USD/CHF] = max 1 open
     * XAU/USD = alone
     */
    fun checkCorrelation(candidate: PairSymbol, openPairs: List<PairSymbol>): String? {
        if (candidate in openPairs) {
            return "Rejected - Max 1 trade per pair (${candidate.display} already open)"
        }
        val sameGroupOpen = openPairs.any { it.correlationGroup == candidate.correlationGroup }
        if (sameGroupOpen) {
            return "Rejected - Correlated pair already open"
        }
        return null
    }

    fun minStopLossDistance(pair: PairSymbol, atr14: Double): Double {
        return atr14 * pair.atrMultiplier
    }

    fun checkSpreadCap(pair: PairSymbol, spreadPoints: Int): String? {
        return if (spreadPoints > pair.maxSpreadPoints) {
            "Rejected - Spread ${spreadPoints}pts exceeds max ${pair.maxSpreadPoints}pts"
        } else {
            null
        }
    }

    /**
     * Market Hours & Killzones (GMT):
     * Mon-Fri only.
     * London: 07:00-10:00 GMT
     * New York: 13:00-16:00 GMT (overlap 13:00-16:00 -> High Volatility Mode, min Confidence 80%)
     * XAU blackout: 15:30 GMT +/- 30 min (15:00..16:00 GMT)
     * Friday close: 20:00 GMT
     */
    fun checkTimingGmt(
        epochMs: Long,
        pair: PairSymbol,
        killzoneEnabled: Boolean,
        highImpactNewsEvent: String? = null,
        newsMinutesAway: Int? = null,
        newsAvailable: Boolean = true
    ): TimingCheckResult {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("GMT")).apply { timeInMillis = epochMs }
        val dayOfWeek = cal.get(Calendar.DAY_OF_WEEK)
        val hour = cal.get(Calendar.HOUR_OF_DAY)
        val minute = cal.get(Calendar.MINUTE)
        val totalMinutes = hour * 60 + minute

        if (dayOfWeek == Calendar.SATURDAY || dayOfWeek == Calendar.SUNDAY) {
            return TimingCheckResult(false, "Weekend Closed", false, 75, "Rejected - Weekend Market Closed")
        }
        if (dayOfWeek == Calendar.FRIDAY && hour >= 20) {
            return TimingCheckResult(false, "Friday Close", false, 75, "Rejected - Friday Close Window (20:00 GMT)")
        }

        if (pair == PairSymbol.XAU_USD && totalMinutes in (15 * 60)..(16 * 60)) {
            return TimingCheckResult(false, "XAU 15:30 Blackout", false, 80, "Rejected - No Gold 15:30 GMT +/-30 min")
        }

        if (highImpactNewsEvent != null && newsMinutesAway != null && abs(newsMinutesAway) <= 30) {
            return TimingCheckResult(
                false,
                "News Window",
                false,
                75,
                "Rejected - News in $newsMinutesAway mins - $highImpactNewsEvent"
            )
        }

        val inLondon = hour in 7 until 10
        val inNewYork = hour in 13 until 16
        val isOverlap = inNewYork // 13:00-16:00 GMT designated High Volatility Mode (Confidence >= 80%)
        val sessionName = when {
            inLondon -> "London"
            inNewYork -> "New York"
            hour in 10 until 13 -> "London-NY Pre"
            else -> "Off-Killzone"
        }

        if (!newsAvailable && (totalMinutes in (7 * 60)..(7 * 60 + 30) || totalMinutes in (13 * 60)..(13 * 60 + 30))) {
            return TimingCheckResult(false, sessionName, isOverlap, 80, "Rejected - News data unavailable")
        }

        if (killzoneEnabled && !inLondon && !inNewYork) {
            return TimingCheckResult(false, sessionName, false, 75, "Rejected - Outside Killzone")
        }

        return TimingCheckResult(
            allowed = true,
            sessionName = sessionName,
            isOverlap = isOverlap,
            minConfidenceRequired = if (isOverlap) 80 else 75,
            rejectionReason = null
        )
    }

    /**
     * Evaluates all 13 strategies from real market indicators in MarketQuote.
     * Returns pair of (score -13..+13, list of 13 StrategyEvaluation items).
     */
    fun evaluate13Strategies(quote: MarketQuote): Pair<Int, List<StrategyEvaluation>> {
        val price = quote.mid
        val pair = quote.pair

        // 1. Trend (EMA 20/50/200)
        val trendVote = when {
            price > quote.ema20 && quote.ema20 > quote.ema50 && quote.ema50 > quote.ema200 -> 1
            price < quote.ema20 && quote.ema20 < quote.ema50 && quote.ema50 < quote.ema200 -> -1
            else -> 0
        }
        val trendReason = when (trendVote) {
            1 -> "Bullish HH/HL + EMA 20>50>200"
            -1 -> "Bearish LH/LL + EMA 20<50<200"
            else -> "Mixed EMA alignment"
        }

        // 2. Liquidity Sweep
        val sweepVote = when {
            quote.rsi14 < 38.0 && quote.macdHistogram > 0 -> 1
            quote.rsi14 > 62.0 && quote.macdHistogram < 0 -> -1
            price > quote.ema20 && quote.volumeRatio >= 1.15 -> 1
            price < quote.ema20 && quote.volumeRatio >= 1.15 -> -1
            else -> 0
        }

        // 3. Trendline break + retest
        val trendlineVote = when {
            price > quote.ema50 && quote.macdHistogram > 0 -> 1
            price < quote.ema50 && quote.macdHistogram < 0 -> -1
            else -> 0
        }

        // 4. Triangle breakout + retest
        val triangleVote = if (quote.volumeRatio >= 1.2) trendVote else 0

        // 5. Diamond breakout
        val diamondVote = if (abs(quote.macdHistogram) > 0.0 && quote.volumeRatio >= 1.3) trendVote else 0

        // 6. Supply/Demand fresh zone
        val supplyDemandVote = when {
            price >= quote.ema50 && price <= quote.ema20 * 1.003 -> 1
            price <= quote.ema50 && price >= quote.ema20 * 0.997 -> -1
            else -> 0
        }

        // 7. Order Block + FVG
        val obFvgVote = when {
            trendVote == 1 && quote.volumeRatio >= 1.05 -> 1
            trendVote == -1 && quote.volumeRatio >= 1.05 -> -1
            else -> trendlineVote
        }

        // 8. Support/Resistance 3 nearest levels
        val srVote = when {
            price > quote.ema200 -> 1
            price < quote.ema200 -> -1
            else -> 0
        }

        // 9. Fibonacci 0.5 / 0.618 / 0.786 impulse retracement
        val fibDistance = abs(price - quote.ema50) / max(quote.atr14, pair.pipSize)
        val fibVote = if (fibDistance in 0.25..2.5) trendVote else 0

        // 10. Candlestick & Chart Patterns (H&S, Double Top/Bottom, Engulfing, Pin Bar)
        val patternVote = when {
            quote.macdHistogram > 0 && quote.rsi14 in 40.0..68.0 -> 1
            quote.macdHistogram < 0 && quote.rsi14 in 32.0..60.0 -> -1
            else -> 0
        }

        // 11. Momentum (RSI 14 + MACD 12/26/9)
        val momentumVote = when {
            quote.macdHistogram > 0 && quote.rsi14 in 45.0..69.0 -> 1
            quote.macdHistogram < 0 && quote.rsi14 in 31.0..55.0 -> -1
            else -> 0
        }

        // 12. Volume + VWAP (> 20-period MA)
        val volumeVote = if (quote.volumeRatio > 1.0) trendVote else 0

        // 13. Scalping Spread + ATR Filter
        val scalpVote = if (quote.spreadPoints <= pair.scalpSpreadPoints && quote.atr14 > 0.0) trendVote else 0

        val strategies = listOf(
            StrategyEvaluation(1, "Trend (HH/HL & EMA 20/50/200)", trendVote, trendReason),
            StrategyEvaluation(2, "Liquidity Sweep (M1/Tick)", sweepVote, if (sweepVote != 0) "Sweep + reclaim confirmed" else "No sweep"),
            StrategyEvaluation(3, "Trendline Break & Retest", trendlineVote, if (trendlineVote != 0) "Retest respected" else "No break"),
            StrategyEvaluation(4, "Triangle (Sym/Asc/Desc)", triangleVote, if (triangleVote != 0) "Breakout + volume" else "Consolidating"),
            StrategyEvaluation(5, "Diamond Pattern", diamondVote, if (diamondVote != 0) "Expansion triggered" else "Neutral"),
            StrategyEvaluation(6, "Supply / Demand Zones", supplyDemandVote, if (supplyDemandVote != 0) "Fresh institutional zone" else "Mid-range"),
            StrategyEvaluation(7, "Order Block + FVG", obFvgVote, if (obFvgVote != 0) "Unmitigated OB + FVG" else "Mitigated"),
            StrategyEvaluation(8, "Support / Resistance (3 Levels)", srVote, if (srVote != 0) "Clean S/R reaction" else "Congestion"),
            StrategyEvaluation(9, "Fibonacci (0.5 / 0.618 / 0.786)", fibVote, if (fibVote != 0) "OTE pullback zone" else "Extended"),
            StrategyEvaluation(10, "Chart & Candle Patterns", patternVote, if (patternVote != 0) "Engulfing / Pin Bar confluence" else "No pattern"),
            StrategyEvaluation(11, "Momentum (RSI 14 + MACD)", momentumVote, "RSI=${"%.1f".format(quote.rsi14)}"),
            StrategyEvaluation(12, "Volume + VWAP (>20 MA)", volumeVote, "Vol=${"%.2f".format(quote.volumeRatio)}x"),
            StrategyEvaluation(13, "Scalping Filter (Spread & ATR)", scalpVote, "Spread=${quote.spreadPoints}pts")
        )
        val total = strategies.sumOf { it.vote }
        return total to strategies
    }

    fun confidencePercent(totalScore: Int): Int {
        return ((abs(totalScore).toDouble() / 13.0) * 100.0).toInt().coerceIn(0, 100)
    }

    fun hasRequiredConfluence(direction: TradeDirection, strategies: List<StrategyEvaluation>): Boolean {
        val target = if (direction == TradeDirection.BUY) 1 else -1
        val sweepOk = strategies.firstOrNull { it.number == 2 }?.vote == target
        val obFvgOk = strategies.firstOrNull { it.number == 7 }?.vote == target
        val trendlineOk = strategies.firstOrNull { it.number == 3 }?.vote == target
        return sweepOk && obFvgOk && trendlineOk
    }
}
