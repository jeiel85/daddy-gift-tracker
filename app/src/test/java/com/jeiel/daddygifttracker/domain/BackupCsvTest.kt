package com.jeiel.daddygifttracker.domain

import com.jeiel.daddygifttracker.data.EventRecord
import com.jeiel.daddygifttracker.data.Person
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupCsvTest {
    @Test
    fun quoteDoublesEmbeddedQuotes() {
        assertEquals("\"그는 \"\"형님\"\"\"", BackupCsv.quote("그는 \"형님\""))
        assertEquals("\"서울, 강남\"", BackupCsv.quote("서울, 강남"))
    }

    @Test
    fun buildKeepsColumnsWhenFieldsContainQuotesAndCommas() {
        val person = Person(
            id = 1, name = "김\"철수\"", relationType = "친구", groupName = "동창회, 1기",
            phone = "010-1234-5678", memo = "메모", importance = 3, birthday = "1975-05-10"
        )
        val record = EventRecord(
            id = 7, personId = 1, eventType = "결혼", amountGiven = 100_000, amountReceived = 0,
            date = "2026-06-15", location = "서울, 강남", memo = "\"축하\""
        )
        val csv = BackupCsv.build(listOf(person), listOf(record))

        assertTrue(csv.contains("1,\"김\"\"철수\"\"\",\"친구\",\"동창회, 1기\",\"010-1234-5678\",3,\"1975-05-10\",\"메모\"\n"))
        assertTrue(csv.contains("7,1,\"김\"\"철수\"\"\",\"결혼\",100000,0,\"2026-06-15\",\"서울, 강남\",\"\"\"축하\"\"\"\n"))
    }

    @Test
    fun recordOfUnknownPersonIsLabelled() {
        val record = EventRecord(
            id = 2, personId = 99, eventType = "장례", amountGiven = 50_000, amountReceived = 0,
            date = "2026-01-02", location = "", memo = ""
        )
        assertTrue(BackupCsv.build(emptyList(), listOf(record)).contains("2,99,\"알수없음\""))
    }
}
