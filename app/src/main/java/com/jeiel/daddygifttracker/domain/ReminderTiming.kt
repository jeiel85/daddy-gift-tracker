package com.jeiel.daddygifttracker.domain

import java.util.Calendar
import java.util.TimeZone

/**
 * 알림 발송 시각 계산. 모든 알림은 해당 날짜 오전 9시에 울린다.
 */
object ReminderTiming {
    const val NOTIFY_HOUR = 9

    /** 일회성 일정: 그 날짜 09:00. 형식이 틀리거나 이미 지났으면 null. */
    fun oneTimeTriggerMillis(date: String, nowMillis: Long, timeZone: TimeZone = TimeZone.getDefault()): Long? {
        if (!DateInput.isValid(date)) return null
        val (year, month, day) = date.split("-").map { it.toInt() }
        val trigger = at(year, month, day, timeZone)
        return if (trigger > nowMillis) trigger else null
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

    private fun at(year: Int, month: Int, day: Int, timeZone: TimeZone): Long =
        Calendar.getInstance(timeZone).apply {
            clear()
            set(year, month - 1, day, NOTIFY_HOUR, 0, 0)
        }.timeInMillis
}
