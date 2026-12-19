package com.mcpay.scanner

import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.LuminanceSource
import com.google.zxing.MultiFormatReader
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.common.HybridBinarizer

/**
 * Pure Kotlin / ZXing QR decoder (no Android dependencies).
 * Shared by both live camera frames (NoirQrCodeAnalyzer) and gallery photos (QrImageDecoder).
 */
object QrLuminanceDecoder {

    private val fastHints: Map<DecodeHintType, Any> = mapOf(
        DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE),
    )

    private val tryHarderHints: Map<DecodeHintType, Any> = mapOf(
        DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE),
        DecodeHintType.TRY_HARDER to true,
    )

    /**
     * Decodes a QR code from an 8-bit grayscale luminance buffer.
     * Tries:
     * 1. Normal image (fast hints)
     * 2. Inverted image (dark-mode / light-on-dark QR, fast hints)
     * 3. Normal image (TRY_HARDER)
     * 4. Inverted image (TRY_HARDER)
     */
    fun decodeQrFromLuminance(
        luminanceBytes: ByteArray,
        width: Int,
        height: Int,
        rowStride: Int = width,
    ): String? {
        if (width <= 0 || height <= 0 || rowStride < width) return null
        val minRequired = (height - 1) * rowStride + width
        if (luminanceBytes.size < minRequired) return null

        val normalizedBytes: ByteArray
        val normalizedStride: Int
        if (rowStride == width || luminanceBytes.size >= rowStride * height) {
            normalizedBytes = luminanceBytes
            normalizedStride = rowStride
        } else {
            // Pack rows tightly when buffer omits trailing stride padding on the last row
            normalizedBytes = ByteArray(width * height)
            for (y in 0 until height) {
                System.arraycopy(luminanceBytes, y * rowStride, normalizedBytes, y * width, width)
            }
            normalizedStride = width
        }

        val source = PlanarYUVLuminanceSource(
            normalizedBytes,
            normalizedStride,
            height,
            0,
            0,
            width,
            height,
            false
        )
        val invertedSource = source.invert()
        val reader = MultiFormatReader()

        return tryDecode(reader, source, fastHints)
            ?: tryDecode(reader, invertedSource, fastHints)
            ?: tryDecode(reader, source, tryHarderHints)
            ?: tryDecode(reader, invertedSource, tryHarderHints)
    }

    /**
     * Converts ARGB pixel array into grayscale luminance and delegates to [decodeQrFromLuminance].
     * Used by [QrImageDecoder] for gallery images so live and gallery decoding behave identically.
     */
    fun decodeQrFromRgbPixels(
        argbPixels: IntArray,
        width: Int,
        height: Int,
    ): String? {
        if (width <= 0 || height <= 0 || argbPixels.size < width * height) return null
        val luminance = ByteArray(width * height)
        for (i in 0 until width * height) {
            val pixel = argbPixels[i]
            val r = (pixel shr 16) and 0xFF
            val g = (pixel shr 8) and 0xFF
            val b = pixel and 0xFF
            luminance[i] = ((r + (g shl 1) + b) shr 2).toByte()
        }
        return decodeQrFromLuminance(luminance, width, height, width)
    }

    private fun tryDecode(
        reader: MultiFormatReader,
        source: LuminanceSource,
        hints: Map<DecodeHintType, Any>,
    ): String? {
        return try {
            reader.setHints(hints)
            val bitmap = BinaryBitmap(HybridBinarizer(source))
            val result = reader.decodeWithState(bitmap)
            result.text?.takeIf { it.isNotBlank() }
        } catch (_: Exception) {
            null
        } finally {
            reader.reset()
        }
    }
}

/**
 * Top-level convenience pure function matching Step requirement signature.
 */
fun decodeQrFromLuminance(
    luminanceBytes: ByteArray,
    width: Int,
    height: Int,
    rowStride: Int = width,
): String? = QrLuminanceDecoder.decodeQrFromLuminance(luminanceBytes, width, height, rowStride)
