package com.jeiel.daddygifttracker.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class ReminderTimingTest {
    private val seoul = TimeZone.getTimeZone("Asia/Seoul")

    private fun millis(year: Int, month: Int, day: Int, hour: Int, minute: Int = 0): Long =
        Calendar.getInstance(seoul).apply {
            clear()
            set(year, month - 1, day, hour, minute, 0)
        }.timeInMillis

    @Test
    fun birthdayWithBirthYearSchedulesUpcomingOccurrence() {
        // 이전 구현은 "1975-05-10"을 1975년 날짜로 예약하려다 과거라서 건너뛰었다.
        val now = millis(2026, 3, 1, 12)
        assertEquals(millis(2026, 5, 10, 9), ReminderTiming.nextAnnualTriggerMillis("1975-05-10", now, seoul))
    }

    @Test
    fun birthdayAlreadyPassedThisYearRollsToNextYear() {
        val now = millis(2026, 12, 3, 12)
        assertEquals(millis(2027, 5, 10, 9), ReminderTiming.nextAnnualTriggerMillis("1975-05-10", now, seoul))
    }

    @Test
    fun birthdayTodayAfterNineRollsToNextYearAndBeforeNineStaysToday() {
        assertEquals(
            millis(2027, 12, 3, 9),
            ReminderTiming.nextAnnualTriggerMillis("1980-12-03", millis(2026, 12, 3, 9, 1), seoul)
        )
        assertEquals(
            millis(2026, 12, 3, 9),
            ReminderTiming.nextAnnualTriggerMillis("1980-12-03", millis(2026, 12, 3, 8, 59), seoul)
        )
    }

    @Test
    fun leapDayBirthdayFallsBackToFeb28InCommonYears() {
        val now = millis(2026, 1, 1, 0)
        assertEquals(millis(2026, 2, 28, 9), ReminderTiming.nextAnnualTriggerMillis("1984-02-29", now, seoul))
        val nowLeap = millis(2028, 1, 1, 0)
        assertEquals(millis(2028, 2, 29, 9), ReminderTiming.nextAnnualTriggerMillis("1984-02-29", nowLeap, seoul))
    }

    @Test
    fun yearEndBirthdayFromLateDecember() {
        val now = millis(2026, 12, 31, 10)
        assertEquals(millis(2027, 1, 1, 9), ReminderTiming.nextAnnualTriggerMillis("1990-01-01", now, seoul))
    }

    @Test
    fun oneTimeReminderInPastOrInvalidIsSkipped() {
        val now = millis(2026, 12, 3, 12)
        assertNull(ReminderTiming.oneTimeTriggerMillis("2026-12-02", now, seoul))
        assertNull(ReminderTiming.oneTimeTriggerMillis("2026-12-03", now, seoul)) // 오늘 09:00은 이미 지남
        assertNull(ReminderTiming.oneTimeTriggerMillis("2026-13-40", now, seoul))
        assertEquals(millis(2026, 12, 25, 9), ReminderTiming.oneTimeTriggerMillis("2026-12-25", now, seoul))
    }

    @Test
    fun invalidBirthdayIsSkipped() {
        assertNull(ReminderTiming.nextAnnualTriggerMillis("", millis(2026, 1, 1, 0), seoul))
        assertNull(ReminderTiming.nextAnnualTriggerMillis("1980-02-30", millis(2026, 1, 1, 0), seoul))
    }
}
