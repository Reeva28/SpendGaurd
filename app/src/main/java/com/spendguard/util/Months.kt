package com.spendguard.util

import com.spendguard.data.Purchase
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object Months {
    /** [start, end) epoch millis of a calendar month in the given zone. */
    fun range(month: YearMonth, zone: ZoneId): Pair<Long, Long> {
        val start = month.atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val end = month.plusMonths(1).atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()
        return start to end
    }

    fun of(timestamp: Long, zone: ZoneId): YearMonth =
        YearMonth.from(Instant.ofEpochMilli(timestamp).atZone(zone))

    /** The [n] months ending at [end], oldest first. */
    fun lastN(end: YearMonth, n: Int): List<YearMonth> = (n - 1 downTo 0).map { end.minusMonths(it.toLong()) }

    /** Sum purchase amounts per month for the given months (months with no purchases get 0). */
    fun totalsPerMonth(purchases: List<Purchase>, months: List<YearMonth>, zone: ZoneId): List<Pair<YearMonth, Long>> {
        val sums = purchases.groupBy { of(it.timestamp, zone) }
            .mapValues { (_, list) -> list.sumOf { it.amountPaise } }
        return months.map { it to (sums[it] ?: 0L) }
    }

    fun label(month: YearMonth): String =
        month.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH))

    fun shortLabel(month: YearMonth): String =
        month.format(DateTimeFormatter.ofPattern("MMM", Locale.ENGLISH))

    fun monthName(month: YearMonth): String =
        month.format(DateTimeFormatter.ofPattern("MMMM", Locale.ENGLISH))
}
