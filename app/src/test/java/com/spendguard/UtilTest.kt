package com.spendguard

import com.spendguard.data.Purchase
import com.spendguard.data.PurchaseSource
import com.spendguard.util.Budget
import com.spendguard.util.BudgetStatus
import com.spendguard.util.Csv
import com.spendguard.util.Money
import com.spendguard.util.Months
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.ZoneId

class UtilTest {
    private val ist = ZoneId.of("Asia/Kolkata")

    private fun ts(y: Int, m: Int, d: Int, h: Int = 12, min: Int = 0) =
        LocalDateTime.of(y, m, d, h, min).atZone(ist).toInstant().toEpochMilli()

    @Test
    fun moneyFormatIndianGrouping() {
        assertEquals("₹459", Money.format(45900))
        assertEquals("₹459.50", Money.format(45950))
        assertEquals("₹3,459", Money.format(345900))
        assertEquals("₹1,23,456", Money.format(12345600))
        assertEquals("₹0", Money.format(0))
    }

    @Test
    fun moneyCompact() {
        assertEquals("₹950", Money.compact(95000))
        assertEquals("₹3.5k", Money.compact(345900))
        assertEquals("₹1.2L", Money.compact(12345600))
    }

    @Test
    fun moneyParseInput() {
        assertEquals(45900L, Money.parseRupees("459"))
        assertEquals(129950L, Money.parseRupees("1,299.50"))
        assertEquals(45900L, Money.parseRupees("₹459"))
        assertNull(Money.parseRupees("abc"))
        assertNull(Money.parseRupees("0"))
        assertEquals("459.5", Money.toInput(45950))
        assertEquals("459", Money.toInput(45900))
    }

    @Test
    fun monthRangeBoundariesInLocalZone() {
        val (start, end) = Months.range(YearMonth.of(2026, 11), ist)
        assertEquals(ts(2026, 11, 1, 0, 0), start)
        assertEquals(ts(2026, 12, 1, 0, 0), end)
        assertEquals(YearMonth.of(2026, 10), Months.of(ts(2026, 10, 31, 23, 59), ist))
    }

    @Test
    fun totalsPerMonth() {
        val list = listOf(
            Purchase(packageName = "a", amountPaise = 10000, timestamp = ts(2026, 11, 2), source = PurchaseSource.AUTO),
            Purchase(packageName = "b", amountPaise = 5000, timestamp = ts(2026, 11, 20), source = PurchaseSource.MANUAL),
            Purchase(packageName = "a", amountPaise = 7000, timestamp = ts(2026, 9, 5), source = PurchaseSource.AUTO),
        )
        val months = Months.lastN(YearMonth.of(2026, 11), 3)
        assertEquals(listOf(YearMonth.of(2026, 9), YearMonth.of(2026, 10), YearMonth.of(2026, 11)), months)
        assertEquals(listOf(7000L, 0L, 15000L), Months.totalsPerMonth(list, months, ist).map { it.second })
    }

    @Test
    fun budgetStatus() {
        assertEquals(BudgetStatus.NONE, Budget.status(100, null))
        assertEquals(BudgetStatus.OK, Budget.status(7900, 10000))
        assertEquals(BudgetStatus.NEAR, Budget.status(8000, 10000))
        assertEquals(BudgetStatus.NEAR, Budget.status(10000, 10000))
        assertEquals(BudgetStatus.OVER, Budget.status(10001, 10000))
        assertEquals(1f, Budget.fraction(20000, 10000))
    }

    @Test
    fun csvExport() {
        val p = Purchase(
            packageName = "in.swiggy.android", amountPaise = 45950, timestamp = ts(2026, 11, 6, 20, 15),
            source = PurchaseSource.AUTO, note = "dinner, \"biryani\"",
        )
        val csv = Csv.purchases(listOf(p), ist)
        assertEquals(
            "date,app,amount_inr,source,note\n2026-11-06 20:15,Swiggy,459.5,AUTO,\"dinner, \"\"biryani\"\"\"\n",
            csv,
        )
    }
}
