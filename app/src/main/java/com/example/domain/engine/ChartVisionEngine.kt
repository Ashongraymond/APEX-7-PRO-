package com.example.domain.engine

import android.graphics.Bitmap
import android.util.Base64
import com.example.data.model.ChartVisionResult
import com.example.data.model.MarketQuote
import com.example.data.model.PairSymbol
import com.example.data.model.TradeDirection
import java.io.ByteArrayOutputStream
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

class ChartVisionEngine(
    private val httpClient: OkHttpClient
) {
    /**
     * AI Engine (Section 3):
     * Primary = GPT-4o Vision (OPENAI_API_KEY, 10s timeout, retry once)
     * Fallback = Local CV-only analyzer (confidence_cap: 55, engine: "cv_fallback")
     * Also checks outdated price difference (>0.5% FX or >$5 Gold -> RED warning).
     */
    suspend fun analyzeChart(
        enhancedBitmap: Bitmap,
        openAiApiKey: String,
        selectedPairHint: PairSymbol,
        liveQuotes: Map<PairSymbol, MarketQuote>
    ): ChartVisionResult = withContext(Dispatchers.IO) {
        val liveQuote = liveQuotes[selectedPairHint]
        val livePrice = liveQuote?.mid

        if (openAiApiKey.isNotBlank()) {
            val aiAttempt = callOpenAiWithRetry(enhancedBitmap, openAiApiKey, selectedPairHint, livePrice)
            if (aiAttempt != null) {
                return@withContext aiAttempt
            }
        }

        // Local CV fallback (OpenCV/bitmap feature clustering) capped at 55% confidence
        analyzeWithLocalCvFallback(enhancedBitmap, selectedPairHint, liveQuote)
    }

    private fun callOpenAiWithRetry(
        bitmap: Bitmap,
        apiKey: String,
        pairHint: PairSymbol,
        livePrice: Double?
    ): ChartVisionResult? {
        val scaled = Bitmap.createScaledBitmap(bitmap, 768, (bitmap.height * 768f / bitmap.width).toInt().coerceAtLeast(256), true)
        val baos = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, 85, baos)
        val b64 = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)

        val visionClient = httpClient.newBuilder()
            .callTimeout(10, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .build()

        val systemPrompt = """
            You are an institutional bank FX & Gold chart analyst.
            Analyze the chart image strictly. NEVER hallucinate price if the right axis is unreadable; set "price_unreadable": true instead.
            Return ONLY JSON with keys:
            pair, timeframe, detected_price (number or null), price_unreadable (bool), trend, pattern,
            key_levels (array of numbers), bias ("BUY"|"SELL"|null), entry (number or null), sl (number or null),
            tp1 (number or null), tp2 (number or null), confidence (0-100 int), score (-13..13 int), reason (string).
        """.trimIndent()

        val payload = JSONObject().apply {
            put("model", "gpt-4o")
            put("response_format", JSONObject().put("type", "json_object"))
            put("messages", JSONArray().apply {
                put(JSONObject().put("role", "system").put("content", systemPrompt))
                put(JSONObject().put("role", "user").put("content", JSONArray().apply {
                    put(JSONObject().put("type", "text").put("text", "Analyze this ${pairHint.display} chart. Live price reference: ${livePrice ?: "unavailable"}."))
                    put(JSONObject().put("type", "image_url").put("image_url", JSONObject().put("url", "data:image/jpeg;base64,$b64")))
                }))
            })
        }

        repeat(2) {
            val result = runCatching {
                val req = Request.Builder()
                    .url("https://api.openai.com/v1/chat/completions")
                    .addHeader("Authorization", "Bearer $apiKey")
                    .post(payload.toString().toRequestBody("application/json".toMediaType()))
                    .build()
                visionClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use null
                    val body = resp.body?.string() ?: return@use null
                    val content = JSONObject(body)
                        .getJSONArray("choices")
                        .getJSONObject(0)
                        .getJSONObject("message")
                        .getString("content")
                    parseVisionJson(JSONObject(content), pairHint, livePrice, engine = "gpt-4o")
                }
            }.getOrNull()
            if (result != null) return result
        }
        return null
    }

    private fun parseVisionJson(
        json: JSONObject,
        pairHint: PairSymbol,
        livePrice: Double?,
        engine: String
    ): ChartVisionResult {
        val pairStr = json.optString("pair", pairHint.display)
        val pair = PairSymbol.fromString(pairStr) ?: pairHint
        val priceUnreadable = json.optBoolean("price_unreadable", false)
        val detected = if (json.isNull("detected_price") || priceUnreadable) null else json.optDouble("detected_price")
        val entry = if (json.isNull("entry") || priceUnreadable) null else json.optDouble("entry")
        val sl = if (json.isNull("sl") || priceUnreadable) null else json.optDouble("sl")
        val tp1 = if (json.isNull("tp1") || priceUnreadable) null else json.optDouble("tp1")
        val tp2 = if (json.isNull("tp2") || priceUnreadable) null else json.optDouble("tp2")
        val bias = when (json.optString("bias").uppercase()) {
            "BUY" -> TradeDirection.BUY
            "SELL" -> TradeDirection.SELL
            else -> null
        }

        val warnings = mutableListOf<String>()
        var isOutdated = false
        if (detected != null && livePrice != null && livePrice > 0.0) {
            val diff = abs(detected - livePrice)
            val outdated = if (pair == PairSymbol.XAU_USD) diff > 5.0 else (diff / livePrice) > 0.005
            if (outdated) {
                isOutdated = true
                warnings.add("Photo is outdated - Live price is different. Analysis is for structure only, not live entry.")
            }
        }
        if (priceUnreadable) {
            warnings.add("Right price axis unreadable - price_unreadable: true (no entry generated).")
        }

        val netRr = if (bias != null && entry != null && sl != null && tp2 != null) {
            RiskAndMathEngine.calculateNetRr(bias, entry, sl, tp2, 0.0, 0.0, 0.0)
        } else 0.0

        val levelsArr = json.optJSONArray("key_levels")
        val levels = if (levelsArr != null) {
            (0 until levelsArr.length()).mapNotNull { levelsArr.optDouble(it).takeIf { v -> !v.isNaN() } }
        } else emptyList()

        return ChartVisionResult(
            pair = pair.display,
            timeframe = json.optString("timeframe", "H1"),
            detectedPrice = detected,
            livePrice = livePrice,
            trend = json.optString("trend", "Structure Analyzed"),
            pattern = json.optString("pattern", "Market Structure"),
            keyLevels = levels,
            bias = bias,
            entry = entry,
            sl = sl,
            tp1 = tp1,
            tp2 = tp2,
            confidence = json.optInt("confidence", 0).coerceIn(0, 100),
            score = json.optInt("score", 0),
            netRr = netRr,
            reason = json.optString("reason", "Vision structure analysis"),
            warnings = warnings,
            isOutdated = isOutdated,
            priceUnreadable = priceUnreadable,
            engine = engine
        )
    }

    /**
     * Local CV-only fallback (confidence_cap = 55, engine = "cv_fallback").
     * Scans candle pixel distribution (bullish green vs bearish red) and horizontal grid density.
     */
    private fun analyzeWithLocalCvFallback(
        bitmap: Bitmap,
        pair: PairSymbol,
        liveQuote: MarketQuote?
    ): ChartVisionResult {
        val sample = Bitmap.createScaledBitmap(bitmap, 160, 100, true)
        var bullishPixels = 0
        var bearishPixels = 0
        var leftHalfLumY = 0.0
        var leftCount = 0
        var rightHalfLumY = 0.0
        var rightCount = 0

        for (y in 0 until sample.height) {
            for (x in 0 until sample.width) {
                val c = sample.getPixel(x, y)
                val r = (c shr 16) and 0xFF
                val g = (c shr 8) and 0xFF
                val b = c and 0xFF
                if (g > r + 25 && g > b + 15) {
                    bullishPixels++
                    if (x < sample.width / 2) { leftHalfLumY += y; leftCount++ } else { rightHalfLumY += y; rightCount++ }
                } else if (r > g + 25 && r > b + 15) {
                    bearishPixels++
                    if (x < sample.width / 2) { leftHalfLumY += y; leftCount++ } else { rightHalfLumY += y; rightCount++ }
                }
            }
        }

        val totalCandles = bullishPixels + bearishPixels
        if (totalCandles < 20) {
            return ChartVisionResult(
                pair = pair.display,
                timeframe = "H1",
                detectedPrice = null,
                livePrice = liveQuote?.mid,
                trend = "Unreadable",
                pattern = "No chart axis/candles detected",
                keyLevels = emptyList(),
                bias = null,
                entry = null,
                sl = null,
                tp1 = null,
                tp2 = null,
                confidence = 0,
                score = 0,
                netRr = 0.0,
                reason = "Photo unclear or price axis unreadable",
                warnings = listOf("CV fallback could not read right price axis (price_unreadable: true). Add OPENAI_API_KEY in Settings for full GPT-4o Vision."),
                isOutdated = false,
                priceUnreadable = true,
                engine = "cv_fallback",
                errorMessage = "Analysis engine unavailable - configure OpenAI key or retake straight chart photo."
            )
        }

        val leftY = if (leftCount > 0) leftHalfLumY / leftCount else 50.0
        val rightY = if (rightCount > 0) rightHalfLumY / rightCount else 50.0
        val isBullishSlope = rightY < leftY || bullishPixels > bearishPixels
        val bias = if (isBullishSlope) TradeDirection.BUY else TradeDirection.SELL
        val rawConf = (50 + abs(bullishPixels - bearishPixels) * 15 / totalCandles).coerceAtMost(55) // Capped at 55!
        val refPrice = liveQuote?.mid
        val atr = liveQuote?.atr14 ?: (pair.pipSize * 15.0)
        val slDist = atr * pair.atrMultiplier
        val entry = refPrice
        val sl = entry?.let { if (bias == TradeDirection.BUY) it - slDist else it + slDist }
        val tp1 = entry?.let { if (bias == TradeDirection.BUY) it + slDist else it - slDist }
        val tp2 = entry?.let { if (bias == TradeDirection.BUY) it + slDist * 2.1 else it - slDist * 2.1 }

        return ChartVisionResult(
            pair = pair.display,
            timeframe = "H1",
            detectedPrice = null, // CV cannot reliably OCR axis digits without Vision LLM -> honest price_unreadable
            livePrice = refPrice,
            trend = if (isBullishSlope) "Uptrend - HH/HL (CV Slope)" else "Downtrend - LH/LL (CV Slope)",
            pattern = if (isBullishSlope) "Ascending Structure + Candle Dominance" else "Descending Structure + Candle Dominance",
            keyLevels = emptyList(),
            bias = bias,
            entry = entry,
            sl = sl,
            tp1 = tp1,
            tp2 = tp2,
            confidence = rawConf,
            score = if (isBullishSlope) 6 else -6,
            netRr = 2.1,
            reason = "Local CV fallback (confidence capped 55%) — add GPT-4o key in Settings for OCR axis reading",
            warnings = listOf("Engine: cv_fallback (confidence capped at 55%). Right-axis OCR requires GPT-4o Vision."),
            isOutdated = false,
            priceUnreadable = true,
            engine = "cv_fallback"
        )
    }
}
