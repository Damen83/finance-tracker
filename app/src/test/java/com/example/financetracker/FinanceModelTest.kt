package com.example.financetracker

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class FinanceModelTest {
    private fun e(kind: EntryKind, cents: Long, date: String = "2027-01-01", category: String = "Тест", note: String = "") =
        Entry(date = LocalDate.parse(date), kind = kind, cents = cents, category = category, account = "Карта", note = note)
    @Test fun exactMoney() {
        assertEquals(123450L, parseAmount("1 234,50"))
        assertEquals(1L, parseAmount("0,01"))
        assertEquals(100L, parseAmount("1"))
        assertNull(parseAmount("0"))
        assertNull(parseAmount("-3"))
        assertNull(parseAmount("1.123"))
        assertNull(parseAmount("1e6"))
        assertNull(parseAmount("1000000001"))
    }
    @Test fun totalsAndPeriods() {
        val all = listOf(e(EntryKind.INCOME, 12500), e(EntryKind.EXPENSE, 2550), e(EntryKind.EXPENSE, 1000, "2026-12-31"))
        val jan = entriesForMonth(all, YearMonth.of(2027,1))
        assertEquals(2, jan.size)
        assertEquals(Totals(12500,2550), totals(jan))
        assertEquals(9950L, totals(jan).balance)
        assertEquals(8950L, totals(all).balance)
        assertEquals(3550L, expensesByCategory(all).first().second)
    }
    @Test fun csvQuotesAndInjection() {
        val csv = exportCsv(listOf(e(EntryKind.EXPENSE, 150, note = "=1+1; \"тест\"")))
        assertTrue(csv.startsWith("\uFEFFДата"))
        assertTrue(csv.contains("\"1,5\""))
        assertTrue(csv.contains("'=1+1; \"\"тест\"\""))
    }
    @Test(expected = IllegalArgumentException::class) fun zeroRejected() {
        e(EntryKind.EXPENSE, 0)
    }
}
