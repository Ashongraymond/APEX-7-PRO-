package com.example

import com.example.data.model.PairSymbol
import com.example.data.model.TradeDirection
import com.example.domain.engine.CryptoUtil
import com.example.domain.engine.RiskAndMathEngine
import java.util.Calendar
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ApexEngineUnitTest {

    @Test
    fun `lot size calculation follows 1 percent risk and skips below 0_01`() {
        val lot = RiskAndMathEngine.calculateLotSize(
            balance = 10_000.0,
            riskFraction = 0.01,
            slPips = 20.0,
            pipValuePerLot = 10.0
        )
        assertEquals(0.50, lot!!, 0.001)

        val tooSmall = RiskAndMathEngine.calculateLotSize(
            balance = 100.0,
            riskFraction = 0.01,
            slPips = 20.0,
            pipValuePerLot = 10.0
        )
        assertNull(tooSmall)
    }

    @Test
    fun `net RR includes spread commission and slippage costs`() {
        // Entry 1.0850, SL 1.0820 (30 pips), TP 1.0925 (75 pips) -> raw 2.5
        // Costs: 1.5 + 0.7 + 0.8 = 3.0 pips -> (75 - 3) / (30 + 3) = 72 / 33 = 2.18
        val netRr = RiskAndMathEngine.calculateNetRr(
            direction = TradeDirection.BUY,
            entry = 1.0850,
            sl = 1.0820,
            tp = 1.0925,
            spreadPrice = 0.00015,
            commissionPrice = 0.00007,
            slippagePrice = 0.00008
        )
        assertEquals(2.18, netRr, 0.02)
        assertTrue(netRr >= 2.0)
    }

    @Test
    fun `correlation blocks GBPUSD when EURUSD is open`() {
        val rejection = RiskAndMathEngine.checkCorrelation(
            candidate = PairSymbol.GBP_USD,
            openPairs = listOf(PairSymbol.EUR_USD)
        )
        assertEquals("Rejected - Correlated pair already open", rejection)

        val goldAllowed = RiskAndMathEngine.checkCorrelation(
            candidate = PairSymbol.XAU_USD,
            openPairs = listOf(PairSymbol.EUR_USD)
        )
        assertNull(goldAllowed)
    }

    @Test
    fun `timing blocks outside killzone and XAU 15_30 GMT window`() {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("GMT")).apply {
            set(2026, Calendar.DECEMBER, 9, 8, 30, 0) // Wednesday 08:30 GMT London
        }
        val londonRes = RiskAndMathEngine.checkTimingGmt(cal.timeInMillis, PairSymbol.EUR_USD, killzoneEnabled = true)
        assertTrue(londonRes.allowed)
        assertEquals(75, londonRes.minConfidenceRequired)

        // XAU 15:30 GMT blackout
        cal.set(Calendar.HOUR_OF_DAY, 15)
        cal.set(Calendar.MINUTE, 30)
        val xauBlocked = RiskAndMathEngine.checkTimingGmt(cal.timeInMillis, PairSymbol.XAU_USD, killzoneEnabled = true)
        assertFalse(xauBlocked.allowed)
        assertNotNull(xauBlocked.rejectionReason)

        // Asia session 03:00 GMT blocked
        cal.set(Calendar.HOUR_OF_DAY, 3)
        cal.set(Calendar.MINUTE, 0)
        val asiaBlocked = RiskAndMathEngine.checkTimingGmt(cal.timeInMillis, PairSymbol.EUR_USD, killzoneEnabled = true)
        assertFalse(asiaBlocked.allowed)
        assertEquals("Rejected - Outside Killzone", asiaBlocked.rejectionReason)
    }

    @Test
    fun `generated keys exclude ambiguous O 0 I 1 characters`() {
        repeat(50) {
            val key = CryptoUtil.generateActivationKey()
            assertTrue(CryptoUtil.isValidKeyFormat(key))
            assertFalse(key.contains('O'))
            assertFalse(key.contains('0'))
            assertFalse(key.contains('I'))
            assertFalse(key.contains('1'))
        }
    }
}
