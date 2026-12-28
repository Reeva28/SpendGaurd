package com.spendguard.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface PurchaseDao {
    @Insert
    suspend fun insert(purchase: Purchase): Long

    @Update
    suspend fun update(purchase: Purchase)

    @Query("DELETE FROM purchases WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query(
        "SELECT packageName, SUM(amountPaise) AS totalPaise, COUNT(*) AS count FROM purchases " +
            "WHERE timestamp >= :from AND timestamp < :to GROUP BY packageName"
    )
    fun totalsByApp(from: Long, to: Long): Flow<List<AppTotal>>

    @Query(
        "SELECT packageName, SUM(amountPaise) AS totalPaise, COUNT(*) AS count FROM purchases " +
            "WHERE packageName = :pkg AND timestamp >= :from AND timestamp < :to GROUP BY packageName"
    )
    suspend fun totalForApp(pkg: String, from: Long, to: Long): AppTotal?

    @Query("SELECT * FROM purchases WHERE timestamp >= :from AND timestamp < :to ORDER BY timestamp DESC")
    fun inRange(from: Long, to: Long): Flow<List<Purchase>>

    @Query(
        "SELECT * FROM purchases WHERE packageName = :pkg AND timestamp >= :from AND timestamp < :to " +
            "ORDER BY timestamp DESC"
    )
    fun forAppInRange(pkg: String, from: Long, to: Long): Flow<List<Purchase>>

    @Query("SELECT * FROM purchases ORDER BY timestamp DESC")
    suspend fun all(): List<Purchase>

    @Query(
        "SELECT COUNT(*) FROM purchases WHERE packageName = :pkg AND amountPaise = :amountPaise " +
            "AND timestamp >= :since"
    )
    suspend fun countSimilarSince(pkg: String, amountPaise: Long, since: Long): Int
}

