package com.jeiel.daddygifttracker.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/** 표는 1.1부터 그대로다. importance는 1.1의 중요도(1~5)이고 지금은 4 이상을 '자주 챙기는 사람'으로 쓴다. */
@Entity(tableName = "persons")
data class Person(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String,
    val relationType: String = "",
    val groupName: String = "",
    val phone: String = "",
    val memo: String = "",
    val importance: Int = NORMAL,
    val birthday: String = "",
    val createdAt: Long = System.currentTimeMillis(),
) {
    val starred: Boolean get() = importance >= 4

    companion object {
        const val NORMAL = 3
        const val STARRED = 5
    }
}

enum class Direction { GIVEN, RECEIVED }

/** 주고받은 한 건. [date]는 YYYY-MM-DD이고, 언제인지 모르는 옛 기록은 빈 문자열이다. */
@Entity(
    tableName = "ledger_records",
    foreignKeys = [
        ForeignKey(Person::class, ["id"], ["personId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(HostEvent::class, ["id"], ["hostEventId"], onDelete = ForeignKey.SET_NULL),
    ],
    indices = [Index("personId"), Index("hostEventId")],
)
data class LedgerRecord(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val personId: Int,
    val direction: Direction,
    val kind: String,
    val amount: Long,
    val gift: String = "",
    val date: String,
    val place: String = "",
    val memo: String = "",
    val hostEventId: Int? = null,
    val thanked: Boolean = false,
)

/** 내가 치른 행사. 받은 봉투([LedgerRecord.hostEventId])를 묶는다. */
@Entity(tableName = "host_events")
data class HostEvent(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val title: String,
    val kind: String,
    val date: String,
    val place: String = "",
)

/** 앞으로 갈 경조사나 챙길 일. */
@Entity(
    tableName = "schedules",
    foreignKeys = [ForeignKey(Person::class, ["id"], ["personId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("personId")],
)
data class Schedule(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val personId: Int? = null,
    val title: String,
    val kind: String,
    val date: String,
    val time: String = "",
    val place: String = "",
    val memo: String = "",
    val isDone: Boolean = false,
)

/** 장부 전체. 백업·복원·화면 계산이 함께 쓴다. */
data class Ledger(
    val people: List<Person> = emptyList(),
    val records: List<LedgerRecord> = emptyList(),
    val hostEvents: List<HostEvent> = emptyList(),
    val schedules: List<Schedule> = emptyList(),
) {
    val isEmpty: Boolean get() = people.isEmpty() && records.isEmpty() && hostEvents.isEmpty() && schedules.isEmpty()
}
