package com.jeiel.daddygifttracker.domain

import com.jeiel.daddygifttracker.data.Direction
import com.jeiel.daddygifttracker.data.Ledger
import com.jeiel.daddygifttracker.data.LedgerRecord
import com.jeiel.daddygifttracker.data.Person
import com.jeiel.daddygifttracker.data.Schedule
import com.jeiel.daddygifttracker.domain.Insights.total

/** 다가오는 일. 일정이거나 생일이다. */
data class Upcoming(val date: String, val days: Int, val title: String, val person: Person?, val schedule: Schedule?)

/** 화면이 바로 쓸 수 있게 장부를 한 번 정리해 둔 것. */
class Book(val ledger: Ledger, val today: String) {
    val people: Map<Int, Person> = ledger.people.associateBy { it.id }
    val recordsByPerson: Map<Int, List<LedgerRecord>> = ledger.records.groupBy { it.personId }
    val balances: Map<Int, Balance> = ledger.people.associate { it.id to Insights.balance(recordsByPerson[it.id].orEmpty()) }

    val upcoming: List<Upcoming> = (
        ledger.schedules.filterNot { it.isDone }.map {
            Upcoming(it.date, Days.between(today, it.date), it.title.ifBlank { it.kind }, people[it.personId], it)
        } + ledger.people.filter { DateInput.isValid(it.birthday) }.map {
            val next = Days.nextAnnual(it.birthday, today)
            Upcoming(next, Days.between(today, next), "생일", it, null)
        }.filter { it.days <= BIRTHDAY_AHEAD }
        ).sortedWith(compareBy({ it.date }, { it.schedule?.time.orEmpty() }))

    fun name(personId: Int): String = people[personId]?.name ?: "이름 없음"

    fun yearTotal(year: String, direction: Direction): Long =
        ledger.records.filter { it.date.startsWith(year) }.total(direction)

    /** 이 사람과의 기록과 일정, 메모까지 훑어 찾는다. */
    fun find(query: String, record: LedgerRecord): Boolean {
        if (query.isBlank()) return true
        val person = people[record.personId]
        return NameSearch.matches(query, person?.name.orEmpty()) ||
            listOf(person?.groupName, person?.relationType, record.kind, record.place, record.memo, record.gift)
                .any { !it.isNullOrBlank() && it.contains(query.trim(), ignoreCase = true) }
    }

    private companion object {
        const val BIRTHDAY_AHEAD = 30
    }
}
