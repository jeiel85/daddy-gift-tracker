package com.jeiel.daddygifttracker.data

import androidx.room.withTransaction
import com.jeiel.daddygifttracker.domain.ImportRow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

/** 기록할 상대. 장부에 있는 사람이면 [id], 처음 적는 사람이면 이름과 관계. */
data class PersonRef(val id: Int? = null, val name: String = "", val relation: String = "")

data class ImportResult(val added: Int, val duplicates: Int, val newPeople: Int)

class LedgerRepository(private val db: AppDatabase) {
    private val dao = db.dao()

    val ledger: Flow<Ledger> =
        combine(dao.people(), dao.records(), dao.hostEvents(), dao.schedules(), ::Ledger)

    suspend fun snapshot(): Ledger = db.withTransaction {
        Ledger(dao.peopleOnce(), dao.recordsOnce(), dao.hostEventsOnce(), dao.schedulesOnce())
    }

    private suspend fun resolve(ref: PersonRef): Int =
        ref.id ?: dao.insert(Person(name = ref.name.trim(), relationType = ref.relation)).toInt()

    /** 기록과 (처음이면) 사람을 함께 저장한다. [doneSchedule]을 주면 그 일정을 끝낸 것으로 바꾼다. */
    suspend fun saveRecord(record: LedgerRecord, person: PersonRef, doneSchedule: Schedule? = null): Int =
        db.withTransaction {
            val resolved = record.copy(personId = resolve(person))
            val id = if (record.id == 0) dao.insert(resolved).toInt() else record.id.also { dao.update(resolved) }
            doneSchedule?.let { dao.update(it.copy(isDone = true)) }
            id
        }

    suspend fun restoreRecord(record: LedgerRecord) { dao.insert(record) }
    suspend fun updateRecord(record: LedgerRecord) = dao.update(record)
    suspend fun deleteRecord(record: LedgerRecord) = dao.delete(record)

    suspend fun savePerson(person: Person): Int =
        if (person.id == 0) dao.insert(person).toInt() else person.id.also { dao.update(person) }

    /** 사람과 딸린 기록·일정을 지우고, 되돌릴 수 있게 지운 것을 돌려준다. */
    suspend fun deletePerson(person: Person): Ledger = db.withTransaction {
        val removed = Ledger(
            people = listOf(person),
            records = dao.recordsOnce().filter { it.personId == person.id },
            schedules = dao.schedulesOnce().filter { it.personId == person.id },
        )
        dao.delete(person)
        removed
    }

    suspend fun putBack(removed: Ledger) = db.withTransaction {
        dao.insertPeople(removed.people)
        dao.insertHostEvents(removed.hostEvents)
        dao.insertRecords(removed.records)
        dao.insertSchedules(removed.schedules)
    }

    /** [from]의 기록과 일정을 [into]로 옮기고 [from]을 지운다. 비어 있던 칸은 [from]의 값으로 채운다. */
    suspend fun merge(from: Person, into: Person) = db.withTransaction {
        require(from.id != into.id) { "같은 사람끼리는 합칠 수 없다" }
        dao.moveRecords(from.id, into.id)
        dao.moveSchedules(from.id, into.id)
        dao.update(
            into.copy(
                relationType = into.relationType.ifBlank { from.relationType },
                groupName = into.groupName.ifBlank { from.groupName },
                phone = into.phone.ifBlank { from.phone },
                birthday = into.birthday.ifBlank { from.birthday },
                memo = listOf(into.memo, from.memo).filter { it.isNotBlank() }.distinct().joinToString("\n"),
                importance = maxOf(into.importance, from.importance),
            )
        )
        dao.delete(from)
    }

    suspend fun saveSchedule(schedule: Schedule, person: PersonRef?): Int = db.withTransaction {
        val resolved = schedule.copy(personId = person?.let { resolve(it) })
        if (schedule.id == 0) dao.insert(resolved).toInt() else schedule.id.also { dao.update(resolved) }
    }

    suspend fun restoreSchedule(schedule: Schedule) { dao.insert(schedule) }
    suspend fun updateSchedule(schedule: Schedule) = dao.update(schedule)
    suspend fun deleteSchedule(schedule: Schedule) = dao.delete(schedule)

    suspend fun saveHostEvent(event: HostEvent): Int =
        if (event.id == 0) dao.insert(event).toInt() else event.id.also { dao.update(event) }

    /** 행사 묶음만 지운다. 받은 봉투 기록은 장부에 남는다. 묶여 있던 기록 번호를 돌려준다. */
    suspend fun deleteHostEvent(event: HostEvent): List<Int> = db.withTransaction {
        val ids = dao.recordsOnce().filter { it.hostEventId == event.id }.map { it.id }
        dao.delete(event)
        ids
    }

    suspend fun restoreHostEvent(event: HostEvent, recordIds: List<Int>) = db.withTransaction {
        dao.insert(event)
        // SQLite 바인딩 상한(구형 기기 999개)을 넘지 않게 나눈다.
        recordIds.chunked(500).forEach { dao.attachToHostEvent(it, event.id) }
    }

    suspend fun replaceAll(ledger: Ledger) = db.withTransaction {
        dao.clearRecords()
        dao.clearSchedules()
        dao.clearHostEvents()
        dao.clearPeople()
        putBack(ledger)
    }

    /**
     * 표에서 읽은 줄을 장부에 더한다. 이름이 같으면 같은 사람으로 보되, 관계가 적혀 있고 서로 다르면 다른 사람으로 둔다.
     * 이미 있는 것과 똑같은 기록은 건너뛰므로 같은 파일을 두 번 가져와도 늘어나지 않는다.
     */
    suspend fun importRows(rows: List<ImportRow>): ImportResult = db.withTransaction {
        val people = dao.peopleOnce().toMutableList()
        val before = dao.recordsOnce()
        val events = dao.hostEventsOnce().toMutableList()
        // 파일 안에서 같은 줄이 두 번 나오는 것은 실제로 두 건일 수 있어 개수로 비교한다.
        val titles = events.associate { it.id to it.title }
        val existing = before.groupingBy { it.key(titles[it.hostEventId].orEmpty()) }.eachCount().toMutableMap()
        var added = 0
        var duplicates = 0
        var newPeople = 0
        for (row in rows) {
            val sameName = people.filter { it.name == row.name }
            val match = sameName.firstOrNull { row.relation.isNotBlank() && it.relationType == row.relation }
                ?: sameName.firstOrNull { row.relation.isBlank() || it.relationType.isBlank() }
            val person = match ?: Person(
                name = row.name, relationType = row.relation, groupName = row.group, phone = row.phone,
            ).let { it.copy(id = dao.insert(it).toInt()) }.also { people += it; newPeople++ }

            val record = LedgerRecord(
                personId = person.id, direction = row.direction, kind = row.kind, amount = row.amount,
                gift = row.gift, date = row.date, place = row.place, memo = row.memo,
            )
            val key = record.key(row.hostEvent)
            val left = existing[key] ?: 0
            if (left > 0) {
                existing[key] = left - 1
                duplicates++
                continue
            }
            val eventId = if (row.hostEvent.isBlank()) null else {
                (events.firstOrNull { it.title == row.hostEvent }
                    ?: HostEvent(title = row.hostEvent, kind = row.kind, date = row.date)
                        .let { it.copy(id = dao.insert(it).toInt()) }.also { events += it }).id
            }
            dao.insert(record.copy(hostEventId = eventId))
            added++
        }
        ImportResult(added, duplicates, newPeople)
    }

    private fun LedgerRecord.key(event: String) = listOf(personId, direction, kind, amount, gift, date, place, memo, event)
}
