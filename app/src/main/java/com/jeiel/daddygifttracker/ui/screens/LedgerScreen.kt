package com.jeiel.daddygifttracker.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.jeiel.daddygifttracker.data.Direction
import com.jeiel.daddygifttracker.data.LedgerRecord
import com.jeiel.daddygifttracker.data.Settings
import com.jeiel.daddygifttracker.domain.Book
import com.jeiel.daddygifttracker.domain.Days
import com.jeiel.daddygifttracker.domain.Insights.total
import com.jeiel.daddygifttracker.domain.Money
import com.jeiel.daddygifttracker.domain.Upcoming
import com.jeiel.daddygifttracker.ui.components.AppIcons
import com.jeiel.daddygifttracker.ui.components.Card
import com.jeiel.daddygifttracker.ui.components.Centered
import com.jeiel.daddygifttracker.ui.components.Choice
import com.jeiel.daddygifttracker.ui.components.Empty
import com.jeiel.daddygifttracker.ui.components.EnvelopeFront
import com.jeiel.daddygifttracker.ui.components.Line
import com.jeiel.daddygifttracker.ui.components.LineField
import com.jeiel.daddygifttracker.ui.components.PrimaryButton
import com.jeiel.daddygifttracker.ui.components.RecordRow
import com.jeiel.daddygifttracker.ui.components.SecondaryButton
import com.jeiel.daddygifttracker.ui.components.SectionTitle
import com.jeiel.daddygifttracker.ui.components.TopBar
import com.jeiel.daddygifttracker.ui.theme.LocalInk

@Composable
fun LedgerScreen(book: Book, settings: Settings, go: Navigator, pickBackup: () -> Unit) {
    if (book.ledger.isEmpty) return FirstRun(go, pickBackup)

    var searching by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf("전체") }
    var allUpcoming by rememberSaveable { mutableStateOf(false) }
    val months = remember(book, query, filter) {
        book.ledger.records
            .filter { filter == "전체" || (filter == "보냄") == (it.direction == Direction.GIVEN) }
            .filter { book.find(query, it) }
            .groupBy { it.date.take(7) }.toList()
    }

    Column(Modifier.fillMaxSize()) {
        TopBar("경조사 장부") {
            IconButton({ go.stats() }) { Icon(AppIcons.Chart, "연도별 보기") }
            IconButton({ searching = !searching; if (!searching) query = "" }) {
                Icon(if (searching) AppIcons.Close else AppIcons.Search, if (searching) "찾기 닫기" else "기록 찾기")
            }
        }
        Centered(Modifier.weight(1f)) {
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 104.dp)) {
                if (searching) item {
                    LineField(query, { query = it }, "기록 찾기", Modifier.padding(horizontal = 12.dp), placeholder = "이름, 초성, 장소, 메모")
                } else {
                    item { YearTotals(book, go) }
                    if (settings.backupError.isNotEmpty()) item {
                        Warning("자동 백업이 멈췄어요", settings.backupError) { go.more() }
                    } else if (settings.backupUri.isEmpty() && book.ledger.records.size >= 5) item {
                        Warning("아직 백업이 없어요", "휴대폰을 잃어버리거나 바꾸면 기록이 사라져요. 백업 파일을 정해 두세요") { go.more() }
                    }
                    if (book.upcoming.isNotEmpty()) {
                        item { SectionTitle("다가오는 일") }
                        val shown = if (allUpcoming) book.upcoming else book.upcoming.take(3)
                        item {
                            Card(Modifier.padding(horizontal = 16.dp)) {
                                shown.forEachIndexed { index, item ->
                                    if (index > 0) Line(Modifier.padding(start = 84.dp))
                                    UpcomingRow(item, book, go)
                                }
                                if (book.upcoming.size > 3) {
                                    Line()
                                    Text(
                                        if (allUpcoming) "접기" else "${book.upcoming.size - 3}개 더 보기",
                                        Modifier.fillMaxWidth().clickable { allUpcoming = !allUpcoming }.padding(horizontal = 20.dp, vertical = 14.dp),
                                        style = MaterialTheme.typography.bodyMedium, color = LocalInk.current.soft,
                                    )
                                }
                            }
                        }
                    }
                }
                item {
                    Row(Modifier.horizontalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, top = 24.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("전체", "보냄", "받음").forEach { Choice(it, filter == it, { filter = it }) }
                    }
                }
                if (months.isEmpty()) item {
                    if (query.isNotBlank()) Empty("찾는 기록이 없어요", "이름 일부나 초성으로 다시 찾아보세요")
                    else Empty("아직 적은 기록이 없어요", "아래 '기록하기'로 첫 기록을 남겨 보세요")
                }
                months.forEach { (month, records) ->
                    item(key = "month$month") { SectionTitle(monthTitle(month), trailing = monthSum(records)) }
                    items(records, key = { it.id }) { record ->
                        RecordRow(record, book.name(record.personId), recordDetail(record), { go.record(record.id) })
                    }
                }
            }
        }
    }
}

private fun monthTitle(month: String) =
    if (month.length == 7) "${month.take(4)}년 ${month.drop(5).toInt()}월" else "날짜 모름"

private fun monthSum(records: List<LedgerRecord>): String = listOf(
    "보냄" to records.total(Direction.GIVEN), "받음" to records.total(Direction.RECEIVED),
).filter { it.second > 0 }.joinToString("  ") { "${it.first} ${Money.short(it.second)}" }

fun recordDetail(record: LedgerRecord): String = listOf(
    record.kind,
    if (record.date.isEmpty()) "" else Days.monthDay(record.date),
    record.place,
    if (record.amount > 0) record.gift else "",
).filter { it.isNotBlank() }.joinToString(" · ")

@Composable
private fun YearTotals(book: Book, go: Navigator) {
    val year = book.today.take(4)
    Column(Modifier.fillMaxWidth().clickable { go.stats() }.padding(horizontal = 20.dp, vertical = 8.dp)) {
        Text("${year}년", style = MaterialTheme.typography.bodyMedium, color = LocalInk.current.soft)
        Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Total("보낸 돈", book.yearTotal(year, Direction.GIVEN), LocalInk.current.given, Modifier.weight(1f))
            Total("받은 돈", book.yearTotal(year, Direction.RECEIVED), LocalInk.current.received, Modifier.weight(1f))
        }
    }
}

@Composable
fun Total(label: String, amount: Long, color: Color, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(Money.short(amount), style = MaterialTheme.typography.headlineMedium, color = color)
        Text(label, style = MaterialTheme.typography.bodySmall, color = LocalInk.current.soft)
    }
}

@Composable
private fun Warning(title: String, body: String, onClick: () -> Unit) {
    Row(
        Modifier.padding(horizontal = 16.dp, vertical = 12.dp).fillMaxWidth().background(LocalInk.current.fill, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(body, style = MaterialTheme.typography.bodySmall, color = LocalInk.current.soft)
        }
        Icon(AppIcons.Forward, null, Modifier.padding(start = 8.dp), tint = LocalInk.current.soft)
    }
}

fun dDay(days: Int): String = when {
    days == 0 -> "오늘"
    days == 1 -> "내일"
    days > 0 -> "D-$days"
    else -> "${-days}일 지남"
}

@Composable
private fun UpcomingRow(item: Upcoming, book: Book, go: Navigator) {
    val ink = LocalInk.current
    Row(
        Modifier.fillMaxWidth().clickable {
            if (item.schedule != null) go.schedule(item.schedule.id) else item.person?.let { go.person(it.id) }
        }.padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(dDay(item.days), Modifier.padding(end = 12.dp).widthIn(min = 56.dp), style = MaterialTheme.typography.titleMedium, color = if (item.days in 0..1) ink.given else ink.ink)
        Column(Modifier.weight(1f)) {
            Text(
                listOfNotNull(item.person?.name, item.title).joinToString(" · "),
                style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            val whenText = listOf("${Days.monthDay(item.date)} (${Days.weekday(item.date)})", Days.time(item.schedule?.time.orEmpty()))
            Text(whenText.filter { it.isNotBlank() }.joinToString(" "), style = MaterialTheme.typography.bodySmall, color = ink.soft)
            if (!item.schedule?.place.isNullOrBlank()) Text(item.schedule?.place.orEmpty(), style = MaterialTheme.typography.bodySmall, color = ink.soft, maxLines = 2, overflow = TextOverflow.Ellipsis)
            val got = item.person?.let { p ->
                book.recordsByPerson[p.id].orEmpty().filter { it.direction == Direction.RECEIVED && it.amount > 0 }.maxByOrNull { it.date }
            }
            if (item.schedule != null && got != null) {
                Text("지난번에 ${Money.short(got.amount)} 받음 (${got.kind})", style = MaterialTheme.typography.bodySmall, color = ink.received)
            }
        }
        Icon(AppIcons.Forward, null, tint = ink.soft)
    }
}

@Composable
private fun FirstRun(go: Navigator, pickBackup: () -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        LazyColumn(Modifier.widthIn(max = 420.dp), contentPadding = PaddingValues(horizontal = 28.dp, vertical = 32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item { EnvelopeFront("祝結婚", Modifier.width(112.dp)) }
            item {
                Text("누구에게 얼마를 보내고 받았는지\n한 권에 적어 두세요", Modifier.padding(top = 20.dp, bottom = 12.dp), style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
            }
            item { PrimaryButton("첫 기록 남기기", { go.record() }, Modifier.fillMaxWidth()) }
            item { SecondaryButton("엑셀·CSV 파일에서 가져오기", { go.import() }, Modifier.fillMaxWidth()) }
            item { SecondaryButton("백업 파일로 되살리기", pickBackup, Modifier.fillMaxWidth()) }
            item {
                Text("기록은 이 휴대폰 안에만 저장돼요.\n회원 가입도 인터넷 연결도 없어요.", Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodySmall, color = LocalInk.current.soft, textAlign = TextAlign.Center)
            }
        }
    }
}
