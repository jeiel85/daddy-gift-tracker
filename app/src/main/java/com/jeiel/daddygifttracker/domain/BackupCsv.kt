package com.jeiel.daddygifttracker.domain

import com.jeiel.daddygifttracker.data.EventRecord
import com.jeiel.daddygifttracker.data.Person

/**
 * CSV 백업 본문 생성. 모든 텍스트 필드는 RFC 4180 방식으로 따옴표로 감싸고 내부 따옴표는 두 번 쓴다.
 * (이전에는 이름·메모에 `"`가 들어가면 열이 밀려 백업이 깨졌다.)
 */
object BackupCsv {
    /** 엑셀(한국어 Windows)이 UTF-8로 읽도록 파일 맨 앞에 붙이는 BOM. 클립보드 본문에는 넣지 않는다. */
    const val UTF8_BOM = "﻿"

    fun quote(value: String): String = "\"" + value.replace("\"", "\"\"") + "\""

    fun build(persons: List<Person>, records: List<EventRecord>): String {
        val sb = StringBuilder()
        sb.append("# 경조사·인맥 장부 데이터 백업 파일\n")
        sb.append("# 인명 정보 및 경조사 지출 내역을 포함하고 있습니다. 소중히 관리하세요.\n\n")

        sb.append("비밀 인맥 정보\n")
        sb.append("ID,이름,관계유형,소속/모임,전화번호,중요도,생년월일(기념일),메모\n")
        for (p in persons) {
            sb.append(
                listOf(
                    p.id.toString(), quote(p.name), quote(p.relationType), quote(p.groupName),
                    quote(p.phone), p.importance.toString(), quote(p.birthday), quote(p.memo)
                ).joinToString(",")
            ).append('\n')
        }

        sb.append("\n\n")

        val namesById = persons.associate { it.id to it.name }
        sb.append("경조사 장부 기록\n")
        sb.append("기록ID,지인ID,지인이름,경조사유형,보낸금액,받은금액,날짜,장소,메모\n")
        for (r in records) {
            sb.append(
                listOf(
                    r.id.toString(), r.personId.toString(), quote(namesById[r.personId] ?: "알수없음"),
                    quote(r.eventType), r.amountGiven.toString(), r.amountReceived.toString(),
                    quote(r.date), quote(r.location), quote(r.memo)
                ).joinToString(",")
            ).append('\n')
        }
        return sb.toString()
    }
}
