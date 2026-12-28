package com.spendguard.data

import com.spendguard.util.Months
import kotlinx.coroutines.flow.Flow
import java.time.YearMonth
import java.time.ZoneId

class PurchaseRepository(
    private val purchases: PurchaseDao,
    private val zone: () -> ZoneId = { ZoneId.systemDefault() },
) {
    fun totalsByApp(month: YearMonth): Flow<List<AppTotal>> {
        val r = Months.range(month, zone())
        return purchases.totalsByApp(r.first, r.second)
    }

    suspend fun totalForApp(pkg: String, month: YearMonth): AppTotal {
        val r = Months.range(month, zone())
        return purchases.totalForApp(pkg, r.first, r.second) ?: AppTotal(pkg, 0, 0)
    }

    /** All purchases from the start of [from] to the end of [to] (inclusive months). */
    fun purchasesBetween(from: YearMonth, to: YearMonth): Flow<List<Purchase>> =
        purchases.inRange(Months.range(from, zone()).first, Months.range(to, zone()).second)

    fun purchasesFor(pkg: String, month: YearMonth): Flow<List<Purchase>> {
        val r = Months.range(month, zone())
        return purchases.forAppInRange(pkg, r.first, r.second)
    }

    suspend fun all(): List<Purchase> = purchases.all()

    suspend fun insert(p: Purchase): Long = purchases.insert(p)
    suspend fun update(p: Purchase) = purchases.update(p)
    suspend fun delete(id: Long) = purchases.deleteById(id)

    /** Same app + same amount logged recently (e.g. two screenshots of one order). */
    suspend fun hasSimilarSince(pkg: String, amountPaise: Long, since: Long): Boolean =
        purchases.countSimilarSince(pkg, amountPaise, since) > 0
}
