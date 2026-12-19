package com.mcpay.telephony

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.mcpay.MainActivity

/**
 * NotificationGuide: Posts a single private notification when the dialer opens
 * so the user can tap back to confirm the payment, and cancels it on resolution.
 * Respects POST_NOTIFICATIONS denial.
 */
class NotificationGuide(private val context: Context) {

    companion object {
        const val CHANNEL_ID = "mcpay_payment_channel"
        const val NOTIFICATION_ID_CONFIRM = 1001
        const val LAVENDER_ACCENT = 0xFFB9A7FF.toInt()

        const val EXTRA_ROUTE = "EXTRA_ROUTE"
        const val EXTRA_TX_ID = "EXTRA_TX_ID"
    }

    private val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    init {
        createNotificationChannel()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Payment Guide",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Shows payment confirmation reminder"
                setShowBadge(true)
            }
            notificationManager.createNotificationChannel(channel)
        }
    }

    fun showConfirmPaymentNotification(instructionText: String? = null) {
        if (!hasNotificationPermission()) return

        val tapIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val bodyText = instructionText?.takeIf { it.isNotBlank() } ?: "Tap to confirm."

        val publicNotification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setColor(OverlayStyle.LAVENDER_ACCENT)
            .setContentTitle("MC'pay")
            .setContentText("Payment to confirm.")
            .build()

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setColor(OverlayStyle.LAVENDER_ACCENT)
            .setContentTitle("Payment to confirm")
            .setContentText(bodyText)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(publicNotification)
            .setOngoing(true)
            .setAutoCancel(false)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pendingIntent)

        if (!instructionText.isNullOrBlank()) {
            builder.setStyle(NotificationCompat.BigTextStyle().bigText(bodyText))
        }

        val notification = builder.build()

        try {
            notificationManager.notify(NOTIFICATION_ID_CONFIRM, notification)
        } catch (_: SecurityException) {
        }
    }

    fun cancelConfirmPaymentNotification() {
        try {
            notificationManager.cancel(NOTIFICATION_ID_CONFIRM)
        } catch (_: Exception) {
        }
    }

    private fun hasNotificationPermission(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            return ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        }
        return true
    }
}
