package com.jeiel.daddygifttracker.notification

import android.app.AlarmManager
import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.jeiel.daddygifttracker.data.Ledger
import com.jeiel.daddygifttracker.data.Person
import com.jeiel.daddygifttracker.data.Schedule
import com.jeiel.daddygifttracker.data.Settings
import com.jeiel.daddygifttracker.domain.Days
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.util.Calendar

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class RemindersTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val alarms = shadowOf(context.getSystemService(AlarmManager::class.java))
    private val settings = Settings()
    private val ledger = Ledger(
        people = listOf(Person(1, "김민수", "회사", birthday = "1978-04-12")),
        schedules = listOf(Schedule(5, 1, "큰딸 결혼식", "결혼", "2027-03-14", "13:30", "더채플")),
    )

    private fun at(year: Int, month: Int, day: Int, hour: Int) =
        Calendar.getInstance().apply { clear(); set(year, month - 1, day, hour, 0) }.timeInMillis

    private fun scheduled() = alarms.scheduledAlarms.map { it.triggerAtMs }.sorted()

    @Test
    fun schedulesEveSameDayAndBirthday() {
        Reminders.sync(context, ledger, settings, at(2026, 12, 31, 12))
        assertEquals(listOf(at(2027, 3, 13, 19), at(2027, 3, 14, 9), at(2027, 4, 12, 9)), scheduled())
    }

    @Test
    fun removingOrFinishingCancelsTheAlarm() {
        val now = at(2026, 12, 31, 12)
        Reminders.sync(context, ledger, settings, now)
        Reminders.sync(context, ledger.copy(schedules = ledger.schedules.map { it.copy(isDone = true) }), settings, now)
        assertEquals(listOf(at(2027, 4, 12, 9)), scheduled())
        Reminders.sync(context, Ledger(), settings, now)
        assertEquals(emptyList<Long>(), scheduled())
    }

    @Test
    fun openingTheAppJustAfterNineDoesNotPushALateBirthdayAlarmToNextYear() {
        Reminders.sync(context, ledger, settings, at(2027, 4, 11, 12))
        Reminders.sync(context, ledger, settings, at(2027, 4, 12, 9) + 60_000)
        assertEquals(listOf(at(2027, 4, 12, 9)), scheduled())
    }

    @Test
    fun textIsMadeFromTheLedgerAsItIsNow() {
        val eve = ReminderType.DAY_BEFORE.code(5)
        assertEquals(ReminderText("내일 김민수 · 큰딸 결혼식", "오후 1시 30분 · 더채플"), Reminders.text(eve, ledger, settings, "2027-03-13"))
        assertEquals("오늘 김민수 님 생일", Reminders.text(ReminderType.BIRTHDAY.code(1), ledger, settings, Days.today())?.title)
        assertNull(Reminders.text(eve, ledger.copy(schedules = emptyList()), settings, "2027-03-13"))
        assertNull(Reminders.text(eve, ledger, settings, "2027-03-20"))
        // 울리기 직전에 끈 알림은 이미 예약돼 있었어도 보이지 않는다.
        assertNull(Reminders.text(eve, ledger, settings.copy(notifyDayBefore = false), "2027-03-13"))
        assertNull(Reminders.text(ReminderType.SAME_DAY.code(5), ledger, settings.copy(notifySameDay = false), "2027-03-14"))
    }
}
