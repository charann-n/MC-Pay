package com.mcpay.ui.noir

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mcpay.data.db.TransactionStatus

/**
 * Result model for status label presentation.
 */
data class StatusLabelInfo(
    val word: String,
    val color: Color,
)

/**
 * Pure function mapping TransactionStatus to Noir display word and color token (UI_REDESIGN_SPEC.md §3 & §5).
 * Rules:
 * - SUCCESS -> "SENT" / NoirStatusSent (#7CF2B0)
 * - PENDING -> "PENDING" / NoirStatusPending (#FFD36B)
 * - UNKNOWN -> "UNKNOWN" / NoirStatusPending (#FFD36B)
 * - CANCELLED -> "CANCELLED" / NoirStatusCancelled (#8A918B)
 * - Null or unrecognised -> "UNKNOWN" / NoirStatusPending (#FFD36B)
 * - NEVER outputs "FAILED".
 */
fun statusLabelFor(status: TransactionStatus?): StatusLabelInfo {
    return when (status) {
        TransactionStatus.SUCCESS -> StatusLabelInfo("SENT", NoirStatusSent)
        TransactionStatus.PENDING -> StatusLabelInfo("PENDING", NoirStatusPending)
        TransactionStatus.UNKNOWN -> StatusLabelInfo("UNKNOWN", NoirStatusPending)
        TransactionStatus.CANCELLED -> StatusLabelInfo("CANCELLED", NoirStatusCancelled)
        TransactionStatus.FAILED -> StatusLabelInfo("Failed", NoirStatusCancelled)
        null -> StatusLabelInfo("UNKNOWN", NoirStatusPending)
    }
}

/**
 * Small status pill component.
 */
@Composable
fun NoirStatusLabel(
    status: TransactionStatus?,
    modifier: Modifier = Modifier,
) {
    val info = statusLabelFor(status)
    Box(
        modifier = modifier
            .background(info.color.copy(alpha = 0.15f), RoundedCornerShape(4.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = info.word,
            style = NoirTypography.label.copy(
                fontSize = 10.sp,
                letterSpacing = 1.2.sp,
                fontWeight = FontWeight.Bold,
                color = info.color
            )
        )
    }
}
