package com.mcpay.util

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object DateTimeUtils {

    /**
     * Formats timestamp into "Today, 10:42 AM", "Yesterday, 3:15 PM", or "dd MMM yyyy, hh:mm a"
     */
    fun formatRelativeDateTime(timestampMillis: Long): String {
        val now = Calendar.getInstance()
        val txTime = Calendar.getInstance().apply { timeInMillis = timestampMillis }

        val timeFormat = SimpleDateFormat("h:mm a", Locale.getDefault())
        val timeString = timeFormat.format(Date(timestampMillis))

        val isSameYear = now.get(Calendar.YEAR) == txTime.get(Calendar.YEAR)
        val isToday = isSameYear && now.get(Calendar.DAY_OF_YEAR) == txTime.get(Calendar.DAY_OF_YEAR)
        val isYesterday = isSameYear && (now.get(Calendar.DAY_OF_YEAR) - txTime.get(Calendar.DAY_OF_YEAR) == 1)

        return when {
            isToday -> "Today, $timeString"
            isYesterday -> "Yesterday, $timeString"
            else -> {
                val dateFormat = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())
                "${dateFormat.format(Date(timestampMillis))}, $timeString"
            }
        }
    }

    /**
     * Returns section title for grouping: "Today", "Yesterday", or "dd MMM yyyy"
     */
    fun getSectionHeader(timestampMillis: Long): String {
        val now = Calendar.getInstance()
        val txTime = Calendar.getInstance().apply { timeInMillis = timestampMillis }

        val isSameYear = now.get(Calendar.YEAR) == txTime.get(Calendar.YEAR)
        val isToday = isSameYear && now.get(Calendar.DAY_OF_YEAR) == txTime.get(Calendar.DAY_OF_YEAR)
        val isYesterday = isSameYear && (now.get(Calendar.DAY_OF_YEAR) - txTime.get(Calendar.DAY_OF_YEAR) == 1)

        return when {
            isToday -> "Today"
            isYesterday -> "Yesterday"
            else -> {
                val dateFormat = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())
                dateFormat.format(Date(timestampMillis))
            }
        }
    }

    fun formatDate(timestampMillis: Long): String {
        val dateFormat = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())
        return dateFormat.format(Date(timestampMillis))
    }

    fun formatTime(timestampMillis: Long): String {
        val timeFormat = SimpleDateFormat("h:mm a", Locale.getDefault())
        return timeFormat.format(Date(timestampMillis))
    }
}
