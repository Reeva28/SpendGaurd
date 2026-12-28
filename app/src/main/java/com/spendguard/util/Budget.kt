package com.spendguard.util

enum class BudgetStatus { NONE, OK, NEAR, OVER }

object Budget {
    const val NEAR_FRACTION = 0.8

    fun status(spentPaise: Long, budgetPaise: Long?): BudgetStatus = when {
        budgetPaise == null || budgetPaise <= 0 -> BudgetStatus.NONE
        spentPaise > budgetPaise -> BudgetStatus.OVER
        spentPaise >= budgetPaise * NEAR_FRACTION -> BudgetStatus.NEAR
        else -> BudgetStatus.OK
    }

    /** Fraction used, 0..1 (capped), for progress bars. */
    fun fraction(spentPaise: Long, budgetPaise: Long?): Float =
        if (budgetPaise == null || budgetPaise <= 0) 0f
        else (spentPaise.toFloat() / budgetPaise).coerceIn(0f, 1f)
}
