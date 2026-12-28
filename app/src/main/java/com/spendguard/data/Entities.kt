package com.spendguard.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * AUTO = legacy (old screen-reading build), SCREENSHOT = amount read from a screenshot,
 * PROMPT = typed in the "Did you order?" sheet, MANUAL = added in the app.
 */
enum class PurchaseSource { AUTO, SCREENSHOT, PROMPT, MANUAL }

/** One order/purchase. Money is stored in paise (Long) to avoid floating point errors. */
@Entity(tableName = "purchases", indices = [Index("timestamp"), Index("packageName")])
data class Purchase(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val packageName: String,
    val amountPaise: Long,
    val timestamp: Long,
    val source: PurchaseSource,
    val note: String = "",
)

/** Aggregate row: total spent and number of orders for one app in a period. */
data class AppTotal(
    val packageName: String,
    val totalPaise: Long,
    val count: Int,
)
