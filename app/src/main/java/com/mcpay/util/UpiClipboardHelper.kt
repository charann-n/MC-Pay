package com.mcpay.util

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.PersistableBundle
import com.mcpay.domain.UpiClipboardPolicy

object UpiClipboardHelper {

    fun copyUpiId(context: Context, upiId: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        val clip = ClipData.newPlainText(UpiClipboardPolicy.UPI_CLIP_LABEL, upiId)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            clip.description.extras = PersistableBundle().apply {
                putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true)
            }
        }
        clipboard.setPrimaryClip(clip)
    }

    fun clearIfUpiClip(context: Context) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        val currentLabel = clipboard.primaryClipDescription?.label
        if (!UpiClipboardPolicy.shouldClearUpiClipboard(currentLabel)) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            try {
                clipboard.clearPrimaryClip()
            } catch (_: Exception) {
            }
        }
    }
}
