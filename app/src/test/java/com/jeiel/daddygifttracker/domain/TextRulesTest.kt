package com.jeiel.daddygifttracker.domain

import com.jeiel.daddygifttracker.data.Direction
import com.jeiel.daddygifttracker.data.LedgerRecord
import com.jeiel.daddygifttracker.data.Person
import com.jeiel.daddygifttracker.ui.components.Grouping
import androidx.compose.ui.text.AnnotatedString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TextRulesTest {
    private val today = "2026-12-31"

    @Test
    fun looseDates() {
        mapOf(
            "20240315" to "2024-03-15", "240315" to "2024-03-15", "2024.3.15" to "2024-03-15", "2024-03-15" to "2024-03-15",
            "2024년 3월 15일" to "2024-03-15", "24.3.15." to "2024-03-15", "3/15" to "2026-03-15", "3월 15일" to "2026-03-15",
            "어제" to "2026-12-30", "내일" to "2027-01-01", "780412" to "1978-04-12", "2024.3.15 14:00" to "2024-03-15",
        ).forEach { (raw, expected) -> assertEquals(raw, expected, DateInput.parseLoose(raw, today)) }
        listOf("", "20240230", "13월 1일", "123", "언젠가").forEach { assertNull(it, DateInput.parseLoose(it, today)) }
    }

    @Test
    fun looseAmounts() {
        mapOf(
            "10만원" to 100_000L, "10만" to 100_000L, "12만 5천" to 125_000L, "12만5000원" to 125_000L, "1.5만" to 15_000L,
            "₩50,000" to 50_000L, "100000.0" to 100_000L, "1억 2000만" to 120_000_000L, "5천원" to 5_000L, "" to 0L,
        ).forEach { (raw, expected) -> assertEquals(raw, expected, AmountInput.parseLoose(raw)) }
        listOf("화환", "-5만", "50,00", "1.55555만", "10만원 정도").forEach { assertNull(it, AmountInput.parseLoose(it)) }
    }

    @Test
    fun moneyReadsInKoreanUnits() {
        assertEquals("0원", Money.short(0))
        assertEquals("5,000원", Money.short(5_000))
        assertEquals("10만원", Money.short(100_000))
        assertEquals("12만 5,000원", Money.short(125_000))
        assertEquals("1억 2,000만원", Money.short(120_000_000))
        assertEquals("-3만원", Money.short(-30_000))
    }

    @Test
    fun nameSearch() {
        assertTrue(NameSearch.matches("ㄱㅁㅅ", "김민수"))
        assertTrue(NameSearch.matches("민수", "김민수"))
        assertTrue(NameSearch.matches("ㅁㅅ", "김민수"))
        assertTrue(NameSearch.matches("기", "김민수"))
        assertTrue(NameSearch.matches("김미", "김민수"))
        assertTrue(NameSearch.matches("김 민수", "김민수"))
        assertFalse(NameSearch.matches("김마", "김민수"))
        assertFalse(NameSearch.matches("ㅎ", "김민수"))
        assertFalse(NameSearch.matches("김민수철", "김민수"))
    }

    @Test
    fun daysAndAnniversaries() {
        assertEquals(1, Days.between("2026-12-31", "2027-01-01"))
        assertEquals("2024-02-29", Days.plus("2024-02-28", 1))
        assertEquals("2027-02-28", Days.nextAnnual("1980-02-29", today))
        assertEquals("2026-12-31", Days.nextAnnual("1980-12-31", today))
        assertEquals("2026년 12월 31일 목요일", Days.long(today))
        assertEquals("오후 1시 30분", Days.time("13:30"))
        assertEquals("오전 12시", Days.time("00:00"))
    }

    @Test
    fun groupingKeepsTheCursorOnTheSameDigit() {
        for (raw in listOf("", "1", "123", "1234", "123456", "1234567")) {
            val shown = Grouping.filter(AnnotatedString(raw))
            assertEquals(raw, shown.text.text.replace(",", ""))
            for (i in 0..raw.length) {
                val at = shown.offsetMapping.originalToTransformed(i)
                assertEquals("$raw@$i", raw.take(i), shown.text.text.take(at).replace(",", ""))
                assertEquals("$raw@$i", i, shown.offsetMapping.transformedToOriginal(at))
            }
            assertEquals(shown.text.text.length, shown.offsetMapping.originalToTransformed(raw.length))
        }
    }

    @Test
    fun hintsComeOnlyFromMyOwnLedger() {
        val people = (1..4).map { Person(it, "사람$it", "회사") }
        fun r(id: Int, person: Int, direction: Direction, kind: String, amount: Long, date: String) = LedgerRecord(id, person, direction, kind, amount, "", date)
        val records = listOf(
            r(1, 1, Direction.RECEIVED, "결혼", 70_000, "2020-01-01"), r(2, 1, Direction.RECEIVED, "장례", 50_000, "2024-01-01"),
            r(3, 2, Direction.GIVEN, "결혼", 50_000, "2024-01-01"), r(4, 3, Direction.GIVEN, "결혼", 100_000, "2024-01-01"),
            r(5, 4, Direction.GIVEN, "결혼", 300_000, "2024-01-01"),
        )
        val hints = Insights.hints(people[0], "회사", "결혼", people, records)
        assertEquals(70_000L, (hints[0] as AmountHint.FromPerson).amount)
        assertEquals(AmountHint.MyUsual("회사", "결혼", 3, 100_000), hints[1])
        assertEquals(50_000L, Insights.hints(people[0], "회사", "돌잔치", people, records).single().amount)
        assertTrue(Insights.hints(null, "친구", "결혼", people, records).isEmpty())
    }
}
