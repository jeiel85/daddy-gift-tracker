package com.jeiel.daddygifttracker.domain

import android.app.Application
import com.jeiel.daddygifttracker.data.Direction
import com.jeiel.daddygifttracker.data.Ledger
import com.jeiel.daddygifttracker.data.LedgerRecord
import com.jeiel.daddygifttracker.data.Person
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class BackupJsonTest {
    private val ledger = Ledger(
        listOf(Person(1, "김\"민수", "회사", createdAt = 5)),
        listOf(LedgerRecord(1, 1, Direction.RECEIVED, "결혼", 100_000, "", "2026-05-01", memo = "줄\n바꿈")),
    )

    @Test
    fun roundTrip() = assertEquals(ledger, BackupJson.read(BackupJson.write(ledger, 0)))

    @Test
    fun damagedOrForeignFilesAreRefused() {
        val good = BackupJson.write(ledger, 0)
        listOf(
            "", "안녕", "{}", """{"app":"other","version":1}""", good.dropLast(20),
            good.replace("\"version\":1", "\"version\":99"),
            good.replace("\"personId\":1", "\"personId\":2"),
            good.replace("2026-05-01", "2026-02-31"),
            good.replace("\"amount\":100000", "\"amount\":-1"),
            good.replace("RECEIVED", "LOST"),
        ).forEach { text -> assertThrows(text.take(40), BackupFormatException::class.java) { BackupJson.read(text) } }
    }
}
