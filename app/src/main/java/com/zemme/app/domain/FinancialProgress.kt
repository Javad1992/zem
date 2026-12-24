package com.zemme.app.domain

data class FinancialProgress(val total: Long, val paid: Long) {
    val remaining: Long get() = (total - paid).coerceAtLeast(0L)
    val fractionPaid: Float get() = if (total <= 0L) 0f else (paid.toDouble() / total).toFloat().coerceIn(0f, 1f)

    companion object {
        fun from(total: Long, payments: Iterable<Long>): FinancialProgress =
            FinancialProgress(total.coerceAtLeast(0L), payments.sumOf { it.coerceAtLeast(0L) })
    }
}
