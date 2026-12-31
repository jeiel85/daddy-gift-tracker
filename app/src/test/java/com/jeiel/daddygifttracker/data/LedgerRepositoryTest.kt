package com.jeiel.daddygifttracker.data

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.jeiel.daddygifttracker.domain.BackupJson
import com.jeiel.daddygifttracker.domain.Csv
import com.jeiel.daddygifttracker.domain.TableImport
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class LedgerRepositoryTest {
    private val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), AppDatabase::class.java).build()
    private val repository = LedgerRepository(db)

    @After fun close() = db.close()

    private fun record(amount: Long, direction: Direction = Direction.GIVEN, event: Int? = null, date: String = "2026-05-01") =
        LedgerRecord(personId = 0, direction = direction, kind = "결혼", amount = amount, date = date, hostEventId = event)

    @Test
    fun savingForANewNameCreatesThePerson() = runBlocking {
        repository.saveRecord(record(100_000), PersonRef(name = " 김민수 ", relation = "회사"))
        val ledger = repository.snapshot()
        assertEquals("김민수", ledger.people.single().name)
        assertEquals(ledger.people.single().id, ledger.records.single().personId)
    }

    @Test
    fun editingAPersonKeepsTheirRecords() = runBlocking {
        repository.saveRecord(record(100_000), PersonRef(name = "김민수"))
        repository.savePerson(repository.snapshot().people.single().copy(name = "김민수(영업)"))
        assertEquals(1, repository.snapshot().records.size)
    }

    @Test
    fun deletingAPersonCanBeUndone() = runBlocking {
        val event = repository.saveHostEvent(HostEvent(title = "결혼식", kind = "결혼", date = "2026-05-01"))
        repository.saveRecord(record(100_000, Direction.RECEIVED, event), PersonRef(name = "김민수"))
        repository.saveSchedule(Schedule(title = "돌", kind = "돌잔치", date = "2027-01-01"), PersonRef(repository.snapshot().people.single().id))
        val before = repository.snapshot()
        val removed = repository.deletePerson(before.people.single())
        assertTrue(repository.snapshot().run { people.isEmpty() && records.isEmpty() && schedules.isEmpty() })
        repository.putBack(removed)
        assertEquals(before, repository.snapshot())
    }

    @Test
    fun deletingAHostEventKeepsTheMoneyAndCanBeUndone() = runBlocking {
        val id = repository.saveHostEvent(HostEvent(title = "결혼식", kind = "결혼", date = "2026-05-01"))
        repository.saveRecord(record(100_000, Direction.RECEIVED, id), PersonRef(name = "김민수"))
        val before = repository.snapshot()
        val ids = repository.deleteHostEvent(before.hostEvents.single())
        assertNull(repository.snapshot().records.single().hostEventId)
        repository.restoreHostEvent(before.hostEvents.single(), ids)
        assertEquals(before, repository.snapshot())
    }

    @Test
    fun mergeMovesEverythingAndFillsBlanks() = runBlocking {
        repository.saveRecord(record(100_000), PersonRef(name = "김민수", relation = "회사"))
        repository.saveRecord(record(50_000), PersonRef(name = "민수"))
        val (a, b) = repository.snapshot().people.sortedBy { it.id }
        repository.merge(from = a, into = b)
        val ledger = repository.snapshot()
        assertEquals("민수" to "회사", ledger.people.single().run { name to relationType })
        assertTrue(ledger.records.size == 2 && ledger.records.all { it.personId == b.id })
    }

    @Test
    fun recordingAScheduleFinishesIt() = runBlocking {
        repository.saveSchedule(Schedule(title = "결혼식", kind = "결혼", date = "2026-05-01"), PersonRef(name = "김민수"))
        val ledger = repository.snapshot()
        repository.saveRecord(record(100_000), PersonRef(ledger.people.single().id), ledger.schedules.single())
        assertTrue(repository.snapshot().schedules.single().isDone)
    }

    @Test
    fun csvRoundTripAndImportingTwiceAddsNothing() = runBlocking {
        val event = repository.saveHostEvent(HostEvent(title = "큰아이 결혼식", kind = "결혼", date = "2026-05-01"))
        repository.saveRecord(record(100_000, Direction.RECEIVED, event), PersonRef(name = "김\"철\"수", relation = "회사"))
        // 같은 날 같은 금액을 두 번 준 것도 두 건이다.
        val person = repository.snapshot().people.single()
        repeat(2) { repository.saveRecord(record(50_000, date = ""), PersonRef(person.id)) }
        val before = repository.snapshot()
        val rows = TableImport.read(Csv.write(before).toByteArray(), Direction.GIVEN, "2026-12-31").rows

        assertEquals(ImportResult(0, 3, 0), repository.importRows(rows))
        repository.replaceAll(Ledger())
        assertEquals(ImportResult(3, 0, 1), repository.importRows(rows))
        val after = repository.snapshot()
        assertEquals(before.records.map { listOf(it.direction, it.kind, it.amount, it.date) }.sortedBy { it.toString() }, after.records.map { listOf(it.direction, it.kind, it.amount, it.date) }.sortedBy { it.toString() })
        assertEquals("큰아이 결혼식", after.hostEvents.single().title)
        assertEquals(1, after.records.count { it.hostEventId == after.hostEvents.single().id })
    }

    @Test
    fun sameMoneyOnTheSameDayForAnotherEventIsNotADuplicate() = runBlocking {
        fun rows(event: String) = TableImport.read("이름,구분,금액,날짜,내 행사\n김민수,받음,5만,2026-05-01,$event".toByteArray(), Direction.GIVEN, "2026-12-31").rows
        assertEquals(1, repository.importRows(rows("큰아이 결혼식")).added)
        assertEquals(1, repository.importRows(rows("작은아이 돌잔치")).added)
        assertEquals(ImportResult(0, 1, 0), repository.importRows(rows("큰아이 결혼식")))
        assertEquals(2, repository.snapshot().hostEvents.size)
    }

    @Test
    fun importKeepsSameNameWithDifferentRelationApart() = runBlocking {
        repository.savePerson(Person(name = "김민수", relationType = "회사"))
        val rows = TableImport.read("이름,관계,금액\n김민수,친구,5만\n김민수,회사,10만\n김민수,,3만".toByteArray(), Direction.GIVEN, "2026-12-31").rows
        repository.importRows(rows)
        val ledger = repository.snapshot()
        assertEquals(setOf("회사", "친구"), ledger.people.map { it.relationType }.toSet())
        assertEquals(2, ledger.people.size)
    }

    @Test
    fun backupRestoresExactly() = runBlocking {
        val event = repository.saveHostEvent(HostEvent(title = "결혼식", kind = "결혼", date = "2026-05-01"))
        repository.saveRecord(record(100_000, Direction.RECEIVED, event), PersonRef(name = "김민수"))
        repository.saveSchedule(Schedule(title = "모임", kind = "기타", date = "2027-01-01", time = "13:30"), null)
        val before = repository.snapshot()
        val text = BackupJson.write(before, 1)
        repository.replaceAll(Ledger())
        repository.replaceAll(BackupJson.read(text))
        assertEquals(before, repository.snapshot())
    }
}
