package com.jeiel.daddygifttracker.domain

import org.xml.sax.Attributes
import org.xml.sax.InputSource
import org.xml.sax.helpers.DefaultHandler
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.StringReader
import java.util.zip.ZipInputStream
import javax.xml.parsers.SAXParserFactory

/** 엑셀 통합 문서(.xlsx)에서 시트별로 글자만 읽는다. 날짜는 엑셀 일련번호 그대로 나오고 [TableImport]가 바꾼다. */
object Xlsx {
    private const val MAX_UNPACKED = 60L * 1024 * 1024
    private val SHEET = Regex("""xl/worksheets/sheet(\d+)\.xml""")

    fun isXlsx(bytes: ByteArray): Boolean =
        bytes.size > 4 && bytes[0] == 'P'.code.toByte() && bytes[1] == 'K'.code.toByte()

    fun sheets(bytes: ByteArray): List<List<List<String>>> {
        val files = unpack(bytes)
        val shared = files["xl/sharedStrings.xml"]?.let { SharedStrings().also { h -> parse(it, h) }.items }.orEmpty()
        return files.keys
            .mapNotNull { name -> SHEET.matchEntire(name)?.let { it.groupValues[1].toInt() to name } }
            .sortedBy { it.first }
            .map { (_, name) -> Sheet(shared).also { parse(files.getValue(name), it) }.rows }
            .ifEmpty { throw IOException("엑셀 파일에서 시트를 찾지 못했어요") }
    }

    private fun unpack(bytes: ByteArray): Map<String, ByteArray> {
        val files = mutableMapOf<String, ByteArray>()
        var total = 0L
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                if (entry.name != "xl/sharedStrings.xml" && !SHEET.matches(entry.name)) continue
                val out = ByteArrayOutputStream()
                val buffer = ByteArray(16 * 1024)
                while (true) {
                    val n = zip.read(buffer)
                    if (n < 0) break
                    total += n
                    if (total > MAX_UNPACKED) throw IOException("엑셀 파일이 너무 커요")
                    out.write(buffer, 0, n)
                }
                files[entry.name] = out.toByteArray()
            }
        }
        return files
    }

    private fun parse(xml: ByteArray, handler: DefaultHandler) {
        SAXParserFactory.newInstance().newSAXParser().parse(InputSource(ByteArrayInputStream(xml)), handler)
    }

    /** 바깥 파일을 가리키는 선언이 있어도 읽으러 가지 않는다. */
    private open class SafeHandler : DefaultHandler() {
        override fun resolveEntity(publicId: String?, systemId: String?) = InputSource(StringReader(""))
        protected fun tag(localName: String?, qName: String?) = (qName?.takeIf { it.isNotEmpty() } ?: localName.orEmpty()).substringAfter(':')
    }

    private class SharedStrings : SafeHandler() {
        val items = mutableListOf<String>()
        private val text = StringBuilder()
        private var reading = false
        private var phonetic = false

        override fun startElement(uri: String?, localName: String?, qName: String?, attributes: Attributes) {
            when (tag(localName, qName)) {
                "si" -> text.clear()
                "rPh" -> phonetic = true
                "t" -> reading = !phonetic
            }
        }

        override fun characters(ch: CharArray, start: Int, length: Int) { if (reading) text.append(ch, start, length) }

        override fun endElement(uri: String?, localName: String?, qName: String?) {
            when (tag(localName, qName)) {
                "si" -> items.add(text.toString())
                "rPh" -> phonetic = false
                "t" -> reading = false
            }
        }
    }

    private class Sheet(private val shared: List<String>) : SafeHandler() {
        val rows = mutableListOf<List<String>>()
        private var row = mutableListOf<String>()
        private val text = StringBuilder()
        private var reading = false
        private var type = ""
        private var column = 0

        override fun startElement(uri: String?, localName: String?, qName: String?, attributes: Attributes) {
            when (tag(localName, qName)) {
                "row" -> { row = mutableListOf(); column = 0 }
                "c" -> {
                    type = attributes.getValue("t").orEmpty()
                    attributes.getValue("r")?.let { ref ->
                        column = ref.takeWhile { it.isLetter() }.fold(0) { n, c -> n * 26 + (c.uppercaseChar() - 'A' + 1) } - 1
                    }
                    text.clear()
                }
                "v", "t" -> reading = true
            }
        }

        override fun characters(ch: CharArray, start: Int, length: Int) { if (reading) text.append(ch, start, length) }

        override fun endElement(uri: String?, localName: String?, qName: String?) {
            when (tag(localName, qName)) {
                "v", "t" -> reading = false
                "c" -> {
                    if (column in 0..255) {
                        while (row.size < column) row.add("")
                        row.add(if (type == "s") shared.getOrElse(text.toString().trim().toIntOrNull() ?: -1) { "" }.trim() else text.toString().trim())
                    }
                    column++
                }
                "row" -> rows.add(row)
            }
        }
    }
}
