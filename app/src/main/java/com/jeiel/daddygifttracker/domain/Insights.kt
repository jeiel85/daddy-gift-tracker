package com.jeiel.daddygifttracker.domain

import com.jeiel.daddygifttracker.data.Direction
import com.jeiel.daddygifttracker.data.LedgerRecord
import com.jeiel.daddygifttracker.data.Person

data class Balance(val given: Long, val received: Long, val count: Int, val lastDate: String) {
    /** 양수면 받은 쪽이 많다. */
    val difference: Long get() = received - given
}

/** 얼마를 낼지 정할 때 볼 근거. 앱이 정한 값이 아니라 모두 내 장부에 있는 기록이다. */
sealed interface AmountHint {
    val amount: Long

    data class FromPerson(val record: LedgerRecord) : AmountHint {
        override val amount get() = record.amount
    }

    data class MyUsual(val relation: String, val kind: String, val count: Int, override val amount: Long) : AmountHint
}

object Insights {
    fun balance(records: List<LedgerRecord>): Balance = Balance(
        given = records.total(Direction.GIVEN),
        received = records.total(Direction.RECEIVED),
        count = records.size,
        lastDate = records.maxOfOrNull { it.date }.orEmpty(),
    )

    fun List<LedgerRecord>.total(direction: Direction): Long =
        sumOf { if (it.direction == direction) it.amount else 0L }

    /**
     * 보낼 때 참고할 금액. 먼저 그 사람이 나에게 준 것(같은 종류가 있으면 그것, 없으면 가장 최근 것),
     * 그다음 같은 관계·같은 종류에 내가 보내 온 금액의 가운데 값(두 건 이상일 때만).
     */
    fun hints(person: Person?, relation: String, kind: String, people: List<Person>, records: List<LedgerRecord>): List<AmountHint> {
        val fromPerson = person?.let { p ->
            val received = records
                .filter { it.personId == p.id && it.direction == Direction.RECEIVED && it.amount > 0 }
                .sortedByDescending { it.date }
            received.firstOrNull { it.kind == kind } ?: received.firstOrNull()
        }
        val usual = relation.takeIf { it.isNotBlank() }?.let {
            val ids = people.filter { p -> p.relationType == relation }.map { p -> p.id }.toSet()
            val sent = records
                .filter { r -> r.personId in ids && r.direction == Direction.GIVEN && r.kind == kind && r.amount > 0 }
                .map { r -> r.amount }
                .sorted()
            if (sent.size < 2) null else AmountHint.MyUsual(relation, kind, sent.size, sent[(sent.size - 1) / 2])
        }
        return listOfNotNull(fromPerson?.let { AmountHint.FromPerson(it) }, usual)
    }
}
