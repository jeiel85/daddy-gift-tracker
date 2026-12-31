package com.jeiel.daddygifttracker.domain

data class Invite(val kind: String, val title: String, val date: String, val time: String, val place: String)

/** 청첩장·부고 문자에서 종류, 날짜, 시각, 장소를 뽑는다. 못 찾은 칸은 비워 두고 사용자가 채운다. */
object InviteParser {
    private val FULL_DATE = Regex("""(\d{4})\s*[년.\-/]\s*(\d{1,2})\s*[월.\-/]\s*(\d{1,2})""")
    private val MONTH_DAY = Regex("""(\d{1,2})\s*월\s*(\d{1,2})\s*일""")
    private val CLOCK = Regex("""(오전|오후|낮|저녁|AM|PM)?\s*(\d{1,2})\s*(?:시\s*(?:(\d{1,2})\s*분|(반))?|:(\d{2}))""", RegexOption.IGNORE_CASE)
    private val PLACE_LABEL = Regex("""^[^가-힣A-Za-z0-9]*(?:빈\s*소|장\s*소|예\s*식\s*장|식\s*장|오시는\s*길|곳)(?:\s*[:：\])】|-]+|\s)\s*(.+)$""")
    private val PLACE_WORD = Regex("""웨딩|컨벤션|장례식장|예식장|호텔|성당|교회|회관|뷔페|병원""")
    private val DECEASED = Regex("""(?:故|고)\s*([가-힣]{2,4}?)\s*(?:님|씨|께서|\()""")

    fun parse(text: String, today: String): Invite {
        val lines = text.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val kind = when {
            Regex("부고|訃告|별세|소천|선종|빈\\s*소|발\\s*인|영면").containsMatchIn(text) -> "장례"
            Regex("돌잔치|첫돌|첫 돌|첫 생일|첫 번째 생일").containsMatchIn(text) -> "돌잔치"
            Regex("환갑|회갑|칠순|고희|팔순").containsMatchIn(text) -> "환갑·칠순"
            Regex("결혼|예식|화촉|웨딩|신랑|신부").containsMatchIn(text) -> "결혼"
            Regex("개업|개원|이전|집들이").containsMatchIn(text) -> "개업·이사"
            else -> "기타"
        }
        // 부고에는 별세일과 발인일이 함께 있다. 발인 전에 가야 하므로 발인을 고른다.
        val funeralAt = if (kind == "장례") lines.indexOfFirst { Regex("발\\s*인").containsMatchIn(it) } else -1
        val dateLines = if (funeralAt >= 0) lines.drop(funeralAt).take(2) + lines else lines
        val dateLine = dateLines.firstOrNull { findDate(it, today) != null }
        val date = dateLine?.let { findDate(it, today) }.orEmpty()
        val clock = dateLine?.let { line ->
            time(line.replace(FULL_DATE, " ").replace(MONTH_DAY, " "))
                ?: dateLines.getOrNull(dateLines.indexOf(dateLine) + 1)
                    ?.takeIf { findDate(it, today) == null }?.let(::time)
        }.orEmpty()
        val place = lines.firstNotNullOfOrNull { line -> PLACE_LABEL.find(line)?.groupValues?.get(1)?.trim() }
            ?: lines.firstOrNull { PLACE_WORD.containsMatchIn(it) && it.length <= 40 && !it.contains("http") }
            ?: ""
        return Invite(kind, title(text, kind), date, clock, place.take(60))
    }

    private fun title(text: String, kind: String): String = when (kind) {
        "장례" -> DECEASED.find(text)?.let { "고 ${it.groupValues[1]} 님 장례" } ?: "장례"
        "결혼" -> listOfNotNull(named("신랑", text), named("신부", text)).joinToString(" · ").ifEmpty { "결혼식" }
        "기타" -> ""
        else -> kind
    }

    private fun named(role: String, text: String): String? =
        Regex("""$role\s*[:：]?\s*([가-힣]{2,4})(?![가-힣])""").find(text)?.groupValues?.get(1)?.let { "$role $it" }

    private fun findDate(line: String, today: String): String? {
        FULL_DATE.find(line)?.destructured?.let { (y, m, d) ->
            return Days.format(y.toInt(), m.toInt(), d.toInt()).takeIf(DateInput::isValid)
        }
        val (m, d) = MONTH_DAY.find(line)?.destructured ?: return null
        val year = today.take(4).toInt()
        val thisYear = Days.format(year, m.toInt(), d.toInt()).takeIf(DateInput::isValid) ?: return null
        // 연도 없이 온 초대는 앞날이다. 12월에 받은 "1월 9일"은 내년으로 본다.
        return if (Days.between(today, thisYear) >= -30) thisYear else Days.format(year + 1, m.toInt(), d.toInt()).takeIf(DateInput::isValid)
    }

    /** 글에서 시각을 찾아 HH:mm으로. */
    fun time(line: String): String? {
        val match = CLOCK.find(line) ?: return null
        val (half, hourText, minuteText, thirty, colon) = match.destructured
        var hour = hourText.toInt()
        val minute = minuteText.toIntOrNull() ?: colon.toIntOrNull() ?: if (thirty.isNotEmpty()) 30 else 0
        val afternoon = half in listOf("오후", "저녁", "낮") || half.equals("PM", ignoreCase = true)
        if (afternoon && hour in 1..11 && !(half == "낮" && hour == 11)) hour += 12
        if ((half == "오전" || half.equals("AM", ignoreCase = true)) && hour == 12) hour = 0
        if (hour > 23 || minute > 59) return null
        return hour.toString().padStart(2, '0') + ":" + minute.toString().padStart(2, '0')
    }
}
