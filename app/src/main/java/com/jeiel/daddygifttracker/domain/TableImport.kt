package com.jeiel.daddygifttracker.domain

import com.jeiel.daddygifttracker.data.Direction

data class ImportRow(
    val name: String,
    val relation: String,
    val group: String,
    val phone: String,
    val direction: Direction,
    val kind: String,
    val amount: Long,
    val gift: String,
    val date: String,
    val place: String,
    val memo: String,
    val hostEvent: String,
)

data class SkippedRow(val line: Int, val reason: String)

data class ImportPreview(
    val rows: List<ImportRow>,
    val skipped: List<SkippedRow>,
    /** 표에 보냄/받음 칸이 없어 사용자가 고른 방향을 썼다. */
    val directionAssumed: Boolean,
    /** 금액이 모두 작아 만원 단위로 읽었다. */
    val inTenThousands: Boolean,
)

/** 다른 앱이나 직접 만든 표를 읽는다. 열 순서는 상관없고, 첫 줄(제목 줄)의 이름으로 칸을 알아본다. */
object TableImport {
    private enum class Column(vararg val names: String) {
        NAME("이름", "성명", "성함", "지인이름", "지인", "받는분", "보낸분", "보낸사람", "받는사람", "하객", "상대", "대상", "name"),
        DATE("날짜", "일자", "일시", "행사일", "경조일", "date"),
        KIND("종류", "경조사", "경조사유형", "경조사종류", "경조사명", "행사", "행사명", "유형", "내용", "항목"),
        RELATION("관계", "관계유형", "그룹", "분류"),
        GROUP("소속", "모임", "소속/모임", "회사", "직장"),
        AMOUNT("금액", "축의금", "부의금", "조의금", "부조금", "경조사비", "amount"),
        GIVEN("보낸금액", "보낸돈", "낸금액", "낸돈", "나간돈", "나간금액", "지출", "준금액", "준돈", "보냄"),
        RECEIVED("받은금액", "받은돈", "들어온돈", "들어온금액", "수입", "받음"),
        DIRECTION("구분", "방향", "입출금", "주고받음", "수입/지출", "입출"),
        GIFT("물품", "선물", "화환"),
        PLACE("장소", "위치"),
        MEMO("메모", "비고", "참고"),
        PHONE("전화번호", "연락처", "전화", "휴대폰", "핸드폰"),
        HOST("내행사"),
    }

    private val GIVEN_WORDS = listOf("보냄", "보낸", "나감", "나간", "지출", "출금", "줌", "준돈", "냄")
    private val RECEIVED_WORDS = listOf("받음", "받은", "들어옴", "들어온", "수입", "입금")

    fun read(bytes: ByteArray, assumed: Direction, today: String): ImportPreview {
        val tables = if (Xlsx.isXlsx(bytes)) Xlsx.sheets(bytes) else listOf(Csv.parse(Csv.decode(bytes)))
        return tables.firstNotNullOfOrNull { read(it, assumed, today) }
            ?: throw BackupFormatException("'이름'과 '금액' 제목이 있는 줄을 찾지 못했어요")
    }

    private fun header(row: List<String>): Map<Column, Int>? {
        val found = mutableMapOf<Column, Int>()
        row.forEachIndexed { index, cell ->
            val key = cell.replace(Regex("""\s|\(.*?\)"""), "").lowercase()
            Column.entries.firstOrNull { column -> key in column.names }?.let { found.putIfAbsent(it, index) }
        }
        val hasAmount = Column.AMOUNT in found || Column.GIVEN in found || Column.RECEIVED in found
        return found.takeIf { Column.NAME in it && hasAmount }
    }

    private fun read(table: List<List<String>>, assumed: Direction, today: String): ImportPreview? {
        val at = table.take(200).indexOfFirst { header(it) != null }
        // 1.1이 내보낸 파일은 인맥 표 다음에 기록 표가 온다. 앞부분에 없으면 전체를 찾는다.
        val start = if (at >= 0) at else table.indexOfFirst { header(it) != null }
        if (start < 0) return null
        val columns = header(table[start]) ?: return null
        val body = table.drop(start + 1)
        fun List<String>.at(column: Column): String =
            columns[column]?.let { getOrNull(it) }.orEmpty().let { if (it.length > 1 && it[0] == '\'' && it[1] in "=+-@") it.drop(1) else it }

        // '구분' 칸은 보냄/받음일 수도, 결혼/장례일 수도 있다.
        val directionColumn = Column.DIRECTION in columns && body.any { direction(it.at(Column.DIRECTION)) != null }
        val split = Column.GIVEN in columns || Column.RECEIVED in columns
        val amounts = body.flatMap { row -> listOf(Column.AMOUNT, Column.GIVEN, Column.RECEIVED).map { row.at(it) } }
            .filter { it.isNotBlank() }
        val plain = amounts.mapNotNull { AmountInput.parse(it) }.filter { it > 0 }
        val tenThousands = plain.isNotEmpty() && amounts.none { it.contains('만') } && plain.max() < 1_000

        val rows = mutableListOf<ImportRow>()
        val skipped = mutableListOf<SkippedRow>()
        body.forEachIndexed { index, row ->
            val line = start + index + 2
            if (row.all { it.isBlank() }) return@forEachIndexed
            val name = row.at(Column.NAME)
            if (name.isBlank()) { skipped += SkippedRow(line, "이름이 없음"); return@forEachIndexed }
            val rawDate = row.at(Column.DATE)
            val date = if (rawDate.isBlank()) "" else date(rawDate, today)
            if (date == null) { skipped += SkippedRow(line, "날짜를 읽지 못함: $rawDate"); return@forEachIndexed }

            fun amount(column: Column): Long? =
                AmountInput.parseLoose(row.at(column))?.let { if (tenThousands) it * 10_000 else it }

            val gift = row.at(Column.GIFT)
            val entries = if (split) {
                val given = amount(Column.GIVEN)
                val received = amount(Column.RECEIVED)
                if (given == null || received == null) null
                else listOf(Direction.GIVEN to given, Direction.RECEIVED to received).filter { it.second > 0 }
                    .ifEmpty { listOf(assumed to 0L) }
            } else {
                amount(Column.AMOUNT)?.let { listOf((if (directionColumn) direction(row.at(Column.DIRECTION)) else assumed) to it) }
            }
            if (entries == null) { skipped += SkippedRow(line, "금액을 읽지 못함"); return@forEachIndexed }

            val kind = row.at(Column.KIND).ifBlank { if (directionColumn) "" else row.at(Column.DIRECTION) }
            for ((direction, value) in entries) {
                if (direction == null) { skipped += SkippedRow(line, "보냄/받음을 읽지 못함"); continue }
                rows += ImportRow(
                    name = name, relation = row.at(Column.RELATION), group = row.at(Column.GROUP), phone = row.at(Column.PHONE),
                    direction = direction, kind = Kinds.normalize(kind), amount = value, gift = gift, date = date,
                    place = row.at(Column.PLACE), memo = row.at(Column.MEMO),
                    hostEvent = if (direction == Direction.RECEIVED) row.at(Column.HOST) else "",
                )
            }
        }
        return ImportPreview(rows, skipped, directionAssumed = !directionColumn && !split, inTenThousands = tenThousands)
    }

    private fun direction(raw: String): Direction? {
        val text = raw.replace(" ", "")
        return when {
            GIVEN_WORDS.any { text.startsWith(it) } -> Direction.GIVEN
            RECEIVED_WORDS.any { text.startsWith(it) } -> Direction.RECEIVED
            else -> null
        }
    }

    private fun date(raw: String, today: String): String? {
        // 엑셀은 날짜를 1899-12-30부터 센 날수로 저장한다. 1954년~2119년 사이만 날짜로 본다.
        raw.toDoubleOrNull()?.toInt()?.takeIf { it in 20_000..80_000 }?.let { return Days.plus("1899-12-30", it) }
        return DateInput.parseLoose(raw, today)
    }
}
