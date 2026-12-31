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

    private val NUMBERS = Regex("""[0-9,]+""")
    private val UNITS = Regex("""(?:([0-9]+(?:\.[0-9]+)?)억)?(?:([0-9]+(?:\.[0-9]+)?)만)?(?:([0-9]+)천)?([0-9]+)?""")

    /** 표에서 가져온 금액. [parse]가 받는 꼴에 더해 "10만원", "12만 5천", "₩50,000", "100000.0"도 읽는다. */
    fun parseLoose(raw: String): Long? {
        val text = raw.trim().removePrefix("₩").removePrefix("\\").replace(" ", "").removeSuffix("원")
        parse(text)?.let { return it }
        if (NUMBERS.findAll(text).any { ',' in it.value && !GROUPED.matches(it.value) }) return null
        val plain = text.replace(",", "")
        plain.toBigDecimalOrNull()?.let { number ->
            return runCatching { number.longValueExact() }.getOrNull()?.takeIf { it in 0..MAX_AMOUNT }
        }
        val match = UNITS.matchEntire(plain) ?: return null
        val scales = listOf(100_000_000L, 10_000L, 1_000L, 1L)
        val total = match.groupValues.drop(1).zip(scales).sumOf { (digits, scale) ->
            if (digits.isEmpty()) java.math.BigDecimal.ZERO else digits.toBigDecimal() * scale.toBigDecimal()
        }
        return runCatching { total.longValueExact() }.getOrNull()?.takeIf { it in 0..MAX_AMOUNT }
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

    private val FULL = Regex("""(\d{4}|\d{2})\s*[년.\-/]\s*(\d{1,2})\s*[월.\-/]\s*(\d{1,2})\s*[일.]?(?:\s.*)?""")
    private val MONTH_DAY = Regex("""(\d{1,2})\s*[월.\-/]\s*(\d{1,2})\s*[일.]?""")

    /**
     * 손으로 적은 날짜를 YYYY-MM-DD로 바꾼다. "20240315", "240315", "2024.3.15", "3/15", "3월 15일", "어제"를 읽는다.
     * 연도가 없으면 [today]의 연도로 본다. 달력에 없는 날짜는 null.
     */
    fun parseLoose(raw: String, today: String): String? {
        val text = raw.trim()
        when (text) {
            "오늘" -> return today
            "어제" -> return Days.plus(today, -1)
            "그제", "그저께" -> return Days.plus(today, -2)
            "내일" -> return Days.plus(today, 1)
            "모레" -> return Days.plus(today, 2)
        }
        val digits = text.takeIf { it.isNotEmpty() && it.all { c -> c in '0'..'9' } }
        val parts = when {
            digits?.length == 8 -> listOf(digits.substring(0, 4), digits.substring(4, 6), digits.substring(6))
            digits?.length == 6 -> listOf(digits.substring(0, 2), digits.substring(2, 4), digits.substring(4))
            digits != null -> return null
            else -> FULL.matchEntire(text)?.groupValues?.drop(1)
                ?: MONTH_DAY.matchEntire(text)?.let { listOf(today.take(4)) + it.groupValues.drop(1) }
                ?: return null
        }
        val year = parts[0].toInt().let { short ->
            // 두 자리 연도는 내년까지는 2000년대, 그 뒤는 1900년대로 본다("78" → 1978).
            if (parts[0].length == 4) short else if (short <= today.take(4).toInt() % 100 + 1) 2000 + short else 1900 + short
        }
        return Days.format(year, parts[1].toInt(), parts[2].toInt()).takeIf(::isValid)
    }

    fun isLeapYear(year: Int): Boolean = (year % 4 == 0 && year % 100 != 0) || year % 400 == 0

    fun daysInMonth(year: Int, month: Int): Int = when (month) {
        2 -> if (isLeapYear(year)) 29 else 28
        4, 6, 9, 11 -> 30
        else -> 31
    }
}
