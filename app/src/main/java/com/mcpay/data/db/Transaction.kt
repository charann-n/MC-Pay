package com.mcpay.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

enum class TransactionDirection {
    SENT,
    RECEIVED
}

enum class TransactionRail {
    IVR,
    USSD
}

enum class TransactionStatus {
    PENDING,
    SUCCESS,
    UNKNOWN,
    CANCELLED,
    FAILED
}

/**
 * Transaction Entity (Blueprint Section 8 & Phase 3 Spec Section 6).
 * All money amounts are stored as exact paise (Long?) - never floating point.
 */
@Entity(
    tableName = "transactions",
    indices = [
        Index(value = ["bankRefNo"]),
        Index(value = ["status"]),
        Index(value = ["timestamp"]),
        Index(value = ["payeeKey"])
    ]
)
data class Transaction(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val direction: TransactionDirection = TransactionDirection.SENT,
    val rail: TransactionRail = TransactionRail.IVR,
    val carrier: String,
    val payeeKey: String,
    val payeePhone: String? = null,
    val payeeUpiId: String? = null,
    val payeeName: String? = null,
    val amountPaise: Long? = null,
    val expectedAmountPaise: Long? = null,
    val status: TransactionStatus,
    val bankRefNo: String? = null,
    val timestamp: Long = System.currentTimeMillis(),
    val smsHash: String? = null,
)
