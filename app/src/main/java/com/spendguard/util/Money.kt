package com.spendguard.util

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

object Money {
    private val symbols = DecimalFormatSymbols(Locale.ENGLISH)

    /** 345900 -> "₹3,459"; 45950 -> "₹459.50". Uses Indian digit grouping (₹1,23,456). */
    fun format(paise: Long): String {
        val negative = paise < 0
        val abs = kotlin.math.abs(paise)
        val rupees = abs / 100
        val rem = abs % 100
        val grouped = indianGrouping(rupees)
        val body = if (rem == 0L) grouped else grouped + "." + rem.toString().padStart(2, '0')
        return (if (negative) "-₹" else "₹") + body
    }

    /** Compact label for charts: ₹950, ₹3.4k, ₹1.2L */
    fun compact(paise: Long): String {
        val rupees = paise / 100.0
        val df = DecimalFormat("0.#", symbols)
        return when {
            rupees >= 100_000 -> "₹" + df.format(rupees / 100_000) + "L"
            rupees >= 1_000 -> "₹" + df.format(rupees / 1_000) + "k"
            else -> "₹" + df.format(rupees)
        }
    }

    /** Parse user input in rupees ("459", "1,299.50") into paise. Returns null for invalid/non-positive. */
    fun parseRupees(input: String): Long? {
        val clean = input.trim().replace(",", "").removePrefix("₹").trim()
        val bd = clean.toBigDecimalOrNull() ?: return null
        if (bd <= BigDecimal.ZERO) return null
        return runCatching { bd.movePointRight(2).setScale(0, RoundingMode.HALF_UP).longValueExact() }.getOrNull()
    }

    /** Paise -> plain rupee string for editing / CSV ("459" or "459.5"). */
    fun toInput(paise: Long): String =
        BigDecimal.valueOf(paise).movePointLeft(2).stripTrailingZeros().toPlainString()

    private fun indianGrouping(n: Long): String {
        val s = n.toString()
        if (s.length <= 3) return s
        val last3 = s.takeLast(3)
        val rest = s.dropLast(3)
        val parts = mutableListOf<String>()
        var i = rest.length
        while (i > 0) {
            val start = maxOf(0, i - 2)
            parts.add(0, rest.substring(start, i))
            i = start
        }
        return parts.joinToString(",") + "," + last3
    }
}
