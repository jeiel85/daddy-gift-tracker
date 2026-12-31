package com.jeiel.daddygifttracker.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class InviteParserTest {
    private val today = "2026-12-31"

    @Test
    fun weddingInvitation() = assertEquals(
        Invite("결혼", "신랑 김민수 · 신부 이서연", "2027-03-14", "13:30", "더채플 웨딩홀 3층 그랜드홀"),
        InviteParser.parse(
            """
            저희 두 사람이 결혼합니다
            신랑 김민수
            신부 이서연
            2027년 3월 14일 일요일 오후 1시 30분
            장소: 더채플 웨딩홀 3층 그랜드홀
            https://example.com/card
            """.trimIndent(), today,
        ),
    )

    @Test
    fun funeralUsesTheProcessionDateNotTheDateOfDeath() = assertEquals(
        Invite("장례", "고 홍길동 님 장례", "2027-01-02", "07:00", "서울병원 장례식장 5호실"),
        InviteParser.parse(
            """
            [부고]
            故 홍길동님께서 12월 31일 별세하셨기에 삼가 알려드립니다.
            빈소 : 서울병원 장례식장 5호실
            발인 : 1월 2일 오전 7시
            장지 : 추모공원
            """.trimIndent(), today,
        ),
    )

    @Test
    fun dateAndTimeOnSeparateLines() {
        val invite = InviteParser.parse("하준이의 첫 번째 생일에 초대합니다\n2027. 2. 6 (토)\n낮 12시\n파티오 뷔페", today)
        assertEquals(Invite("돌잔치", "돌잔치", "2027-02-06", "12:00", "파티오 뷔페"), invite)
    }

    @Test
    fun plainTextFindsNothing() {
        val invite = InviteParser.parse("다음 주에 밥 한번 먹자", today)
        assertEquals("" to "", invite.date to invite.place)
    }

    @Test
    fun typedTimes() {
        assertEquals("13:30", InviteParser.time("13:30"))
        assertEquals("15:00", InviteParser.time("오후 3시"))
        assertEquals("11:30", InviteParser.time("오전 11시 반"))
        assertEquals(null, InviteParser.time("25:00"))
    }
}
