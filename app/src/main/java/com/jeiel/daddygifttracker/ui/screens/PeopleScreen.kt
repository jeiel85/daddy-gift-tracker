package com.jeiel.daddygifttracker.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.ContactsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.jeiel.daddygifttracker.data.Direction
import com.jeiel.daddygifttracker.data.Person
import com.jeiel.daddygifttracker.domain.Balance
import com.jeiel.daddygifttracker.domain.Book
import com.jeiel.daddygifttracker.domain.DateInput
import com.jeiel.daddygifttracker.domain.Days
import com.jeiel.daddygifttracker.domain.Money
import com.jeiel.daddygifttracker.domain.NameSearch
import com.jeiel.daddygifttracker.domain.Relations
import com.jeiel.daddygifttracker.ui.components.AppIcons
import com.jeiel.daddygifttracker.ui.components.Centered
import com.jeiel.daddygifttracker.ui.components.Choice
import com.jeiel.daddygifttracker.ui.components.Choices
import com.jeiel.daddygifttracker.ui.components.Confirm
import com.jeiel.daddygifttracker.ui.components.DateField
import com.jeiel.daddygifttracker.ui.components.Empty
import com.jeiel.daddygifttracker.ui.components.Line
import com.jeiel.daddygifttracker.ui.components.LineField
import com.jeiel.daddygifttracker.ui.components.PrimaryButton
import com.jeiel.daddygifttracker.ui.components.RecordRow
import com.jeiel.daddygifttracker.ui.components.SecondaryButton
import com.jeiel.daddygifttracker.ui.components.SectionTitle
import com.jeiel.daddygifttracker.ui.components.TopBar
import com.jeiel.daddygifttracker.ui.components.personDetail
import com.jeiel.daddygifttracker.ui.theme.LocalInk
import com.jeiel.daddygifttracker.viewmodel.LedgerActions

private enum class PeopleSort(val label: String) { RECENT("최근 기록 순"), NAME("이름 순"), OWED("받은 게 많은 순") }

@Composable
fun PeopleScreen(book: Book, go: Navigator) {
    var query by rememberSaveable { mutableStateOf("") }
    var relation by rememberSaveable { mutableStateOf("전체") }
    var sort by rememberSaveable { mutableStateOf(PeopleSort.RECENT) }
    var menu by remember { mutableStateOf(false) }
    val relations = remember(book) { book.ledger.people.map { it.relationType }.filter { it.isNotBlank() }.distinct().sortedBy { r -> Relations.all.indexOf(r).let { if (it < 0) 99 else it } } }
    val shown = remember(book, query, relation, sort) {
        val found = book.ledger.people
            .filter { when (relation) { "전체" -> true; "자주" -> it.starred; else -> it.relationType == relation } }
            .filter { NameSearch.matches(query, it.name) || (query.isNotBlank() && (it.groupName + " " + it.memo).contains(query.trim(), true)) }
        fun balance(p: Person) = book.balances.getValue(p.id)
        when (sort) {
            PeopleSort.NAME -> found.sortedBy { it.name }
            PeopleSort.RECENT -> found.sortedWith(compareByDescending<Person> { balance(it).lastDate }.thenBy { it.name })
            PeopleSort.OWED -> found.sortedWith(compareByDescending<Person> { balance(it).difference }.thenBy { it.name })
        }
    }
    Column(Modifier.fillMaxSize()) {
        TopBar("사람") {
            Box {
                TextButton({ menu = true }) { Text(sort.label) }
                DropdownMenu(menu, { menu = false }) {
                    PeopleSort.entries.forEach { DropdownMenuItem({ Text(it.label) }, { sort = it; menu = false }) }
                }
            }
            IconButton({ go.editPerson() }) { Icon(AppIcons.Plus, "사람 더하기") }
        }
        Centered(Modifier.weight(1f)) {
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 104.dp)) {
                item {
                    LineField(query, { query = it }, "이름 찾기", Modifier.padding(horizontal = 12.dp), placeholder = "김민수, ㄱㅁㅅ, 민수")
                    Row(Modifier.horizontalScroll(rememberScrollState()).padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val stars = if (book.ledger.people.any { it.starred }) listOf("자주") else emptyList()
                        (listOf("전체") + stars + relations).forEach { Choice(it, relation == it, { relation = it }) }
                    }
                }
                if (shown.isEmpty()) item {
                    if (book.ledger.people.isEmpty()) Empty("아직 적힌 사람이 없어요", "기록을 남기면 이름이 저절로 여기에 모여요")
                    else Empty("찾는 사람이 없어요", "이름 일부나 초성으로 다시 찾아보세요")
                }
                items(shown, key = { it.id }) { person -> PersonRow(person, book.balances.getValue(person.id)) { go.person(person.id) } }
            }
        }
    }
}

fun balanceText(balance: Balance): String = when {
    balance.count == 0 -> "기록 없음"
    balance.difference > 0 -> "${Money.short(balance.difference)} 더 받음"
    balance.difference < 0 -> "${Money.short(-balance.difference)} 더 보냄"
    balance.given == 0L -> "금액 없음"
    else -> "주고받은 금액 같음"
}

@Composable
private fun PersonRow(person: Person, balance: Balance, onClick: () -> Unit) {
    val ink = LocalInk.current
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(person.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (person.starred) Icon(AppIcons.StarFilled, "자주 챙기는 사람", Modifier.size(14.dp), tint = ink.soft)
            }
            Text(personDetail(person).ifBlank { "관계를 적지 않음" }, style = MaterialTheme.typography.bodySmall, color = ink.soft, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(
                balanceText(balance), style = MaterialTheme.typography.titleSmall,
                color = when { balance.difference > 0 -> ink.received; balance.difference < 0 -> ink.given; else -> ink.soft },
            )
            if (balance.count > 0) Text("${balance.count}건 · ${balance.lastDate.take(4).ifEmpty { "날짜 모름" }}", style = MaterialTheme.typography.bodySmall, color = ink.soft)
        }
    }
    Line(Modifier.padding(horizontal = 20.dp))
}

@Composable
fun PersonScreen(book: Book, actions: LedgerActions, go: Navigator, personId: Int) {
    val person = book.people[personId] ?: return Column { TopBar("사람", go::back); Empty("지운 사람이에요", "목록으로 돌아가 주세요") }
    val balance = book.balances.getValue(personId)
    val records = book.recordsByPerson[personId].orEmpty()
    val ink = LocalInk.current
    val context = LocalContext.current
    var menu by remember { mutableStateOf(false) }
    var deleting by rememberSaveable { mutableStateOf(false) }
    var merging by rememberSaveable { mutableStateOf(false) }

    Column(Modifier.fillMaxSize()) {
        TopBar("", go::back) {
            IconButton({ actions.savePerson(person.copy(importance = if (person.starred) Person.NORMAL else Person.STARRED)) }) {
                Icon(if (person.starred) AppIcons.StarFilled else AppIcons.Star, if (person.starred) "자주 챙기는 사람에서 빼기" else "자주 챙기는 사람으로")
            }
            IconButton({ go.editPerson(personId) }) { Icon(AppIcons.Edit, "고치기") }
            Box {
                IconButton({ menu = true }) { Icon(AppIcons.Dots, "더 하기") }
                DropdownMenu(menu, { menu = false }) {
                    DropdownMenuItem({ Text("다른 사람과 합치기") }, { menu = false; merging = true })
                    DropdownMenuItem({ Text("지우기") }, { menu = false; deleting = true })
                }
            }
        }
        Centered(Modifier.weight(1f)) {
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
                item {
                    Column(Modifier.padding(horizontal = 20.dp)) {
                        Text(person.name, style = MaterialTheme.typography.displaySmall)
                        val detail = listOf(personDetail(person), if (person.birthday.isBlank()) "" else "생일 ${Days.monthDay(person.birthday)}").filter { it.isNotBlank() }
                        if (detail.isNotEmpty()) Text(detail.joinToString(" · "), style = MaterialTheme.typography.bodyMedium, color = ink.soft)
                        if (person.memo.isNotBlank()) Text(person.memo, Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodyMedium)
                        if (person.phone.isNotBlank()) SecondaryButton(person.phone, {
                            runCatching { context.startActivity(Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", person.phone, null))) }
                                .onFailure { actions.notify("전화 앱을 열지 못했어요") }
                        }, Modifier.padding(top = 12.dp), AppIcons.Phone)
                        Text(balanceText(balance), Modifier.padding(top = 24.dp, bottom = 12.dp), style = MaterialTheme.typography.titleLarge)
                        BalanceBar(balance)
                        Row(Modifier.fillMaxWidth().padding(top = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SecondaryButton("보낸 돈 적기", { go.record(personId = personId) }, Modifier.weight(1f))
                            SecondaryButton("받은 돈 적기", { go.record(personId = personId, direction = Direction.RECEIVED) }, Modifier.weight(1f))
                        }
                    }
                }
                val coming = book.ledger.schedules.filter { it.personId == personId && !it.isDone }
                if (coming.isNotEmpty()) item { SectionTitle("다가오는 일") }
                items(coming, key = { "s${it.id}" }) { s ->
                    Row(Modifier.fillMaxWidth().clickable { go.schedule(s.id) }.padding(horizontal = 20.dp, vertical = 13.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text(s.title, style = MaterialTheme.typography.titleMedium)
                            Text(listOf(Days.long(s.date), s.place).filter { it.isNotBlank() }.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = ink.soft)
                        }
                        Text(dDay(Days.between(book.today, s.date)), style = MaterialTheme.typography.titleMedium)
                    }
                }
                item { TextButton({ go.schedule(personId = personId) }, Modifier.padding(horizontal = 8.dp, vertical = 8.dp)) { Text("다가오는 경조사 더하기") } }
                item { SectionTitle("주고받은 기록", trailing = "${records.size}건") }
                if (records.isEmpty()) item { Empty("아직 기록이 없어요", "보내거나 받은 돈을 적어 보세요") }
                items(records, key = { it.id }) { r ->
                    RecordRow(r, r.kind, listOf(Days.dotted(r.date), r.place, if (r.amount > 0) r.gift else "", r.memo).filter { it.isNotBlank() }.joinToString(" · "), { go.record(r.id) })
                }
            }
        }
    }
    if (deleting) Confirm(
        "${person.name} 님을 지울까요?", if (records.isEmpty()) "지운 뒤 바로 되돌릴 수 있어요." else "주고받은 기록 ${records.size}건도 함께 지워져요. 지운 뒤 바로 되돌릴 수 있어요.",
        "지우기", { go.back(); actions.deletePerson(person) }, { deleting = false },
    )
    if (merging) MergeDialog(person, book, { merging = false }) { into ->
        merging = false
        actions.mergePerson(person, into) { go.back(); go.person(into.id) }
    }
}

/** 보낸 돈과 받은 돈을 같은 자로 잰 두 막대. */
@Composable
private fun BalanceBar(balance: Balance) {
    val ink = LocalInk.current
    val top = maxOf(balance.given, balance.received, 1L).toFloat()
    val rows = listOf(Triple("보냄", balance.given, ink.given), Triple("받음", balance.received, ink.received))
    // 이름과 금액의 폭을 두 줄이 함께 써야 막대의 시작과 끝이 맞는다.
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column { rows.forEach { (label, _, _) -> Text(label, Modifier.padding(vertical = 3.dp), style = MaterialTheme.typography.titleMedium, color = ink.soft) } }
        Canvas(Modifier.weight(1f).fillMaxHeight()) {
            val slot = size.height / rows.size
            val bar = 12.dp.toPx()
            rows.forEachIndexed { i, (_, amount, color) ->
                val y = slot * i + (slot - bar) / 2
                drawRect(ink.fill, Offset(0f, y), Size(size.width, bar))
                drawRect(color, Offset(0f, y), Size(size.width * (amount / top), bar))
            }
        }
        Column(horizontalAlignment = Alignment.End) {
            rows.forEach { (_, amount, color) -> Text(Money.short(amount), Modifier.padding(vertical = 3.dp), style = MaterialTheme.typography.titleMedium, color = color) }
        }
    }
}

@Composable
private fun MergeDialog(person: Person, book: Book, onDismiss: () -> Unit, onPick: (Person) -> Unit) {
    var query by rememberSaveable { mutableStateOf(person.name) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("누구와 합칠까요?", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column {
                Text("고른 분에게 ${person.name} 님의 기록을 모두 옮기고, 지금 이 항목은 없애요. 되돌릴 수 없어요.", style = MaterialTheme.typography.bodyMedium)
                LineField(query, { query = it }, "이름 찾기")
                val found = book.ledger.people.filter { it.id != person.id && NameSearch.matches(query, it.name) }
                if (found.isEmpty()) Text("찾는 사람이 없어요", Modifier.padding(16.dp), style = MaterialTheme.typography.bodyMedium)
                LazyColumn(Modifier.heightIn(max = 260.dp)) {
                    items(found, key = { it.id }) {
                        Column(Modifier.fillMaxWidth().clickable { onPick(it) }.padding(vertical = 10.dp, horizontal = 16.dp)) {
                            Text(it.name, style = MaterialTheme.typography.titleMedium)
                            Text(listOf(personDetail(it), "기록 ${book.balances[it.id]?.count ?: 0}건").filter { t -> t.isNotBlank() }.joinToString(" · "), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onDismiss) { Text("취소") } },
    )
}

@Composable
fun PersonEditScreen(book: Book, actions: LedgerActions, go: Navigator, personId: Int) {
    val original = remember { book.people[personId] }
    val context = LocalContext.current
    var name by rememberSaveable { mutableStateOf(original?.name.orEmpty()) }
    var relation by rememberSaveable { mutableStateOf(original?.relationType.orEmpty()) }
    var group by rememberSaveable { mutableStateOf(original?.groupName.orEmpty()) }
    var phone by rememberSaveable { mutableStateOf(original?.phone.orEmpty()) }
    var birthday by rememberSaveable { mutableStateOf(original?.birthday?.takeIf { it.isNotBlank() }?.let(Days::dotted).orEmpty()) }
    var memo by rememberSaveable { mutableStateOf(original?.memo.orEmpty()) }
    var tried by rememberSaveable { mutableStateOf(false) }

    // 고른 연락처 한 건만 읽으므로 연락처 권한이 필요 없다.
    val contacts = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val uri = result.data?.data ?: return@rememberLauncherForActivityResult
        runCatching {
            context.contentResolver.query(uri, arrayOf(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME, ContactsContract.CommonDataKinds.Phone.NUMBER), null, null, null)?.use {
                if (it.moveToFirst()) { name = it.getString(0).orEmpty(); phone = it.getString(1).orEmpty() }
            }
        }.onFailure { actions.notify("연락처를 읽지 못했어요") }
    }
    val parsedBirthday = if (birthday.isBlank()) "" else DateInput.parseLoose(birthday, book.today)

    Column(Modifier.fillMaxSize().imePadding()) {
        TopBar(if (original == null) "사람 더하기" else "사람 고치기", go::back, close = true)
        Centered(Modifier.weight(1f)) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                SecondaryButton("휴대폰 연락처에서 고르기", {
                    runCatching { contacts.launch(Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI)) }
                        .onFailure { actions.notify("연락처 앱을 열지 못했어요") }
                }, Modifier.fillMaxWidth(), AppIcons.People)
                LineField(name, { name = it }, "이름", error = if (tried && name.isBlank()) "이름을 적어 주세요" else "", textStyle = MaterialTheme.typography.titleLarge)
                Choices((Relations.all + relation).filter { it.isNotBlank() }.distinct(), relation, { relation = if (relation == it) "" else it })
                LineField(group, { group = it }, "소속·모임", placeholder = "예: 영업2팀, 고등학교 동창")
                LineField(phone, { phone = it }, "전화번호", keyboard = KeyboardOptions(keyboardType = KeyboardType.Phone))
                DateField(birthday, { birthday = it }, book.today, label = "생일(양력)", optional = true)
                LineField(memo, { memo = it }, "메모", singleLine = false)
            }
        }
        Centered {
            PrimaryButton("저장", {
                tried = true
                if (name.isNotBlank() && parsedBirthday != null) actions.savePerson(
                    (original ?: Person(name = "")).copy(name = name.trim(), relationType = relation, groupName = group.trim(), phone = phone.trim(), birthday = parsedBirthday, memo = memo.trim()),
                ) { id -> go.back(); if (original == null) go.person(id) }
            }, Modifier.fillMaxWidth().padding(16.dp))
        }
    }
}
