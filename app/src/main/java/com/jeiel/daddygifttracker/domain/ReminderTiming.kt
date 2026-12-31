package com.jeiel.daddygifttracker.domain

import java.util.Calendar
import java.util.TimeZone

/**
 * 알림 발송 시각 계산. 당일 알림은 오전 9시, 전날 알림은 봉투를 준비할 수 있게 저녁 7시에 울린다.
 */
object ReminderTiming {
    const val NOTIFY_HOUR = 9
    const val EVE_HOUR = 19

    /** 일회성 일정: 그 날짜 09:00. 형식이 틀리거나 이미 지났으면 null. */
    fun oneTimeTriggerMillis(date: String, nowMillis: Long, timeZone: TimeZone = TimeZone.getDefault()): Long? {
        if (!DateInput.isValid(date)) return null
        val (year, month, day) = date.split("-").map { it.toInt() }
        val trigger = at(year, month, day, timeZone)
        return if (trigger > nowMillis) trigger else null
    }

    /** 전날 19:00. 형식이 틀리거나 이미 지났으면 null. */
    fun dayBeforeTriggerMillis(date: String, nowMillis: Long, timeZone: TimeZone = TimeZone.getDefault()): Long? {
        if (!DateInput.isValid(date)) return null
        val (year, month, day) = Days.plus(date, -1).split("-").map { it.toInt() }
        return at(year, month, day, timeZone, EVE_HOUR).takeIf { it > nowMillis }
    }

    /**
     * 매년 반복(생일): 저장된 날짜의 연도는 출생 연도라 무시하고, 지금 이후 가장 가까운 월·일 09:00을 돌려준다.
     * 2월 29일생은 평년에 2월 28일로 알린다.
     */
    fun nextAnnualTriggerMillis(date: String, nowMillis: Long, timeZone: TimeZone = TimeZone.getDefault()): Long? {
        if (!DateInput.isValid(date)) return null
        val (_, month, day) = date.split("-").map { it.toInt() }
        val now = Calendar.getInstance(timeZone).apply { timeInMillis = nowMillis }
        var year = now.get(Calendar.YEAR)
        repeat(2) {
            val trigger = at(year, month, minOf(day, DateInput.daysInMonth(year, month)), timeZone)
            if (trigger > nowMillis) return trigger
            year += 1
        }
        return null
    }

    private fun at(year: Int, month: Int, day: Int, timeZone: TimeZone, hour: Int = NOTIFY_HOUR): Long =
        Calendar.getInstance(timeZone).apply {
            clear()
            set(year, month - 1, day, hour, 0, 0)
        }.timeInMillis
}
