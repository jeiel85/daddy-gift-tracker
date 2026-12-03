package com.jeiel.daddygifttracker.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.jeiel.daddygifttracker.data.AppDatabase
import com.jeiel.daddygifttracker.data.GyeongjosaRepository
import com.jeiel.daddygifttracker.data.Person
import com.jeiel.daddygifttracker.data.RelationshipReminder
import com.jeiel.daddygifttracker.domain.ReminderTiming
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * 생일·일정 알림의 예약/취소를 한곳에서 담당한다. 요청 코드는 기존 값(생일 id+100000, 일정 id+200000)을 유지한다.
 */
object ReminderScheduler {
    private const val BIRTHDAY_OFFSET = 100000
    private const val REMINDER_OFFSET = 200000

    fun scheduleBirthday(context: Context, person: Person) {
        cancelBirthday(context, person.id)
        if (person.birthday.isBlank()) return
        val trigger = ReminderTiming.nextAnnualTriggerMillis(person.birthday, System.currentTimeMillis()) ?: return
        NotificationHelper.scheduleAt(
            context = context,
            requestCode = person.id + BIRTHDAY_OFFSET,
            title = "🎂 생신 알림",
            message = "${person.name} (${person.relationType})님의 생신입니다. 마음이 담긴 인사를 전해 보세요.",
            triggerAtMillis = trigger,
            annualDate = person.birthday
        )
    }

    fun cancelBirthday(context: Context, personId: Int) {
        NotificationHelper.cancelReminder(context, personId + BIRTHDAY_OFFSET)
    }

    fun scheduleReminder(context: Context, reminder: RelationshipReminder, person: Person?) {
        if (reminder.isDone) return
        val trigger = ReminderTiming.oneTimeTriggerMillis(reminder.reminderDate, System.currentTimeMillis()) ?: return
        val name = person?.name ?: "인맥"
        val relation = person?.relationType ?: "기타"
        NotificationHelper.scheduleAt(
            context = context,
            requestCode = reminder.id + REMINDER_OFFSET,
            title = "📅 경조사/약속 일정 알림",
            message = "$name($relation) - ${reminder.title} 일정이 있습니다. 잊지 말고 챙기세요!",
            triggerAtMillis = trigger
        )
    }

    fun cancelReminder(context: Context, reminderId: Int) {
        NotificationHelper.cancelReminder(context, reminderId + REMINDER_OFFSET)
    }

    /** 재부팅·앱 업데이트로 사라진 알람을 DB 기준으로 다시 예약한다. */
    suspend fun restoreAll(context: Context, repository: GyeongjosaRepository) {
        val persons = repository.getAllPersonsOnce()
        val byId = persons.associateBy { it.id }
        persons.forEach { person ->
            // 이미 예약된 생일 알람은 그대로 둔다. 생일 당일 09:00 이후 앱을 열었는데 비정확 알람이 아직
            // 배달 전이면, 다시 예약하는 순간 내년으로 밀려 올해 알림이 사라진다.
            if (!NotificationHelper.isScheduled(context, person.id + BIRTHDAY_OFFSET)) {
                scheduleBirthday(context, person)
            }
        }
        repository.getAllRemindersOnce().forEach { scheduleReminder(context, it, byId[it.personId]) }
    }
}

/**
 * AlarmManager 알람은 재부팅하면 모두 지워진다. 부팅 완료·앱 업데이트 시 저장된 일정으로 다시 예약한다.
 */
class ReminderRestoreReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED && intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        val pending = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val db = AppDatabase.getDatabase(appContext)
                val repository = GyeongjosaRepository(db.personDao(), db.eventRecordDao(), db.relationshipReminderDao())
                ReminderScheduler.restoreAll(appContext, repository)
            } catch (e: Exception) {
                // 브로드캐스트 수신기는 사용자에게 보여줄 화면이 없다. 원인을 남기고 다음 앱 실행 때 다시 복원한다.
                Log.e("ReminderRestore", "Failed to restore reminders", e)
            } finally {
                pending.finish()
            }
        }
    }
}
