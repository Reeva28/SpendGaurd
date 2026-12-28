package com.spendguard.util

import com.spendguard.data.AppCatalog
import com.spendguard.data.Purchase
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

object Csv {
    private val fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")

    fun purchases(list: List<Purchase>, zone: ZoneId): String {
        val sb = StringBuilder("date,app,amount_inr,source,note\n")
        for (p in list) {
            val date = Instant.ofEpochMilli(p.timestamp).atZone(zone).format(fmt)
            sb.append(date).append(',')
                .append(escape(AppCatalog.name(p.packageName))).append(',')
                .append(Money.toInput(p.amountPaise)).append(',')
                .append(p.source.name).append(',')
                .append(escape(p.note)).append('\n')
        }
        return sb.toString()
    }

    fun escape(value: String): String =
        if (value.any { it == ',' || it == '"' || it == '\n' }) {
            "\"" + value.replace("\"", "\"\"") + "\""
        } else {
            value
        }
}
