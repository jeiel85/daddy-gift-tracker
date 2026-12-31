package com.jeiel.daddygifttracker.domain

import java.util.Calendar
import java.util.TimeZone

/** YYYY-MM-DD 문자열 날짜 계산. minSdk 24에는 java.time이 없어 필요한 만큼만 직접 센다. */
object Days {
    private const val WEEKDAYS = "일월화수목금토"

    // String.format은 기기 언어에 따라 아라비아 숫자가 아닌 숫자를 쓸 수 있다.
    fun format(year: Int, month: Int, day: Int): String =
        year.toString().padStart(4, '0') + "-" + month.toString().padStart(2, '0') + "-" + day.toString().padStart(2, '0')

    fun ofMillis(millis: Long, zone: TimeZone = TimeZone.getDefault()): String =
        Calendar.getInstance(zone).run {
            timeInMillis = millis
            format(get(Calendar.YEAR), get(Calendar.MONTH) + 1, get(Calendar.DAY_OF_MONTH))
        }

    fun today(): String = ofMillis(System.currentTimeMillis())

    private fun utc(date: String): Calendar {
        val (y, m, d) = date.split("-").map { it.toInt() }
        return Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { clear(); set(y, m - 1, d) }
    }

    /** 날짜 선택 창(Material)이 쓰는 UTC 자정. */
    fun toUtcMillis(date: String): Long = utc(date).timeInMillis

    fun fromUtcMillis(millis: Long): String = ofMillis(millis, TimeZone.getTimeZone("UTC"))

    fun plus(date: String, days: Int): String = fromUtcMillis(toUtcMillis(date) + days * 86_400_000L)

    /** [from]에서 [to]까지의 날수. 같은 날이면 0. */
    fun between(from: String, to: String): Int = ((toUtcMillis(to) - toUtcMillis(from)) / 86_400_000L).toInt()

    fun weekday(date: String): Char = WEEKDAYS[utc(date).get(Calendar.DAY_OF_WEEK) - 1]

    /** [date](연도는 출생 연도)의 월·일이 [today] 이후 처음 돌아오는 날. 2월 29일은 평년에 28일로 본다. */
    fun nextAnnual(date: String, today: String): String {
        val (_, month, day) = date.split("-").map { it.toInt() }
        fun inYear(year: Int) = format(year, month, minOf(day, DateInput.daysInMonth(year, month)))
        val thisYear = today.take(4).toInt()
        return inYear(thisYear).takeIf { it >= today } ?: inYear(thisYear + 1)
    }

    fun long(date: String): String {
        if (!DateInput.isValid(date)) return "날짜 모름"
        val (y, m, d) = date.split("-").map { it.toInt() }
        return "${y}년 ${m}월 ${d}일 ${weekday(date)}요일"
    }

    fun monthDay(date: String): String {
        val (_, m, d) = date.split("-").map { it.toInt() }
        return "${m}월 ${d}일"
    }

    /** "2024.3.15". 날짜를 모르면 "날짜 모름". */
    fun dotted(date: String): String {
        if (!DateInput.isValid(date)) return "날짜 모름"
        val (y, m, d) = date.split("-").map { it.toInt() }
        return "$y.$m.$d"
    }

    fun time(value: String): String {
        val parts = value.split(":").mapNotNull { it.toIntOrNull() }
        if (parts.size != 2) return ""
        val (hour, minute) = parts
        val half = if (hour < 12) "오전" else "오후"
        val shown = if (hour % 12 == 0) 12 else hour % 12
        return "$half ${shown}시" + if (minute == 0) "" else " ${minute}분"
    }
}
