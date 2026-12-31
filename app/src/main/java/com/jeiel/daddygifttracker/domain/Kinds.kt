package com.jeiel.daddygifttracker.domain

enum class Tone { CELEBRATE, MOURN, PLAIN }

/** 봉투 앞면에 적는 말. */
data class EnvelopePhrase(val hanja: String, val hangul: String, val meaning: String)

data class Kind(val name: String, val tone: Tone, val money: String, val phrases: List<EnvelopePhrase> = emptyList())

object Kinds {
    val all = listOf(
        Kind(
            "결혼", Tone.CELEBRATE, "축의금", listOf(
                EnvelopePhrase("祝結婚", "축결혼", "결혼을 축하합니다"),
                EnvelopePhrase("祝華婚", "축화혼", "결혼을 축하합니다. 신부 쪽에 많이 씁니다"),
                EnvelopePhrase("祝聖婚", "축성혼", "교회·성당 결혼식에 씁니다"),
            )
        ),
        Kind(
            "장례", Tone.MOURN, "조의금", listOf(
                EnvelopePhrase("賻儀", "부의", "가장 널리 쓰는 말. 상가에 보태는 돈이라는 뜻입니다"),
                EnvelopePhrase("謹弔", "근조", "삼가 조의를 표합니다"),
                EnvelopePhrase("弔意", "조의", "슬퍼하는 마음"),
            )
        ),
        Kind(
            "돌잔치", Tone.CELEBRATE, "축하금", listOf(
                EnvelopePhrase("祝生日", "축생일", "첫 생일을 축하합니다"),
                EnvelopePhrase("祝福", "축복", "아이의 앞날을 축복합니다"),
            )
        ),
        Kind("생일", Tone.CELEBRATE, "축하금", listOf(EnvelopePhrase("祝生日", "축생일", "생일을 축하합니다"))),
        Kind(
            "환갑·칠순", Tone.CELEBRATE, "축하금", listOf(
                EnvelopePhrase("祝壽宴", "축수연", "환갑·칠순·팔순에 두루 씁니다"),
                EnvelopePhrase("祝回甲", "축회갑", "만 예순, 환갑"),
                EnvelopePhrase("祝古稀", "축고희", "일흔, 칠순"),
            )
        ),
        Kind("출산", Tone.CELEBRATE, "축하금", listOf(EnvelopePhrase("祝出産", "축출산", "출산을 축하합니다"))),
        Kind(
            "입학·졸업", Tone.CELEBRATE, "축하금", listOf(
                EnvelopePhrase("祝入學", "축입학", "입학을 축하합니다"),
                EnvelopePhrase("祝卒業", "축졸업", "졸업을 축하합니다"),
            )
        ),
        Kind(
            "개업·이사", Tone.CELEBRATE, "축하금", listOf(
                EnvelopePhrase("祝開業", "축개업", "개업을 축하합니다"),
                EnvelopePhrase("祝發展", "축발전", "번창을 빕니다"),
                EnvelopePhrase("祝入宅", "축입택", "새집으로 이사한 것을 축하합니다"),
            )
        ),
        Kind("병문안", Tone.PLAIN, "위로금", listOf(EnvelopePhrase("快癒", "쾌유", "빨리 낫기를 빕니다"))),
        Kind("명절", Tone.PLAIN, "용돈"),
        Kind("기타", Tone.PLAIN, "금액"),
    )

    private val byName = all.associateBy { it.name }

    fun of(name: String): Kind = byName[name] ?: Kind(name.ifBlank { "기타" }, Tone.PLAIN, "금액")

    val names = all.map { it.name }

    /** 다른 표에서 쓰는 말을 이 앱의 종류로 바꾼다. 짝이 없으면 적힌 그대로 둔다. */
    fun normalize(raw: String): String {
        val text = raw.trim()
        if (text.isEmpty()) return "기타"
        if (text in byName) return text
        return when {
            Regex("장례|조문|부고|상가|부친상|모친상|조모상|조부상|장인상|장모상|시부상|시모상|빙부상|빙모상|부의|조의").containsMatchIn(text) -> "장례"
            Regex("결혼|혼사|예식|축의|웨딩").containsMatchIn(text) -> "결혼"
            Regex("돌잔치|첫돌|^돌$").containsMatchIn(text) -> "돌잔치"
            Regex("환갑|회갑|칠순|고희|팔순|수연").containsMatchIn(text) -> "환갑·칠순"
            Regex("생일|생신").containsMatchIn(text) -> "생일"
            Regex("출산|백일").containsMatchIn(text) -> "출산"
            Regex("입학|졸업").containsMatchIn(text) -> "입학·졸업"
            Regex("개업|이사|집들이|개원").containsMatchIn(text) -> "개업·이사"
            Regex("병문안|입원|문병").containsMatchIn(text) -> "병문안"
            Regex("명절|설날|추석|세뱃돈").containsMatchIn(text) -> "명절"
            else -> text
        }
    }
}

object Relations {
    val all = listOf("가족", "친척", "회사", "친구", "동창", "모임", "교회", "이웃", "거래처", "기타")
}
