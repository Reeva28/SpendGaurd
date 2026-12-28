package com.spendguard.scan

import java.math.RoundingMode
import kotlin.math.abs

/** One OCR line with its bounding box (pixels). */
data class LineBox(val text: String, val left: Int, val top: Int, val right: Int, val bottom: Int) {
    val centerY: Float get() = (top + bottom) / 2f
    val height: Int get() = (bottom - top).coerceAtLeast(1)
}

/**
 * Rebuilds visual rows from OCR lines. Order screens put the label on the left and the amount on
 * the right ("To Pay ........ ₹459"); OCR often returns those as separate blocks, so lines whose
 * vertical centres line up are joined left-to-right into one row.
 */
object RowGrouper {
    fun group(lines: List<LineBox>): List<String> {
        val rows = mutableListOf<MutableList<LineBox>>()
        for (line in lines.filter { it.text.isNotBlank() }.sortedBy { it.centerY }) {
            val row = rows.lastOrNull()
            val ref = row?.first()
            if (ref != null && abs(line.centerY - ref.centerY) <= 0.6f * maxOf(ref.height, line.height)) {
                row.add(line)
            } else {
                rows.add(mutableListOf(line))
            }
        }
        return rows.map { r -> r.sortedBy { it.left }.joinToString("  ") { it.text.trim() } }
    }
}

data class ReceiptResult(
    val amountPaise: Long,
    /** Which label the amount was found next to, e.g. "to pay". */
    val label: String,
    /** The screen looks like an order-placed / payment-successful screen. */
    val looksConfirmed: Boolean,
)

/**
 * Pure, testable: finds the amount actually paid on an order / checkout screenshot.
 * The user always confirms the amount before it is saved, so a rare OCR slip is caught.
 */
object ReceiptParser {
    /** Highest priority first. "item total" / "subtotal" are deliberately absent (they exclude fees). */
    val LABELS = listOf(
        "to pay", "grand total", "order total", "total amount", "amount payable", "total payable",
        "net payable", "amount paid", "total paid", "you paid", "bill total", "net amount", "total",
    )

    /** Rows matched only by the generic "total" label are skipped if they contain one of these. */
    private val NOT_THE_TOTAL = listOf("item total", "items total", "subtotal", "sub total", "saving", "saved", "discount", "mrp")

    private val CONFIRM_WORDS = listOf(
        "order placed", "order confirmed", "order is confirmed", "order has been placed", "thank you",
        "payment successful", "paid successfully", "order received", "yay",
    )

    // ₹ / Rs / INR prefix. OCR sometimes renders ₹ as "%" right before the number.
    private val CURRENCY = Regex("""(?:₹|\brs\.?|\binr|%(?=\s?\d))\s*(\d[\d,]*(?:\.\d{1,2})?)""", RegexOption.IGNORE_CASE)

    // Bare number (used only right next to a label): not part of a time, date, phone or percentage.
    private val BARE = Regex("""(?<![\d:/.,])(\d{1,3}(?:,\d{2,3})+|\d{1,6})(\.\d{1,2})?(?![\d:/%]|\s?(?:items?|mins?|km|x\b))""", RegexOption.IGNORE_CASE)

    fun parse(rows: List<String>): ReceiptResult? {
        val lower = rows.map { it.lowercase().replace('\u00a0', ' ').trim() }.filter { it.isNotEmpty() }
        val confirmed = lower.any { r -> CONFIRM_WORDS.any { r.contains(it) } }

        for (label in LABELS) {
            for ((i, row) in lower.withIndex()) {
                val idx = row.indexOf(label)
                if (idx < 0) continue
                if (label == "total" && NOT_THE_TOTAL.any { row.contains(it) }) continue
                // Amount on the same row, after the label ("To Pay ₹459"), or before it ("₹459 TO PAY").
                val after = row.substring(idx + label.length)
                amountIn(after, allowBare = true)?.let { return ReceiptResult(it, label, confirmed) }
                amountIn(row.substring(0, idx), allowBare = false)?.let { return ReceiptResult(it, label, confirmed) }
                // Otherwise the next row or two, if they are just a number (amount wrapped below the label).
                for (j in i + 1..minOf(i + 2, lower.lastIndex)) {
                    val next = lower[j]
                    if (LABELS.any { next.contains(it) }) break
                    amountIn(next, allowBare = isMostlyNumber(next))?.let { return ReceiptResult(it, label, confirmed) }
                }
            }
        }
        return null
    }

    internal fun amountIn(text: String, allowBare: Boolean): Long? {
        CURRENCY.find(text)?.let { m -> toPaise(m.groupValues[1])?.takeIf { it > 0 }?.let { return it } }
        if (!allowBare) return null
        val m = BARE.find(text) ?: return null
        return toPaise(m.groupValues[1] + m.groupValues[2])?.takeIf { it > 0 }
    }

    private fun isMostlyNumber(text: String): Boolean {
        val letters = text.count { it.isLetter() }
        return letters <= 3 && text.any { it.isDigit() }
    }

    fun toPaise(number: String): Long? {
        val bd = number.replace(",", "").toBigDecimalOrNull() ?: return null
        return runCatching { bd.movePointRight(2).setScale(0, RoundingMode.HALF_UP).longValueExact() }.getOrNull()
    }
}
