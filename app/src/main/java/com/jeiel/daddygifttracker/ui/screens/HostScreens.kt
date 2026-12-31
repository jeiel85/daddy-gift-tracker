package com.jeiel.daddygifttracker.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.jeiel.daddygifttracker.data.Direction
import com.jeiel.daddygifttracker.data.HostEvent
import com.jeiel.daddygifttracker.data.LedgerRecord
import com.jeiel.daddygifttracker.domain.Book
import com.jeiel.daddygifttracker.domain.DateInput
import com.jeiel.daddygifttracker.domain.Days
import com.jeiel.daddygifttracker.domain.Kinds
import com.jeiel.daddygifttracker.domain.Money
import com.jeiel.daddygifttracker.domain.Relations
import com.jeiel.daddygifttracker.ui.components.AmountField
import com.jeiel.daddygifttracker.ui.components.AppIcons
import com.jeiel.daddygifttracker.ui.components.Card
import com.jeiel.daddygifttracker.ui.components.Centered
import com.jeiel.daddygifttracker.ui.components.Choice
import com.jeiel.daddygifttracker.ui.components.Choices
import com.jeiel.daddygifttracker.ui.components.Confirm
import com.jeiel.daddygifttracker.ui.components.DateField
import com.jeiel.daddygifttracker.ui.components.Empty
import com.jeiel.daddygifttracker.ui.components.Line
import com.jeiel.daddygifttracker.ui.components.LineField
import com.jeiel.daddygifttracker.ui.components.MiniEnvelope
import com.jeiel.daddygifttracker.ui.components.PersonInput
import com.jeiel.daddygifttracker.ui.components.PersonPicker
import com.jeiel.daddygifttracker.ui.components.PrimaryButton
import com.jeiel.daddygifttracker.ui.components.TopBar
import com.jeiel.daddygifttracker.ui.components.amountText
import com.jeiel.daddygifttracker.ui.components.personDetail
import com.jeiel.daddygifttracker.ui.theme.LocalInk
import com.jeiel.daddygifttracker.viewmodel.LedgerActions

@Composable
fun HostListScreen(book: Book, go: Navigator) {
    Column(Modifier.fillMaxSize()) {
        TopBar("내 행사") { IconButton({ go.editHost() }) { Icon(AppIcons.Plus, "내 행사 더하기") } }
        Centered(Modifier.weight(1f)) {
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp, 4.dp, 16.dp, 104.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (book.ledger.hostEvents.isEmpty()) item {
                    Empty("우리 집 행사에 받은 봉투를 모아요", "결혼식이나 장례를 치른 뒤, 이름과 금액만 이어서 적으면 돼요. 합계와 인사 여부까지 함께 정리돼요.") {
                        PrimaryButton("내 행사 만들기", { go.editHost() }, Modifier.padding(top = 12.dp))
                    }
                }
                items(book.ledger.hostEvents, key = { it.id }) { event ->
                    val records = book.ledger.records.filter { it.hostEventId == event.id }
                    Card(Modifier.clickable { go.host(event.id) }) {
                        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            MiniEnvelope(event.kind)
                            Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                                Text(event.title, style = MaterialTheme.typography.titleMedium)
                                Text(listOf(Days.dotted(event.date), event.place).filter { it.isNotBlank() }.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = LocalInk.current.soft)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(Money.short(records.sumOf { it.amount }), style = MaterialTheme.typography.titleMedium, color = LocalInk.current.received)
                                Text("${records.size}명", style = MaterialTheme.typography.bodySmall, color = LocalInk.current.soft)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun HostEditScreen(book: Book, actions: LedgerActions, go: Navigator, eventId: Int) {
    val original = remember { book.ledger.hostEvents.firstOrNull { it.id == eventId } }
    var title by rememberSaveable { mutableStateOf(original?.title.orEmpty()) }
    var kind by rememberSaveable { mutableStateOf(original?.kind ?: "결혼") }
    var date by rememberSaveable { mutableStateOf(Days.dotted(original?.date ?: book.today)) }
    var place by rememberSaveable { mutableStateOf(original?.place.orEmpty()) }
    var tried by rememberSaveable { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    val parsed = DateInput.parseLoose(date, book.today)
    Column(Modifier.fillMaxSize().imePadding()) {
        TopBar(if (original == null) "내 행사 만들기" else "행사 고치기", go::back, close = true)
        Centered(Modifier.weight(1f)) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                LineField(title, { title = it }, "행사 이름", placeholder = "예: 큰아이 결혼식", error = if (tried && title.isBlank()) "행사 이름을 적어 주세요" else "", textStyle = MaterialTheme.typography.titleLarge)
                Choices((Kinds.names + kind).distinct(), kind, { kind = it })
                DateField(date, { date = it }, book.today, showError = tried)
                LineField(place, { place = it }, "장소")
            }
        }
        Centered {
            PrimaryButton("저장", {
                tried = true
                if (title.isNotBlank() && parsed != null && !saving) {
                    saving = true
                    actions.saveHostEvent(
                        HostEvent(original?.id ?: 0, title.trim(), kind, parsed, place.trim()),
                        done = { id -> go.back(); if (original == null) go.host(id) }, failed = { saving = false },
                    )
                }
            }, Modifier.fillMaxWidth().padding(16.dp))
        }
    }
}

/** 봉투를 한 장씩 열며 이름 → 금액 → 다음으로 이어 적는다. */
@Composable
fun HostScreen(book: Book, actions: LedgerActions, go: Navigator, eventId: Int, export: (HostEvent) -> Unit) {
    val event = book.ledger.hostEvents.firstOrNull { it.id == eventId }
        ?: return Column { TopBar("내 행사", go::back); Empty("지운 행사예요", "목록으로 돌아가 주세요") }
    val records = remember(book) { book.ledger.records.filter { it.hostEventId == eventId }.sortedByDescending { it.id } }
    val ink = LocalInk.current
    var adding by rememberSaveable { mutableStateOf(records.isEmpty()) }
    var deleting by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var onlyWaiting by rememberSaveable { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().imePadding()) {
        TopBar(event.title, go::back) {
            IconButton({ go.editHost(eventId) }) { Icon(AppIcons.Edit, "행사 고치기") }
            IconButton({ deleting = true }) { Icon(AppIcons.Trash, "행사 지우기") }
        }
        Centered(Modifier.weight(1f)) {
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
                item {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        Total("받은 돈", records.sumOf { it.amount }, ink.received, Modifier.weight(1.6f))
                        Column(Modifier.weight(1f)) {
                            Text("${records.size}명", style = MaterialTheme.typography.headlineMedium)
                            Text("인사할 분 ${records.count { !it.thanked }}명", style = MaterialTheme.typography.bodySmall, color = ink.soft)
                        }
                    }
                }
                item {
                    if (adding) QuickAdd(event, book, actions) { adding = false }
                    else PrimaryButton("봉투 이어서 적기", { adding = true }, Modifier.fillMaxWidth().padding(16.dp))
                }
                if (records.isNotEmpty()) item {
                    Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        TextButton({ export(event) }) { Text("명단 내보내기") }
                        TextButton({ onlyWaiting = !onlyWaiting }) { Text(if (onlyWaiting) "모두 보기" else "인사할 분만 보기") }
                    }
                    if (records.size > 8) LineField(query, { query = it }, "이름 찾기", Modifier.padding(horizontal = 12.dp))
                }
                items(records.filter { (!onlyWaiting || !it.thanked) && book.find(query, it) }, key = { it.id }) { r ->
                    Row(Modifier.fillMaxWidth().clickable { go.record(r.id) }.padding(start = 20.dp, end = 8.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(book.name(r.personId), style = MaterialTheme.typography.titleMedium)
                            Text(book.people[r.personId]?.let(::personDetail).orEmpty().ifBlank { "관계를 적지 않음" }, style = MaterialTheme.typography.bodySmall, color = ink.soft)
                        }
                        Text(amountText(r), style = MaterialTheme.typography.titleMedium, color = ink.received)
                        Row(
                            Modifier.toggleable(r.thanked, role = Role.Checkbox) { actions.updateRecord(r.copy(thanked = it)) }.padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(r.thanked, null)
                            Text("인사", Modifier.padding(start = 4.dp), style = MaterialTheme.typography.bodySmall, color = ink.soft)
                        }
                    }
                    Line(Modifier.padding(horizontal = 20.dp))
                }
            }
        }
    }
    if (deleting) Confirm(
        "'${event.title}'을 지울까요?", "행사 묶음만 없어지고, 받은 기록 ${records.size}건은 장부에 그대로 남아요.", "지우기",
        { go.back(); actions.deleteHostEvent(event) }, { deleting = false },
    )
}

@Composable
private fun QuickAdd(event: HostEvent, book: Book, actions: LedgerActions, onClose: () -> Unit) {
    val person = rememberSaveable(saver = PersonInput.Saver) { PersonInput() }
    var amount by rememberSaveable { mutableStateOf("") }
    var tried by rememberSaveable { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    val nameFocus = remember { FocusRequester() }
    val ref = person.ref(book)

    fun save(value: String = amount) {
        tried = true
        if (ref == null || value.isEmpty() || saving) return
        saving = true
        val name = person.name.trim()
        actions.saveRecord(
            LedgerRecord(personId = 0, direction = Direction.RECEIVED, kind = event.kind, amount = value.toLong(), date = event.date, place = event.place, hostEventId = event.id),
            ref,
            done = {
                // 관계는 남긴다. 봉투는 보통 회사 동료끼리, 친척끼리 모아서 적는다.
                val relation = person.relation
                person.clear(); person.relation = relation
                amount = ""; tried = false; saving = false
                actions.notify("$name ${Money.short(value.toLong())}")
                nameFocus.requestFocus()
            },
            failed = { saving = false },
        )
    }

    Card(Modifier.padding(16.dp)) {
        Column(Modifier.background(LocalInk.current.sheet).padding(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            PersonPicker(
                person, book, Modifier.focusRequester(nameFocus), label = "봉투에 적힌 이름", imeAction = ImeAction.Next, askRelation = false,
                error = if (tried && ref == null) (if (person.name.isBlank()) "이름을 적어 주세요" else "이름이 같은 분이 여럿이에요. 골라 주세요") else "",
            )
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Relations.all.forEach { Choice(it, person.relation == it, { person.relation = if (person.relation == it) "" else it }) }
            }
            AmountField(
                amount, { amount = it }, "금액", error = if (tried && amount.isEmpty()) "금액을 적어 주세요" else "",
                keyboard = KeyboardOptions(imeAction = ImeAction.Done), actions = KeyboardActions(onDone = { save() }),
            )
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                QUICK_AMOUNTS.forEach { man -> Choice("${man}만", amount == "${man}0000", { amount = "${man}0000" }) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                PrimaryButton("저장하고 다음 봉투", { save() }, Modifier.weight(1f), enabled = !saving)
                TextButton(onClose) { Text("그만") }
            }
        }
    }
}
