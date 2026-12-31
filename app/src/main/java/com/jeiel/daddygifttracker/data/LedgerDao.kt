package com.jeiel.daddygifttracker.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

/**
 * 넣을 때 REPLACE를 쓰지 않는다. REPLACE는 있던 행을 지웠다 다시 넣어서,
 * 사람을 고치는 순간 외래 키 CASCADE로 그 사람의 기록이 모두 지워진다.
 */
@Dao
interface LedgerDao {
    @Query("SELECT * FROM persons ORDER BY name, id")
    fun people(): Flow<List<Person>>

    @Query("SELECT * FROM ledger_records ORDER BY date DESC, id DESC")
    fun records(): Flow<List<LedgerRecord>>

    @Query("SELECT * FROM host_events ORDER BY date DESC, id DESC")
    fun hostEvents(): Flow<List<HostEvent>>

    @Query("SELECT * FROM schedules ORDER BY date, time, id")
    fun schedules(): Flow<List<Schedule>>

    @Query("SELECT * FROM persons ORDER BY name, id")
    suspend fun peopleOnce(): List<Person>

    @Query("SELECT * FROM ledger_records ORDER BY date DESC, id DESC")
    suspend fun recordsOnce(): List<LedgerRecord>

    @Query("SELECT * FROM host_events ORDER BY date DESC, id DESC")
    suspend fun hostEventsOnce(): List<HostEvent>

    @Query("SELECT * FROM schedules ORDER BY date, time, id")
    suspend fun schedulesOnce(): List<Schedule>

    @Insert suspend fun insert(person: Person): Long
    @Insert suspend fun insert(record: LedgerRecord): Long
    @Insert suspend fun insert(event: HostEvent): Long
    @Insert suspend fun insert(schedule: Schedule): Long

    @Insert suspend fun insertPeople(items: List<Person>)
    @Insert suspend fun insertRecords(items: List<LedgerRecord>)
    @Insert suspend fun insertHostEvents(items: List<HostEvent>)
    @Insert suspend fun insertSchedules(items: List<Schedule>)

    @Update suspend fun update(person: Person)
    @Update suspend fun update(record: LedgerRecord)
    @Update suspend fun update(event: HostEvent)
    @Update suspend fun update(schedule: Schedule)

    @Delete suspend fun delete(person: Person)
    @Delete suspend fun delete(record: LedgerRecord)
    @Delete suspend fun delete(event: HostEvent)
    @Delete suspend fun delete(schedule: Schedule)

    @Query("UPDATE ledger_records SET personId = :to WHERE personId = :from")
    suspend fun moveRecords(from: Int, to: Int)

    @Query("UPDATE schedules SET personId = :to WHERE personId = :from")
    suspend fun moveSchedules(from: Int, to: Int)

    @Query("UPDATE ledger_records SET hostEventId = :eventId WHERE id IN (:recordIds)")
    suspend fun attachToHostEvent(recordIds: List<Int>, eventId: Int)

    @Query("DELETE FROM ledger_records") suspend fun clearRecords()
    @Query("DELETE FROM schedules") suspend fun clearSchedules()
    @Query("DELETE FROM host_events") suspend fun clearHostEvents()
    @Query("DELETE FROM persons") suspend fun clearPeople()
}
