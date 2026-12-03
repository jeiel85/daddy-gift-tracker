package com.jeiel.daddygifttracker.domain

/**
 * 장부 입력값(금액·날짜) 검증 규칙. 화면 코드와 분리해 JVM 단위 테스트로 검증한다.
 */
object AmountInput {
    /** 한 건 금액 상한(1조 원 미만). 합계(sumOf)가 Long 범위를 넘지 않게 한다. */
    const val MAX_AMOUNT: Long = 999_999_999_999L

    private val GROUPED = Regex("""[0-9]{1,3}(,[0-9]{3})+""")

    /**
     * 사용자가 입력한 금액 문자열을 원 단위 Long으로 바꾼다.
     * - 빈 값은 0
     * - 쉼표·공백·"원"은 무시 ("50,000원" → 50000)
     * - 숫자가 아닌 문자, 음수, 상한 초과는 null (조용히 0으로 저장하지 않도록 호출부가 거부한다)
     */
    fun parse(raw: String): Long? {
        val compact = raw.trim()
            .removeSuffix("원")
            .replace(" ", "")
        // 쉼표는 3자리 묶음 규칙(첫 묶음 1~3자리, 이후 정확히 3자리)에 맞을 때만 받아들인다.
        // 그냥 지우면 "50,00"·"5,0000"이 5000·50000으로 조용히 저장된다.
        if (compact.contains(',') && !GROUPED.matches(compact)) return null
        val cleaned = compact.replace(",", "")
        if (cleaned.isEmpty()) return 0L
        if (!cleaned.all { it in '0'..'9' }) return null
        val value = cleaned.toLongOrNull() ?: return null
        return if (value > MAX_AMOUNT) null else value
    }
}

object DateInput {
    private val PATTERN = Regex("""\d{4}-\d{2}-\d{2}""")

    /** "YYYY-MM-DD" 형식이면서 실제 달력에 있는 날짜인지 확인한다 (2026-13-45, 2026-02-30 거부). */
    fun isValid(value: String): Boolean {
        if (!PATTERN.matches(value)) return false
        val (year, month, day) = value.split("-").map { it.toInt() }
        if (year < 1 || month !in 1..12) return false
        return day in 1..daysInMonth(year, month)
    }

    fun isLeapYear(year: Int): Boolean = (year % 4 == 0 && year % 100 != 0) || year % 400 == 0

    fun daysInMonth(year: Int, month: Int): Int = when (month) {
        2 -> if (isLeapYear(year)) 29 else 28
        4, 6, 9, 11 -> 30
        else -> 31
    }
}
