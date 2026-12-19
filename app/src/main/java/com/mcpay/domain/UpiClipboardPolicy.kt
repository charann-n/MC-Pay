package com.mcpay.domain

object UpiClipboardPolicy {
    const val UPI_CLIP_LABEL = "mcpay_upi"
    const val MY_QR_CLEAR_DELAY_MS = 60_000L

    fun shouldClearUpiClipboard(currentClipLabel: CharSequence?): Boolean {
        return currentClipLabel?.toString() == UPI_CLIP_LABEL
    }
}
