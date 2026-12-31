package com.jeiel.daddygifttracker.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.jeiel.daddygifttracker.data.Direction
import com.jeiel.daddygifttracker.data.LedgerRecord
import com.jeiel.daddygifttracker.domain.Book
import com.jeiel.daddygifttracker.domain.Insights.total
import com.jeiel.daddygifttracker.domain.Money
import com.jeiel.daddygifttracker.ui.components.Centered
import com.jeiel.daddygifttracker.ui.components.Choice
import com.jeiel.daddygifttracker.ui.components.Empty
import com.jeiel.daddygifttracker.ui.components.SectionTitle
import com.jeiel.daddygifttracker.ui.components.TopBar
import com.jeiel.daddygifttracker.ui.theme.LocalInk

@Composable
fun StatsScreen(book: Book, go: Navigator) {
    val years = remember(book) { book.ledger.records.map { it.date.take(4) }.filter { it.isNotEmpty() }.distinct().sortedDescending() }
    var year by rememberSaveable { mutableStateOf(book.today.take(4).takeIf { it in years } ?: years.firstOrNull() ?: ALL) }
    val records = remember(book, year) { book.ledger.records.filter { year == ALL || it.date.startsWith(year) } }
    val ink = LocalInk.current
    Column(Modifier.fillMaxSize()) {
        TopBar("연도별 보기", go::back)
        Centered(Modifier.weight(1f)) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 32.dp)) {
                Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    (years + ALL).forEach { Choice(if (it == ALL) it else "${it}년", it == year, { year = it }) }
                }
                if (records.isEmpty()) Empty("아직 기록이 없어요", "기록을 남기면 해마다 얼마를 주고받았는지 보여요")
                else {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 24.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        Total("보낸 돈", records.total(Direction.GIVEN), ink.given, Modifier.weight(1f))
                        Total("받은 돈", records.total(Direction.RECEIVED), ink.received, Modifier.weight(1f))
                    }
                    if (year != ALL) {
                        SectionTitle("달마다")
                        Months(records)
                    }
                    SectionTitle("종류별")
                    Groups(records.groupBy { it.kind })
                    SectionTitle("관계별")
                    Groups(records.groupBy { book.people[it.personId]?.relationType?.ifBlank { null } ?: "적지 않음" })
                }
            }
        }
    }
}

private const val ALL = "전체"

/** 가운데 선 위로 받은 돈, 아래로 보낸 돈. */
@Composable
private fun Months(records: List<LedgerRecord>) {
    val ink = LocalInk.current
    val byMonth = records.groupBy { it.date.substring(5, 7).toInt() }
    val given = (1..12).map { byMonth[it].orEmpty().total(Direction.GIVEN) }
    val received = (1..12).map { byMonth[it].orEmpty().total(Direction.RECEIVED) }
    val top = maxOf(given.max(), received.max(), 1L).toFloat()
    val spoken = (1..12).filter { given[it - 1] + received[it - 1] > 0 }
        .joinToString(". ") { "${it}월 보냄 ${Money.short(given[it - 1])}, 받음 ${Money.short(received[it - 1])}" }
    Column(Modifier.padding(horizontal = 20.dp)) {
        Text("받음", style = MaterialTheme.typography.bodySmall, color = ink.received)
        Canvas(Modifier.fillMaxWidth().height(180.dp).semantics { contentDescription = spoken }) {
            val slot = size.width / 12
            val bar = slot * 0.5f
            val middle = size.height / 2
            repeat(12) { i ->
                val x = slot * i + (slot - bar) / 2
                // 큰 행사 한 번에 다른 달이 보이지 않게 되지 않도록, 기록이 있는 달은 적어도 3dp를 남긴다.
                fun height(amount: Long) = if (amount == 0L) 0f else maxOf(amount / top * (middle - 4.dp.toPx()), 3.dp.toPx())
                height(received[i]).let { drawRect(ink.received, Offset(x, middle - it), Size(bar, it)) }
                height(given[i]).let { drawRect(ink.given, Offset(x, middle), Size(bar, it)) }
            }
            drawLine(ink.line, Offset(0f, middle), Offset(size.width, middle), 1.dp.toPx())
        }
        Row(Modifier.fillMaxWidth()) {
            (1..12).forEach { Text("$it", Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = ink.soft, textAlign = TextAlign.Center, maxLines = 1) }
        }
        Text("보냄", style = MaterialTheme.typography.bodySmall, color = ink.given)
    }
}

@Composable
private fun Groups(groups: Map<String, List<LedgerRecord>>) {
    val ink = LocalInk.current
    val rows = groups.toList().sortedByDescending { (_, r) -> r.sumOf { it.amount } }
    val top = maxOf(rows.maxOf { (_, r) -> maxOf(r.total(Direction.GIVEN), r.total(Direction.RECEIVED)) }, 1L).toFloat()
    Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        rows.forEach { (name, records) ->
            Column {
                Row {
                    Text(name, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                    Text("${records.size}건", style = MaterialTheme.typography.bodySmall, color = ink.soft)
                }
                listOf(Direction.GIVEN to ink.given, Direction.RECEIVED to ink.received).forEach { (direction, color) ->
                    val amount = records.total(direction)
                    if (direction == Direction.GIVEN && records.all { it.amount == 0L }) Text("화환·선물만 있음", style = MaterialTheme.typography.bodySmall, color = ink.soft)
                    if (amount > 0) Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Canvas(Modifier.weight(1f).height(8.dp)) { drawRect(color, Offset.Zero, Size(size.width * (amount / top), size.height)) }
                        Text((if (direction == Direction.GIVEN) "보냄 " else "받음 ") + Money.short(amount), Modifier.padding(start = 12.dp), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}
