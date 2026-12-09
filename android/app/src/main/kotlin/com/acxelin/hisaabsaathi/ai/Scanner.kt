package com.acxelin.hisaabsaathi.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.media.ExifInterface
import android.net.Uri
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.devanagari.DevanagariTextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.math.abs

/**
 * On-device text recognition for bills, receipts, salary slips, and UPI screenshots (Latin and
 * Devanagari scripts; model ships inside the app).
 *
 * Improves accuracy on real phone photos by:
 * 1. Correcting EXIF rotation and scaling huge photos cleanly (~1800 px max side).
 * 2. Running a contrast-enhanced pass alongside the original when a faded/low-light bill yields
 *    sparse text, keeping whichever reads richer receipt content.
 * 3. Reconstructing 2D spatial rows from ML Kit bounding boxes so left-column labels ("Grand Total")
 *    and right-column amounts ("₹450.00") stay on the same line.
 */
class Scanner(private val context: Context) {
    suspend fun text(photo: Uri): String {
        val prepared = withContext(Dispatchers.IO) { decodeOriented(photo, maxSide = 1800) }
        if (prepared == null) {
            return runCatching { InputImage.fromFilePath(context, photo) }
                .getOrNull()?.let { recognise(it) }.orEmpty()
        }
        return try {
            val primary = recognise(InputImage.fromBitmap(prepared, 0))
            // If primary read looks sparse or missing digits (faded thermal bill / dim lighting),
            // retry on a high-contrast grayscale bitmap and keep the richer output.
            val digitCount = primary.count(Char::isDigit)
            if (primary.length < 40 || digitCount < 3) {
                val enhanced = withContext(Dispatchers.Default) { enhanceForOcr(prepared) }
                val alt = try {
                    recognise(InputImage.fromBitmap(enhanced, 0))
                } finally {
                    enhanced.recycle()
                }
                if (score(alt) > score(primary)) alt else primary
            } else {
                primary
            }
        } finally {
            prepared.recycle()
        }
    }

    private fun score(text: String): Int =
        text.count(Char::isDigit) * 3 + text.count(Char::isLetter)

    private suspend fun recognise(image: InputImage): String = suspendCancellableCoroutine { cont ->
        val recognizer = TextRecognition.getClient(DevanagariTextRecognizerOptions.Builder().build())
        recognizer.process(image)
            .addOnSuccessListener { result ->
                if (cont.isActive) cont.resume(layoutLines(result))
            }
            .addOnFailureListener {
                if (cont.isActive) cont.resume("")
            }
            .addOnCompleteListener { recognizer.close() }
    }

    /**
     * Groups ML Kit [Text.Line] boxes that share the same horizontal band into a single visual row
     * sorted left-to-right, preserving "Grand Total   ₹450.00" layout on two-column Indian bills.
     */
    private fun layoutLines(result: Text): String {
        data class BoxedLine(val text: String, val left: Int, val top: Int, val bottom: Int) {
            val centerY: Float get() = (top + bottom) / 2f
            val height: Int get() = (bottom - top).coerceAtLeast(1)
        }
        val all = ArrayList<BoxedLine>()
        for (block in result.textBlocks) {
            for (line in block.lines) {
                val t = line.text.trim()
                if (t.isEmpty()) continue
                val box = line.boundingBox
                if (box != null) all += BoxedLine(t, box.left, box.top, box.bottom)
                else all += BoxedLine(t, 0, all.size * 30, all.size * 30 + 24)
            }
        }
        if (all.isEmpty()) return result.text
        all.sortWith(compareBy<BoxedLine> { it.top }.thenBy { it.left })

        val rows = ArrayList<MutableList<BoxedLine>>()
        for (item in all) {
            val match = rows.firstOrNull { row ->
                val avgY = row.map { it.centerY }.average().toFloat()
                val minH = minOf(item.height, row.minOf { it.height })
                abs(item.centerY - avgY) <= (minH * 0.6f).coerceAtLeast(10f)
            }
            if (match != null) match += item else rows += mutableListOf(item)
        }
        rows.sortBy { row -> row.map { it.centerY }.average() }
        return rows.joinToString("\n") { row ->
            row.sortedBy { it.left }.joinToString("  ") { it.text }
        }
    }

    private fun decodeOriented(uri: Uri, maxSide: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        runCatching {
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxSide) sample *= 2
        val raw = runCatching {
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply {
                    inSampleSize = sample
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                })
            }
        }.getOrNull() ?: return null

        val orientation = runCatching {
            context.contentResolver.openInputStream(uri)?.use {
                ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
            }
        }.getOrNull() ?: ExifInterface.ORIENTATION_NORMAL

        val degrees = when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
        val maxDim = maxOf(raw.width, raw.height)
        val scale = if (maxDim > maxSide) maxSide.toFloat() / maxDim else 1f
        if (degrees == 0f && scale == 1f) return raw
        val matrix = Matrix().apply {
            if (scale < 1f) postScale(scale, scale)
            if (degrees != 0f) postRotate(degrees)
        }
        val transformed = Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true)
        if (transformed !== raw) raw.recycle()
        return transformed
    }

    /** Grayscale + contrast boost to lift faint thermal receipt ink off paper background. */
    private fun enhanceForOcr(src: Bitmap): Bitmap {
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val gray = ColorMatrix().apply { setSaturation(0f) }
        val contrast = 1.65f
        val shift = (-0.5f * contrast + 0.5f) * 255f
        val boost = ColorMatrix(
            floatArrayOf(
                contrast, 0f, 0f, 0f, shift,
                0f, contrast, 0f, 0f, shift,
                0f, 0f, contrast, 0f, shift,
                0f, 0f, 0f, 1f, 0f,
            ),
        )
        gray.postConcat(boost)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { colorFilter = ColorMatrixColorFilter(gray) }
        canvas.drawBitmap(src, 0f, 0f, paint)
        return out
    }
}
