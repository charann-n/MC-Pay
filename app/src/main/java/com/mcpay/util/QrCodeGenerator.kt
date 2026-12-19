package com.mcpay.util

import android.graphics.Bitmap
import android.graphics.Color
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.common.BitMatrix
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * QR Image Generation (Blueprint Section 3.2, 9 & Step 9).
 * - Uses ZXing core
 * - Error correction level M
 * - 4-module quiet zone (MARGIN = 4)
 * - Black modules on WHITE background (scanners require high contrast)
 * - Generates off the main thread (Dispatchers.Default)
 * - Caches the Bitmap by payload and size (so UPI ID or custom amount changes regenerate cleanly)
 */
object QrCodeGenerator {

    @Volatile
    private var cachedKey: String? = null

    @Volatile
    private var cachedBitmap: Bitmap? = null

    suspend fun generateQrBitmap(
        payload: String,
        upiId: String,
        size: Int = 512,
    ): Bitmap = withContext(Dispatchers.Default) {
        val key = "$upiId|$payload|$size"
        val currentCachedKey = cachedKey
        val currentBitmap = cachedBitmap
        if (currentCachedKey == key && currentBitmap != null) {
            return@withContext currentBitmap
        }

        val hints = mapOf(
            EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
            EncodeHintType.MARGIN to 4,
            EncodeHintType.CHARACTER_SET to "UTF-8",
        )

        val bitMatrix: BitMatrix = QRCodeWriter().encode(
            payload,
            BarcodeFormat.QR_CODE,
            size,
            size,
            hints,
        )

        val width = bitMatrix.width
        val height = bitMatrix.height
        val pixels = IntArray(width * height)

        for (y in 0 until height) {
            val offset = y * width
            for (x in 0 until width) {
                pixels[offset + x] = if (bitMatrix.get(x, y)) Color.BLACK else Color.WHITE
            }
        }

        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        bitmap.setPixels(pixels, 0, width, 0, 0, width, height)

        cachedKey = key
        cachedBitmap = bitmap
        bitmap
    }

    fun clearCache() {
        cachedKey = null
        cachedBitmap = null
    }
}
