package com.jeiel.daddygifttracker.viewmodel

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.jeiel.daddygifttracker.LedgerApp
import com.jeiel.daddygifttracker.data.Direction
import com.jeiel.daddygifttracker.data.HostEvent
import com.jeiel.daddygifttracker.data.Ledger
import com.jeiel.daddygifttracker.data.LedgerRecord
import com.jeiel.daddygifttracker.data.Person
import com.jeiel.daddygifttracker.data.PersonRef
import com.jeiel.daddygifttracker.data.Schedule
import com.jeiel.daddygifttracker.data.Settings
import com.jeiel.daddygifttracker.domain.BackupFormatException
import com.jeiel.daddygifttracker.domain.BackupJson
import com.jeiel.daddygifttracker.domain.Book
import com.jeiel.daddygifttracker.domain.Csv
import com.jeiel.daddygifttracker.domain.Days
import com.jeiel.daddygifttracker.domain.TableImport
import com.jeiel.daddygifttracker.notification.Reminders
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class LedgerViewModel(application: Application) : AndroidViewModel(application), LedgerActions {
    private val app = application as LedgerApp
    private val repository = app.repository
    private val today = MutableStateFlow(Days.today())

    /** 처음 읽는 동안은 null이다. 빈 장부와 구별해 첫 화면이 깜빡이지 않게 한다. */
    val book: StateFlow<Book?> = combine(repository.ledger, today, ::Book)
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val settings: StateFlow<Settings> = app.settings.settings

    private val noticeChannel = Channel<Notice>(Channel.BUFFERED)
    val notices = noticeChannel.receiveAsFlow()

    val importState = MutableStateFlow<ImportState?>(null)
    private var importBytes: ByteArray? = null
    val restoreRequest = MutableStateFlow<RestoreRequest?>(null)
    val canUndoRestore = MutableStateFlow(false)

    /** 다른 앱에서 공유받은 청첩장·부고 글. */
    val sharedText = MutableStateFlow<String?>(null)

    init {
        viewModelScope.launch(Dispatchers.IO) {
            canUndoRestore.value = runCatching { app.files.safetyCopy() != null }.getOrDefault(false)
            runCatching { Reminders.sync(app, repository.snapshot(), settings.value) }
                .onFailure { Log.e(TAG, "알람을 맞추지 못함", it) }
        }
    }

    /** 앱을 열어 둔 채 날이 바뀌면 D-day를 다시 센다. */
    fun refreshToday() { today.value = Days.today() }

    private fun work(failure: String, onFailure: () -> Unit = {}, block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, failure, e)
                val reason = if (e is BackupFormatException) e.message.orEmpty() else failure
                noticeChannel.send(Notice(reason))
                onFailure()
            }
        }
    }

    /** 장부를 바꾸는 일. 끝나면 백업할 것이 생겼다고 적고 알람을 맞춘다. */
    private fun write(failure: String = "저장하지 못했어요", onFailure: () -> Unit = {}, block: suspend () -> Unit) =
        work(failure, onFailure) {
            block()
            withContext(Dispatchers.IO) {
                app.settings.update { it.copy(lastChangeAt = System.currentTimeMillis()) }
                Reminders.sync(app, repository.snapshot(), settings.value)
            }
        }

    private suspend fun say(text: String, undo: (() -> Unit)? = null) = noticeChannel.send(Notice(text, undo))

    override fun saveRecord(record: LedgerRecord, person: PersonRef, doneSchedule: Schedule?, done: () -> Unit, failed: () -> Unit) =
        write(onFailure = failed) { repository.saveRecord(record, person, doneSchedule); done() }

    override fun updateRecord(record: LedgerRecord) = write { repository.updateRecord(record) }

    override fun deleteRecord(record: LedgerRecord) = write("지우지 못했어요") {
        repository.deleteRecord(record)
        say("기록을 지웠어요") { write("되돌리지 못했어요") { repository.restoreRecord(record) } }
    }

    override fun savePerson(person: Person, done: (Int) -> Unit) = write { done(repository.savePerson(person)) }

    override fun deletePerson(person: Person) = write("지우지 못했어요") {
        val removed = repository.deletePerson(person)
        say("${person.name} 님을 지웠어요") { write("되돌리지 못했어요") { repository.putBack(removed) } }
    }

    override fun mergePerson(from: Person, into: Person, done: () -> Unit) = write("합치지 못했어요") {
        repository.merge(from, into)
        say("${into.name} 님으로 합쳤어요")
        done()
    }

    override fun saveSchedule(schedule: Schedule, person: PersonRef?, done: () -> Unit, failed: () -> Unit) =
        write(onFailure = failed) { repository.saveSchedule(schedule, person); done() }

    override fun setScheduleDone(schedule: Schedule, done: Boolean): Unit = write {
        repository.updateSchedule(schedule.copy(isDone = done))
        if (done) say("끝낸 일로 옮겼어요") { setScheduleDone(schedule, false) }
    }

    override fun deleteSchedule(schedule: Schedule) = write("지우지 못했어요") {
        repository.deleteSchedule(schedule)
        say("일정을 지웠어요") { write("되돌리지 못했어요") { repository.restoreSchedule(schedule) } }
    }

    override fun saveHostEvent(event: HostEvent, done: (Int) -> Unit, failed: () -> Unit) = write(onFailure = failed) { done(repository.saveHostEvent(event)) }

    override fun deleteHostEvent(event: HostEvent) = write("지우지 못했어요") {
        val ids = repository.deleteHostEvent(event)
        say("행사를 지웠어요. 받은 기록은 장부에 남아 있어요") {
            write("되돌리지 못했어요") { repository.restoreHostEvent(event, ids) }
        }
    }

    override fun updateSettings(change: (Settings) -> Settings) {
        val before = settings.value
        app.settings.update(change)
        val after = settings.value
        val alarmsChanged = before.notifyDayBefore != after.notifyDayBefore ||
            before.notifySameDay != after.notifySameDay || before.notifyBirthday != after.notifyBirthday
        if (alarmsChanged) work("알림을 바꾸지 못했어요") {
            withContext(Dispatchers.IO) { Reminders.sync(app, repository.snapshot(), after) }
        }
    }

    override fun chooseBackupFile(uri: Uri) = work("백업 파일을 만들지 못했어요") {
        withContext(Dispatchers.IO) {
            // 지속 권한을 주지 않는 저장소도 있다. 그런 곳은 나중에 쓰다 실패하면 화면에 알린다.
            runCatching {
                app.contentResolver.takePersistableUriPermission(
                    uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                )
            }.onFailure { Log.w(TAG, "지속 권한을 받지 못함", it) }
            app.settings.update { it.copy(backupUri = uri.toString(), backupName = app.files.displayName(uri), lastBackupAt = 0, backupError = "") }
        }
        backUp()
    }

    override fun stopAutoBackup() {
        app.settings.update { it.copy(backupUri = "", backupName = "", lastBackupAt = 0, backupError = "") }
    }

    override fun backUpNow() = work("백업하지 못했어요") { backUp() }

    private suspend fun backUp() {
        val ok = withContext(Dispatchers.IO) { app.backUp(force = true) }
        say(
            when {
                ok -> "백업했어요"
                settings.value.backupError.isNotEmpty() -> settings.value.backupError
                else -> "아직 백업할 기록이 없어요. 기록이 생기면 이 파일에 저장할게요"
            }
        )
    }

    override fun openBackup(uri: Uri) = work("백업 파일을 읽지 못했어요") {
        restoreRequest.value = withContext(Dispatchers.IO) {
            RestoreRequest(app.files.displayName(uri), BackupJson.read(String(app.files.read(uri), Charsets.UTF_8)))
        }
    }

    override fun confirmRestore() {
        val request = restoreRequest.value ?: return
        restoreRequest.value = null
        write("복원하지 못했어요. 장부는 그대로예요") {
            withContext(Dispatchers.IO) {
                val current = repository.snapshot()
                if (!current.isEmpty) app.files.saveSafetyCopy(current, System.currentTimeMillis())
                repository.replaceAll(request.ledger)
                canUndoRestore.value = !current.isEmpty
            }
            say("기록 ${request.ledger.records.size}건을 되살렸어요")
        }
    }

    override fun cancelRestore() { restoreRequest.value = null }

    override fun undoRestore() = write("되돌리지 못했어요") {
        withContext(Dispatchers.IO) {
            val before = app.files.safetyCopy() ?: throw BackupFormatException("되돌릴 장부가 없어요")
            repository.replaceAll(before)
            app.files.deleteSafetyCopy()
            canUndoRestore.value = false
        }
        say("복원하기 전 장부로 돌아왔어요")
    }

    override fun exportCsv(uri: Uri, hostEventId: Int?) = work("파일로 내보내지 못했어요") {
        val count = withContext(Dispatchers.IO) {
            val ledger = repository.snapshot()
            val records = if (hostEventId == null) ledger.records else ledger.records.filter { it.hostEventId == hostEventId }
            app.files.write(uri, Csv.write(ledger, records).toByteArray())
            records.size
        }
        say("기록 ${count}건을 내보냈어요")
    }

    override fun openImport(uri: Uri) = work("파일을 읽지 못했어요") {
        val name = withContext(Dispatchers.IO) {
            importBytes = app.files.read(uri)
            app.files.displayName(uri)
        }
        readImport(name, Direction.GIVEN)
    }

    override fun setImportDirection(direction: Direction) {
        val current = importState.value ?: return
        work("파일을 읽지 못했어요") { readImport(current.fileName, direction) }
    }

    private suspend fun readImport(name: String, direction: Direction) {
        val bytes = importBytes ?: return
        importState.value = withContext(Dispatchers.Default) {
            try {
                ImportState(name, direction, TableImport.read(bytes, direction, Days.today()))
            } catch (e: BackupFormatException) {
                ImportState(name, direction, null, e.message.orEmpty())
            } catch (e: Exception) {
                Log.w(TAG, "표를 읽지 못함", e)
                ImportState(name, direction, null, "이 파일은 읽을 수 없어요. 엑셀(.xlsx)이나 CSV로 저장해 주세요")
            }
        }
    }

    override fun confirmImport(done: () -> Unit, failed: () -> Unit) {
        val preview = importState.value?.preview ?: return
        write("가져오지 못했어요. 장부는 그대로예요", failed) {
            val result = repository.importRows(preview.rows)
            closeImport()
            say("${result.added}건을 가져왔어요" + if (result.duplicates > 0) ". 이미 있는 ${result.duplicates}건은 건너뛰었어요" else "")
            done()
        }
    }

    override fun closeImport() { importState.update { null }; importBytes = null }

    override fun clearAll() = write("지우지 못했어요") {
        withContext(Dispatchers.IO) {
            repository.replaceAll(Ledger())
            app.files.deleteSafetyCopy()
            canUndoRestore.value = false
        }
        say("장부를 모두 지웠어요")
    }

    override fun notify(text: String) { noticeChannel.trySend(Notice(text)) }

    private companion object {
        const val TAG = "Ledger"
    }
}
