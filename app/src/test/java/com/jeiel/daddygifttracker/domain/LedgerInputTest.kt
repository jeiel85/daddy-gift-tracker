package com.jeiel.daddygifttracker.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LedgerInputTest {
    @Test
    fun parseAcceptsPlainCommaAndWonSuffix() {
        assertEquals(50_000L, AmountInput.parse("50000"))
        assertEquals(50_000L, AmountInput.parse("50,000"))
        assertEquals(100_000L, AmountInput.parse(" 100,000원 "))
        assertEquals(0L, AmountInput.parse(""))
        assertEquals(0L, AmountInput.parse("   "))
    }

    @Test
    fun parseRejectsInvalidInsteadOfZero() {
        assertNull(AmountInput.parse("-5000"))
        assertNull(AmountInput.parse("5.5"))
        assertNull(AmountInput.parse("5만"))
        assertNull(AmountInput.parse("abc"))
        assertNull(AmountInput.parse("99999999999999999999")) // Long 범위 초과
        assertNull(AmountInput.parse("1,000,000,000,000")) // 1조 원(상한 초과)
        assertEquals(AmountInput.MAX_AMOUNT, AmountInput.parse("999,999,999,999"))
    }

    @Test
    fun parseRejectsMisplacedCommasInsteadOfDroppingThem() {
        // 쉼표를 그냥 지우면 "50,00" → 5000, "5,0000" → 50000으로 조용히 저장됐다.
        assertNull(AmountInput.parse("50,00"))
        assertNull(AmountInput.parse("5,0000"))
        assertNull(AmountInput.parse(",500"))
        assertNull(AmountInput.parse("500,"))
        assertNull(AmountInput.parse("1,,000"))
        assertNull(AmountInput.parse("1000,000"))
        assertEquals(1_000L, AmountInput.parse("1,000"))
        assertEquals(1_234_567L, AmountInput.parse("1,234,567원"))
    }

    @Test
    fun dateValidationChecksRealCalendar() {
        assertTrue(DateInput.isValid("2026-06-15"))
        assertTrue(DateInput.isValid("2024-02-29"))
        assertFalse(DateInput.isValid("2026-02-29"))
        assertFalse(DateInput.isValid("2026-13-01"))
        assertFalse(DateInput.isValid("2026-04-31"))
        assertFalse(DateInput.isValid("2026-00-10"))
        assertFalse(DateInput.isValid("2026-6-15"))
        assertFalse(DateInput.isValid("2026/06/15"))
        assertFalse(DateInput.isValid(""))
    }
}
