package com.zemme.app

import com.zemme.app.domain.FinancialProgress
import org.junit.Assert.assertEquals
import org.junit.Test

class FinancialBalanceTest {
    @Test fun noPaymentsLeavesFullAmount() {
        assertEquals(250_000L, FinancialProgress.from(250_000L, emptyList()).remaining)
    }

    @Test fun partialPaymentsReduceBalance() {
        val progress = FinancialProgress.from(250_000L, listOf(50_000L, 75_000L))
        assertEquals(125_000L, progress.remaining)
        assertEquals(0.5f, progress.fractionPaid, 0.0001f)
    }

    @Test fun overpaymentNeverShowsNegativeBalance() {
        assertEquals(0L, FinancialProgress.from(100_000L, listOf(60_000L, 60_000L)).remaining)
    }

    @Test fun negativeAmountsAreIgnored() {
        assertEquals(100L, FinancialProgress.from(100L, listOf(-50L)).remaining)
    }
}
