package com.mcpay.scanner

import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class QrLuminanceDecoderTest {

    private fun renderQrLuminance(
        text: String,
        size: Int = 280,
        inverted: Boolean = false,
        margin: Int = 4,
    ): ByteArray {
        val hints = mapOf(
            EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
            EncodeHintType.MARGIN to margin,
            EncodeHintType.CHARACTER_SET to "UTF-8",
        )
        val matrix = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, size, size, hints)
        val bytes = ByteArray(size * size)
        val moduleVal = if (inverted) 0xFF.toByte() else 0x00.toByte()
        val bgVal = if (inverted) 0x00.toByte() else 0xFF.toByte()
        for (y in 0 until size) {
            for (x in 0 until size) {
                bytes[y * size + x] = if (matrix.get(x, y)) moduleVal else bgVal
            }
        }
        return bytes
    }

    private fun renderQrArgb(
        text: String,
        size: Int = 280,
        inverted: Boolean = false,
        margin: Int = 4,
    ): IntArray {
        val lum = renderQrLuminance(text, size, inverted, margin)
        val argb = IntArray(size * size)
        for (i in lum.indices) {
            val v = lum[i].toInt() and 0xFF
            argb[i] = (0xFF shl 24) or (v shl 16) or (v shl 8) or v
        }
        return argb
    }

    @Test
    fun normalQr_decodesInBothLiveAndGalleryPaths() {
        val payload = "upi://pay?pa=test@okaxis&pn=Test&am=150.00"
        val size = 280

        val lum = renderQrLuminance(payload, size = size, inverted = false, margin = 4)
        assertEquals(payload, decodeQrFromLuminance(lum, size, size, size))

        val argb = renderQrArgb(payload, size = size, inverted = false, margin = 4)
        assertEquals(payload, QrLuminanceDecoder.decodeQrFromRgbPixels(argb, size, size))
    }

    @Test
    fun invertedDarkModeQr_decodesInBothLiveAndGalleryPaths() {
        val payload = "upi://pay?pa=test@okaxis&pn=Test&am=150.00"
        val size = 280

        // Inverted without extra quiet zone (margin = 0)
        val lumNoMargin = renderQrLuminance(payload, size = size, inverted = true, margin = 0)
        assertEquals(payload, decodeQrFromLuminance(lumNoMargin, size, size, size))

        val argbNoMargin = renderQrArgb(payload, size = size, inverted = true, margin = 0)
        assertEquals(payload, QrLuminanceDecoder.decodeQrFromRgbPixels(argbNoMargin, size, size))
    }

    @Test
    fun invertedQrWithQuietZone_decodesInBothLiveAndGalleryPaths() {
        val payload = "upi://pay?pa=9876543210@ybl&pn=DarkModeShop"
        val size = 300

        val lum = renderQrLuminance(payload, size = size, inverted = true, margin = 4)
        assertEquals(payload, decodeQrFromLuminance(lum, size, size, size))

        val argb = renderQrArgb(payload, size = size, inverted = true, margin = 4)
        assertEquals(payload, QrLuminanceDecoder.decodeQrFromRgbPixels(argb, size, size))
    }

    @Test
    fun blankOrNoiseImage_returnsNullInBothPaths() {
        val size = 200
        val blankWhite = ByteArray(size * size) { 0xFF.toByte() }
        val blankBlack = ByteArray(size * size) { 0x00.toByte() }
        val pseudoNoise = ByteArray(size * size) { idx -> ((idx * 37 + 13) % 256).toByte() }

        assertNull(decodeQrFromLuminance(blankWhite, size, size, size))
        assertNull(decodeQrFromLuminance(blankBlack, size, size, size))
        assertNull(decodeQrFromLuminance(pseudoNoise, size, size, size))

        val argbBlank = IntArray(size * size) { -1 }
        val argbNoise = IntArray(size * size) { idx ->
            val v = (idx * 37 + 13) and 0xFF
            (0xFF shl 24) or (v shl 16) or (v shl 8) or v
        }
        assertNull(QrLuminanceDecoder.decodeQrFromRgbPixels(argbBlank, size, size))
        assertNull(QrLuminanceDecoder.decodeQrFromRgbPixels(argbNoise, size, size))
    }

    @Test
    fun invertedQr_withPaddedRowStride_decodesCleanly() {
        val payload = "upi://pay?pa=test@okaxis&pn=Test&am=150.00"
        val size = 240
        val rowStride = 256
        val compact = renderQrLuminance(payload, size = size, inverted = true, margin = 4)
        val strided = ByteArray(rowStride * size)
        for (y in 0 until size) {
            System.arraycopy(compact, y * size, strided, y * rowStride, size)
        }

        assertEquals(payload, decodeQrFromLuminance(strided, width = size, height = size, rowStride = rowStride))
    }
}
