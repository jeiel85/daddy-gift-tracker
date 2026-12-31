package com.jeiel.daddygifttracker.domain

import com.jeiel.daddygifttracker.data.Direction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.nio.charset.Charset
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class TableImportTest {
    private val today = "2026-12-31"
    private fun read(text: String, direction: Direction = Direction.GIVEN) = TableImport.read(text.toByteArray(), direction, today)

    @Test
    fun readsAnyColumnOrderAndReportsBadRows() {
        val preview = read("우리 집 경조사\n\n금액,성명,일자,내용\n\"100,000\",김민수,2024.5.20,직장동료 결혼식\n5만원,이영희,,부친상\n많이,박철수,2024-01-01,결혼\n30000,,2024-01-01,결혼\n30000,최,2024-13-40,결혼")
        assertEquals(listOf("김민수" to 100_000L, "이영희" to 50_000L), preview.rows.map { it.name to it.amount })
        assertEquals(listOf("결혼", "장례"), preview.rows.map { it.kind })
        assertEquals("", preview.rows[1].date)
        assertEquals(listOf(6, 7, 8), preview.skipped.map { it.line })
        assertTrue(preview.directionAssumed)
        assertFalse(preview.inTenThousands)
    }

    @Test
    fun korExcelCsvInCp949() {
        val bytes = "이름,구분,금액\r\n김민수,받음,10\r\n이영희,보냄,5\r\n".toByteArray(Charset.forName("x-windows-949"))
        val preview = TableImport.read(bytes, Direction.GIVEN, today)
        assertEquals(listOf(Direction.RECEIVED, Direction.GIVEN), preview.rows.map { it.direction })
        assertEquals(listOf(100_000L, 50_000L), preview.rows.map { it.amount })
        assertTrue(preview.inTenThousands)
        assertFalse(preview.directionAssumed)
    }

    @Test
    fun divisionColumnCanMeanTheKindOfEvent() {
        val row = read("이름,구분,금액\n김민수,결혼,100000", Direction.RECEIVED).rows.single()
        assertEquals("결혼" to Direction.RECEIVED, row.kind to row.direction)
    }

    @Test
    fun readsTheFileVersion11Exported() {
        val old = """
            # 경조사·인맥 장부 데이터 백업 파일

            비밀 인맥 정보
            ID,이름,관계유형,소속/모임,전화번호,중요도,생년월일(기념일),메모
            1,"김철수","친구","동창회, 1기","010",3,"1975-05-10",""


            경조사 장부 기록
            기록ID,지인ID,지인이름,경조사유형,보낸금액,받은금액,날짜,장소,메모
            7,1,"김철수","결혼",100000,50000,"2026-06-15","서울, 강남","축하"
        """.trimIndent()
        val rows = read(old).rows
        assertEquals(listOf(Direction.GIVEN to 100_000L, Direction.RECEIVED to 50_000L), rows.map { it.direction to it.amount })
        assertEquals("서울, 강남", rows[0].place)
    }

    @Test
    fun fileWithoutHeadersIsRefused() {
        assertThrows(BackupFormatException::class.java) { read("김민수,100000\n이영희,50000") }
    }

    @Test
    fun csvQuotesAndNeutralisesFormulas() {
        assertEquals("\"서울, \"\"강남\"\"\"", Csv.quote("서울, \"강남\""))
        assertEquals("'=1+1", Csv.quote("=1+1"))
        assertEquals("=1+1", read("이름,금액,메모\n김,100000,'=1+1").rows.single().memo)
    }

    @Test
    fun readsXlsxWithSharedStringsGapsAndDateSerials() {
        val shared = "<sst><si><t>이름</t></si><si><t>날짜</t></si><si><t>금액</t></si><si><r><t>김</t></r><r><t>민수</t></r></si></sst>"
        val sheet = """<worksheet><sheetData>
            <row r="1"><c r="A1" t="s"><v>0</v></c><c r="C1" t="s"><v>1</v></c><c r="D1" t="s"><v>2</v></c></row>
            <row r="2"><c r="A2" t="s"><v>3</v></c><c r="C2"><v>45432</v></c><c r="D2"><v>100000</v></c></row>
            <row r="3"><c r="A3" t="inlineStr"><is><t>이영희</t></is></c><c r="D3"><v>50000</v></c></row>
            </sheetData></worksheet>"""
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            mapOf("xl/sharedStrings.xml" to shared, "xl/worksheets/sheet1.xml" to "<worksheet><sheetData/></worksheet>", "xl/worksheets/sheet2.xml" to sheet).forEach { (name, body) ->
                zip.putNextEntry(ZipEntry(name)); zip.write(body.toByteArray()); zip.closeEntry()
            }
        }
        val rows = TableImport.read(out.toByteArray(), Direction.GIVEN, today).rows
        assertEquals(listOf("김민수" to "2024-05-20", "이영희" to ""), rows.map { it.name to it.date })
    }
}
