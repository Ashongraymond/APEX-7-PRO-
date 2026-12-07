package com.example.domain.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.net.Uri
import java.io.File
import java.io.FileOutputStream
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

sealed class ImageEnhanceResult {
    data class Success(
        val originalBitmap: Bitmap,
        val enhancedBitmap: Bitmap,
        val originalFile: File,
        val enhancedFile: File,
        val sharpnessScore: Double,
        val meanLuminance: Double
    ) : ImageEnhanceResult()

    data class Unclear(val reason: String) : ImageEnhanceResult()
}

object ChartImageEnhancer {
    private const val MAX_INPUT_DIM = 1280

    fun enhanceFromUri(context: Context, uri: Uri, qualitySetting: String = "HIGH"): ImageEnhanceResult {
        val rawBitmap = decodeScaledBitmap(context, uri)
            ?: return ImageEnhanceResult.Unclear("Photo unclear - Retake closer, straight, no glare")

        val metrics = computeImageMetrics(rawBitmap)
        if (metrics.meanLuminance < 18.0 || metrics.contrastStd < 6.0 || metrics.sharpness < 3.5) {
            return ImageEnhanceResult.Unclear("Photo unclear - Retake closer, straight, no glare")
        }

        // 1. Auto-crop 5% outer margin to strip bezels/fingers
        val cropX = (rawBitmap.width * 0.04f).toInt()
        val cropY = (rawBitmap.height * 0.04f).toInt()
        val cropW = (rawBitmap.width - cropX * 2).coerceAtLeast(32)
        val cropH = (rawBitmap.height - cropY * 2).coerceAtLeast(32)
        val cropped = Bitmap.createBitmap(rawBitmap, cropX, cropY, cropW, cropH)

        // 2. Auto contrast + brightness balance
        val contrasted = applyContrastBrightness(cropped, contrast = 1.24f, brightness = 6f)

        // 3. De-noise + edge sharpen
        val sharpened = applySharpenKernel(contrasted)

        // 4. 2x upscale (capped for memory safety on mobile)
        val scaleFactor = if (qualitySetting == "HIGH" && sharpened.width < 1200) 2 else 1
        val enhanced = if (scaleFactor == 2) {
            Bitmap.createScaledBitmap(sharpened, sharpened.width * 2, sharpened.height * 2, true)
        } else {
            sharpened
        }

        val journalDir = File(context.filesDir, "journal").apply { mkdirs() }
        val stamp = System.currentTimeMillis()
        val origFile = File(journalDir, "chart_orig_$stamp.jpg")
        val enhFile = File(journalDir, "chart_enh_$stamp.jpg")

        FileOutputStream(origFile).use { cropped.compress(Bitmap.CompressFormat.JPEG, 88, it) }
        FileOutputStream(enhFile).use { enhanced.compress(Bitmap.CompressFormat.JPEG, 92, it) }

        return ImageEnhanceResult.Success(
            originalBitmap = cropped,
            enhancedBitmap = enhanced,
            originalFile = origFile,
            enhancedFile = enhFile,
            sharpnessScore = metrics.sharpness,
            meanLuminance = metrics.meanLuminance
        )
    }

    private fun decodeScaledBitmap(context: Context, uri: Uri): Bitmap? {
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

            var sample = 1
            while (bounds.outWidth / sample > MAX_INPUT_DIM || bounds.outHeight / sample > MAX_INPUT_DIM) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
        }.getOrNull()
    }

    private data class QualityMetrics(val meanLuminance: Double, val contrastStd: Double, val sharpness: Double)

    private fun computeImageMetrics(bmp: Bitmap): QualityMetrics {
        val sampleBmp = Bitmap.createScaledBitmap(bmp, 96, 96, true)
        val w = sampleBmp.width
        val h = sampleBmp.height
        val pixels = IntArray(w * h)
        sampleBmp.getPixels(pixels, 0, w, 0, 0, w, h)

        val lums = DoubleArray(w * h)
        var sum = 0.0
        for (i in pixels.indices) {
            val c = pixels[i]
            val r = (c shr 16) and 0xFF
            val g = (c shr 8) and 0xFF
            val b = c and 0xFF
            val lum = 0.299 * r + 0.587 * g + 0.114 * b
            lums[i] = lum
            sum += lum
        }
        val mean = sum / lums.size
        var varSum = 0.0
        for (l in lums) {
            val d = l - mean
            varSum += d * d
        }
        val std = sqrt(varSum / lums.size)

        var edgeSum = 0.0
        var edgeCount = 0
        for (y in 1 until h - 1) {
            for (x in 1 until w - 1) {
                val center = lums[y * w + x]
                val lap = abs(
                    4.0 * center -
                        lums[(y - 1) * w + x] -
                        lums[(y + 1) * w + x] -
                        lums[y * w + (x - 1)] -
                        lums[y * w + (x + 1)]
                )
                edgeSum += lap
                edgeCount++
            }
        }
        val sharpness = if (edgeCount > 0) edgeSum / edgeCount else 0.0
        return QualityMetrics(mean, std, sharpness)
    }

    private fun applyContrastBrightness(src: Bitmap, contrast: Float, brightness: Float): Bitmap {
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val translate = (-.5f * contrast + .5f) * 255f + brightness
        val cm = ColorMatrix(
            floatArrayOf(
                contrast, 0f, 0f, 0f, translate,
                0f, contrast, 0f, 0f, translate,
                0f, 0f, contrast, 0f, translate,
                0f, 0f, 0f, 1f, 0f
            )
        )
        val paint = Paint().apply { colorFilter = ColorMatrixColorFilter(cm) }
        canvas.drawBitmap(src, 0f, 0f, paint)
        return out
    }

    private fun applySharpenKernel(src: Bitmap): Bitmap {
        // Fast center-weighted sharpen pass on mobile resolution
        val w = src.width
        val h = src.height
        val inPx = IntArray(w * h)
        val outPx = IntArray(w * h)
        src.getPixels(inPx, 0, w, 0, 0, w, h)
        inPx.copyInto(outPx)

        for (y in 1 until h - 1) {
            val rowOffset = y * w
            for (x in 1 until w - 1) {
                val idx = rowOffset + x
                val c = inPx[idx]
                val top = inPx[idx - w]
                val bot = inPx[idx + w]
                val left = inPx[idx - 1]
                val right = inPx[idx + 1]

                val r = clampByte(5 * ((c shr 16) and 0xFF) - ((top shr 16) and 0xFF) - ((bot shr 16) and 0xFF) - ((left shr 16) and 0xFF) - ((right shr 16) and 0xFF))
                val g = clampByte(5 * ((c shr 8) and 0xFF) - ((top shr 8) and 0xFF) - ((bot shr 8) and 0xFF) - ((left shr 8) and 0xFF) - ((right shr 8) and 0xFF))
                val b = clampByte(5 * (c and 0xFF) - (top and 0xFF) - (bot and 0xFF) - (left and 0xFF) - (right and 0xFF))
                outPx[idx] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
            }
        }
        return Bitmap.createBitmap(outPx, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun clampByte(v: Int): Int = min(255, max(0, v))
}
