package com.jeiel.daddygifttracker.data

import android.app.Application
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** 1.1이 만든 표 그대로에서 시작해, 업데이트한 사용자의 장부가 하나도 빠지지 않는지 본다. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class MigrationTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    private fun version1(fill: (SQLiteDatabase) -> Unit): Ledger {
        val file = context.getDatabasePath("old.db").also { it.parentFile?.mkdirs() }
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            db.execSQL("CREATE TABLE persons (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, name TEXT NOT NULL, relationType TEXT NOT NULL, groupName TEXT NOT NULL, phone TEXT NOT NULL, memo TEXT NOT NULL, importance INTEGER NOT NULL, birthday TEXT NOT NULL, createdAt INTEGER NOT NULL)")
            db.execSQL("CREATE TABLE event_records (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, personId INTEGER NOT NULL, eventType TEXT NOT NULL, amountGiven INTEGER NOT NULL, amountReceived INTEGER NOT NULL, date TEXT NOT NULL, location TEXT NOT NULL, memo TEXT NOT NULL)")
            db.execSQL("CREATE TABLE relationship_reminders (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, personId INTEGER NOT NULL, title TEXT NOT NULL, reminderDate TEXT NOT NULL, isDone INTEGER NOT NULL)")
            fill(db)
            db.version = 1
        }
        val room = AppDatabase.open(context, "old.db")
        return try { runBlocking { LedgerRepository(room).snapshot() } } finally { room.close() }
    }

    @Test
    fun keepsEveryPersonRecordAndReminder() {
        val ledger = version1 { db ->
            db.execSQL("INSERT INTO persons VALUES (3,'김민수','회사','영업팀','010-1','메모',5,'1978-04-12',77)")
            db.execSQL("INSERT INTO event_records VALUES (1,3,'결혼',100000,0,'2024-05-20','강남','축하')")
            db.execSQL("INSERT INTO event_records VALUES (2,3,'장례',50000,70000,'2025-01-02','서울','')")
            db.execSQL("INSERT INTO event_records VALUES (3,3,'명절',0,0,'2025-02-02','','과일')")
            db.execSQL("INSERT INTO relationship_reminders VALUES (9,3,'돌잔치','2027-02-01',1)")
        }
        assertEquals(Person(3, "김민수", "회사", "영업팀", "010-1", "메모", 5, "1978-04-12", 77), ledger.people.single())
        assertEquals(
            setOf(
                listOf(Direction.GIVEN, "결혼", 100_000L, "2024-05-20", "강남", "축하"),
                listOf(Direction.GIVEN, "장례", 50_000L, "2025-01-02", "서울", ""),
                listOf(Direction.RECEIVED, "장례", 70_000L, "2025-01-02", "서울", ""),
                listOf(Direction.GIVEN, "명절", 0L, "2025-02-02", "", "과일"),
            ),
            ledger.records.map { listOf(it.direction, it.kind, it.amount, it.date, it.place, it.memo) }.toSet(),
        )
        assertEquals(4, ledger.records.size)
        assertTrue(ledger.records.all { it.personId == 3 })
        assertEquals(Schedule(9, 3, "돌잔치", "기타", "2027-02-01", isDone = true), ledger.schedules.single())
    }

    @Test
    fun orphanedRecordsGetANamelessOwnerInsteadOfFailing() {
        val ledger = version1 { db ->
            db.execSQL("INSERT INTO event_records VALUES (1,42,'결혼',0,30000,'2024-05-20','','')")
            db.execSQL("INSERT INTO relationship_reminders VALUES (1,43,'안부','2027-02-01',0)")
        }
        assertEquals(listOf(42, 43), ledger.people.map { it.id }.sorted())
        assertEquals(30_000L, ledger.records.single().amount)
    }
}
