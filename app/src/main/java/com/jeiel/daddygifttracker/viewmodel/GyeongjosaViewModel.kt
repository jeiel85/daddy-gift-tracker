package com.jeiel.daddygifttracker.viewmodel

import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Environment
import android.util.Log
import android.widget.Toast
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.jeiel.daddygifttracker.data.*
import com.jeiel.daddygifttracker.domain.BackupCsv
import com.jeiel.daddygifttracker.notification.ReminderScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class GyeongjosaViewModel(application: Application) : AndroidViewModel(application) {

    private val db = AppDatabase.getDatabase(application)
    private val repository = GyeongjosaRepository(
        db.personDao(),
        db.eventRecordDao(),
        db.relationshipReminderDao()
    )

    // Exposed Flows from Repo
    val persons: StateFlow<List<Person>> = repository.allPersons
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val records: StateFlow<List<EventRecord>> = repository.allEventRecords
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val reminders: StateFlow<List<RelationshipReminder>> = repository.allReminders
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // UI state for detail flows or calculations
    private val _selectedPersonId = MutableStateFlow<Int?>(null)
    val selectedPersonId = _selectedPersonId.asStateFlow()

    // Screen navigation helpers
    fun selectPerson(personId: Int) {
        _selectedPersonId.value = personId
    }

    init {
        // 앱을 열 때마다 저장된 일정 기준으로 알람을 다시 맞춘다(같은 요청 코드로 덮어써서 중복되지 않음).
        // 이전 버전에서 출생 연도 날짜로 예약하려다 건너뛴 생일 알림도 여기서 복구된다.
        viewModelScope.launch(Dispatchers.IO) {
            try {
                ReminderScheduler.restoreAll(getApplication(), repository)
            } catch (e: Exception) {
                Log.e("GyeongjosaViewModel", "Failed to restore reminders", e)
            }
        }
    }

    // Insert/Update/Delete operations with Notification Scheduling
    fun insertPerson(person: Person, onComplete: (Int) -> Unit = {}) {
        viewModelScope.launch {
            val id = repository.insertPerson(person).toInt()
            ReminderScheduler.scheduleBirthday(getApplication(), person.copy(id = id))
            onComplete(id)
        }
    }

    fun updatePerson(person: Person) {
        viewModelScope.launch {
            repository.updatePerson(person)
            // 생일이 비었으면 취소만, 있으면 다음 생일로 다시 예약한다.
            ReminderScheduler.scheduleBirthday(getApplication(), person)
        }
    }

    fun deletePerson(person: Person) {
        viewModelScope.launch {
            // 생일 알림뿐 아니라 이 지인의 일정 알림도 취소한다(삭제된 지인 알림이 계속 울리던 문제).
            ReminderScheduler.cancelBirthday(getApplication(), person.id)
            repository.getRemindersForPersonOnce(person.id).forEach {
                ReminderScheduler.cancelReminder(getApplication(), it.id)
            }
            repository.deletePerson(person)
        }
    }

    // Event operations
    fun insertEventRecord(record: EventRecord, onComplete: () -> Unit = {}) {
        viewModelScope.launch {
            repository.insertEventRecord(record)
            onComplete()
        }
    }

    fun updateEventRecord(record: EventRecord) {
        viewModelScope.launch {
            repository.updateEventRecord(record)
        }
    }

    fun deleteEventRecord(record: EventRecord) {
        viewModelScope.launch {
            repository.deleteEventRecord(record)
        }
    }

    // Reminders
    fun insertReminder(reminder: RelationshipReminder, onComplete: () -> Unit = {}) {
        viewModelScope.launch {
            val id = repository.insertReminder(reminder).toInt()
            val person = repository.getPersonByIdOneShot(reminder.personId)
            ReminderScheduler.scheduleReminder(getApplication(), reminder.copy(id = id), person)
            onComplete()
        }
    }

    fun toggleReminderDone(reminder: RelationshipReminder) {
        viewModelScope.launch {
            val updated = reminder.copy(isDone = !reminder.isDone)
            repository.updateReminder(updated)
            if (updated.isDone) {
                ReminderScheduler.cancelReminder(getApplication(), updated.id)
            } else {
                val person = repository.getPersonByIdOneShot(reminder.personId)
                ReminderScheduler.scheduleReminder(getApplication(), updated, person)
            }
        }
    }

    fun deleteReminder(reminder: RelationshipReminder) {
        viewModelScope.launch {
            ReminderScheduler.cancelReminder(getApplication(), reminder.id)
            repository.deleteReminder(reminder)
        }
    }

    // CSV Export Function
    fun exportToCSV(onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            try {
                val (fileName, csvContent, path) = withContext(Dispatchers.IO) {
                    // 설정 화면은 persons/records Flow를 구독하지 않아 .value가 빈 목록일 수 있다.
                    // 그 상태로 "백업 완료"를 띄우면 빈 백업이 남으므로 DB에서 직접 읽는다.
                    val csv = BackupCsv.build(repository.getAllPersonsOnce(), repository.getAllEventRecordsOnce())
                    val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
                    val name = "경조사장부백업_$timestamp.csv"
                    val directory = getApplication<Application>().getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS)
                        ?: throw IOException("외부 저장소를 사용할 수 없습니다.")
                    val file = File(directory, name)
                    file.parentFile?.mkdirs()
                    // BOM: 엑셀에서 한글이 깨지지 않게 한다.
                    file.writeText(BackupCsv.UTF8_BOM + csv, Charsets.UTF_8)
                    Triple(name, csv, file.absolutePath)
                }

                // Also copy to Clip board as fallback
                val clipboard = getApplication<Application>().getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                clipboard.setPrimaryClip(ClipData.newPlainText("gyeongjosa_csv_backup", csvContent))

                onResult(true, "클립보드 복사 및 내부 문서 폴더 저장 완료!\n파일: $fileName\n경로: $path")
            } catch (e: Exception) {
                Log.e("GyeongjosaViewModel", "Failed to export CSV", e)
                onResult(false, "오류가 발생했습니다: ${e.localizedMessage}")
            }
        }
    }

    // Reset Data Function
    fun resetAllData(onComplete: () -> Unit) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                // 구독하지 않는 StateFlow의 .value 대신 DB에서 읽어 모든 알람을 취소한다.
                repository.getAllPersonsOnce().forEach { ReminderScheduler.cancelBirthday(getApplication(), it.id) }
                repository.getAllRemindersOnce().forEach { ReminderScheduler.cancelReminder(getApplication(), it.id) }
                // clearAllTables()는 메인 스레드에서 부르면 IllegalStateException으로 앱이 죽는다.
                db.clearAllTables()
            }
            onComplete()
        }
    }
}
