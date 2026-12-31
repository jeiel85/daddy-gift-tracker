package com.jeiel.daddygifttracker.viewmodel

import android.net.Uri
import com.jeiel.daddygifttracker.data.Direction
import com.jeiel.daddygifttracker.data.HostEvent
import com.jeiel.daddygifttracker.data.Ledger
import com.jeiel.daddygifttracker.data.LedgerRecord
import com.jeiel.daddygifttracker.data.Person
import com.jeiel.daddygifttracker.data.PersonRef
import com.jeiel.daddygifttracker.data.Schedule
import com.jeiel.daddygifttracker.data.Settings
import com.jeiel.daddygifttracker.domain.ImportPreview

/** 화면 아래에 잠깐 뜨는 알림. [undo]가 있으면 되돌리기 단추가 붙는다. */
class Notice(val text: String, val undo: (() -> Unit)? = null)

data class ImportState(val fileName: String, val direction: Direction, val preview: ImportPreview?, val error: String = "")

data class RestoreRequest(val fileName: String, val ledger: Ledger)

/** 화면이 부탁할 수 있는 일. 저장이 실패하면 [done]을 부르지 않고 알림을 띄운다. */
interface LedgerActions {
    fun saveRecord(record: LedgerRecord, person: PersonRef, doneSchedule: Schedule? = null, done: () -> Unit = {}, failed: () -> Unit = {})
    fun updateRecord(record: LedgerRecord)
    fun deleteRecord(record: LedgerRecord)
    fun savePerson(person: Person, done: (Int) -> Unit = {})
    fun deletePerson(person: Person)
    fun mergePerson(from: Person, into: Person, done: () -> Unit)
    fun saveSchedule(schedule: Schedule, person: PersonRef?, done: () -> Unit = {}, failed: () -> Unit = {})
    fun setScheduleDone(schedule: Schedule, done: Boolean)
    fun deleteSchedule(schedule: Schedule)
    fun saveHostEvent(event: HostEvent, done: (Int) -> Unit, failed: () -> Unit)
    fun deleteHostEvent(event: HostEvent)

    fun updateSettings(change: (Settings) -> Settings)
    fun chooseBackupFile(uri: Uri)
    fun stopAutoBackup()
    fun backUpNow()
    fun openBackup(uri: Uri)
    fun confirmRestore()
    fun cancelRestore()
    fun undoRestore()
    fun exportCsv(uri: Uri, hostEventId: Int? = null)
    fun openImport(uri: Uri)
    fun setImportDirection(direction: Direction)
    fun confirmImport(done: () -> Unit, failed: () -> Unit)
    fun closeImport()
    fun clearAll()
    fun notify(text: String)
}
