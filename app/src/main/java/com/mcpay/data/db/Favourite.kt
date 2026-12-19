package com.mcpay.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Favourite entity (Blueprint Section 8 & Phase 3 Spec Section 6).
 * Stores favourite payees by their unique payeeKey (10-digit phone or lowercase UPI ID).
 */
@Entity(tableName = "favourites")
data class Favourite(
    @PrimaryKey
    val payeeKey: String,
)
