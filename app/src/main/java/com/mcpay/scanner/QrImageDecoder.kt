package com.mcpay.scanner

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri

/**
 * Utility for decoding QR codes from picked gallery images (Polish Item 2).
 * - Decodes off the main thread.
 * - Downscales so the longest side is at most 2048 px.
 * - Delegates decoding (normal + inverted) to [QrLuminanceDecoder] so gallery and camera match.
 * - Never saves, copies, uploads, or logs the picked image or decoded text.
 * - Recycles bitmaps.
 */
object QrImageDecoder {

    fun decodeQrFromUri(context: Context, uri: Uri): String? {
        val resolver = context.contentResolver

        // 1. Read bounds to compute downscale factor
        val boundsOptions = BitmapFactory.Options().apply {
            inJustDecodeBounds = true
        }
        try {
            resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOptions)
            }
        } catch (_: Exception) {
            return null
        }

        val maxDim = maxOf(boundsOptions.outWidth, boundsOptions.outHeight)
        if (maxDim <= 0) return null

        var sampleSize = 1
        while (maxDim / sampleSize > 2048) {
            sampleSize *= 2
        }

        // 2. Decode sampled bitmap
        val decodeOptions = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val sampledBitmap = try {
            resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOptions)
            }
        } catch (_: Exception) {
            null
        } ?: return null

        // 3. Exact downscale if longest side still > 2048
        val longest = maxOf(sampledBitmap.width, sampledBitmap.height)
        val finalBitmap = if (longest > 2048) {
            val scale = 2048f / longest
            val targetW = (sampledBitmap.width * scale).toInt()
            val targetH = (sampledBitmap.height * scale).toInt()
            val scaled = Bitmap.createScaledBitmap(sampledBitmap, targetW, targetH, true)
            sampledBitmap.recycle()
            scaled
        } else {
            sampledBitmap
        }

        return try {
            val width = finalBitmap.width
            val height = finalBitmap.height
            val pixels = IntArray(width * height)
            finalBitmap.getPixels(pixels, 0, width, 0, 0, width, height)
            QrLuminanceDecoder.decodeQrFromRgbPixels(pixels, width, height)
        } finally {
            finalBitmap.recycle()
        }
    }
}
