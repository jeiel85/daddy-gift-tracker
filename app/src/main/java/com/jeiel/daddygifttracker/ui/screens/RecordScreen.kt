package com.jeiel.daddygifttracker.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.jeiel.daddygifttracker.data.Direction
import com.jeiel.daddygifttracker.data.LedgerRecord
import com.jeiel.daddygifttracker.domain.AmountHint
import com.jeiel.daddygifttracker.domain.Book
import com.jeiel.daddygifttracker.domain.DateInput
import com.jeiel.daddygifttracker.domain.Days
import com.jeiel.daddygifttracker.domain.Insights
import com.jeiel.daddygifttracker.domain.Kinds
import com.jeiel.daddygifttracker.domain.Money
import com.jeiel.daddygifttracker.ui.components.AmountField
import com.jeiel.daddygifttracker.ui.components.AppIcons
import com.jeiel.daddygifttracker.ui.components.Centered
import com.jeiel.daddygifttracker.ui.components.Choice
import com.jeiel.daddygifttracker.ui.components.Choices
import com.jeiel.daddygifttracker.ui.components.DateField
import com.jeiel.daddygifttracker.ui.components.LineField
import com.jeiel.daddygifttracker.ui.components.PersonInput
import com.jeiel.daddygifttracker.ui.components.PersonPicker
import com.jeiel.daddygifttracker.ui.components.PrimaryButton
import com.jeiel.daddygifttracker.ui.components.TopBar
import com.jeiel.daddygifttracker.ui.components.color
import com.jeiel.daddygifttracker.ui.theme.LocalInk
import com.jeiel.daddygifttracker.viewmodel.LedgerActions

val QUICK_AMOUNTS = listOf(3L, 5L, 10L, 15L, 20L, 30L, 50L)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RecordScreen(
    book: Book, actions: LedgerActions, go: Navigator,
    recordId: Int, personId: Int, direction: Direction, scheduleId: Int,
) {
    val ink = LocalInk.current
    val original = remember { book.ledger.records.firstOrNull { it.id == recordId } }
    val schedule = remember { book.ledger.schedules.firstOrNull { it.id == scheduleId } }
    var side by rememberSaveable { mutableStateOf(original?.direction ?: direction) }
    val person = rememberSaveable(saver = PersonInput.Saver) {
        PersonInput.of(book.people[original?.personId ?: schedule?.personId ?: personId])
    }
    var kind by rememberSaveable { mutableStateOf(original?.kind ?: schedule?.kind ?: "결혼") }
    var amount by rememberSaveable { mutableStateOf(original?.amount?.takeIf { it > 0 }?.toString().orEmpty()) }
    var gift by rememberSaveable { mutableStateOf(original?.gift.orEmpty()) }
    var date by rememberSaveable {
        mutableStateOf((original?.date ?: schedule?.date?.takeIf { it <= book.today } ?: book.today).let { if (it.isEmpty()) "" else Days.dotted(it) })
    }
    var place by rememberSaveable { mutableStateOf(original?.place ?: schedule?.place.orEmpty()) }
    var memo by rememberSaveable { mutableStateOf(original?.memo ?: schedule?.memo.orEmpty()) }
    var more by rememberSaveable { mutableStateOf(place.isNotBlank() || memo.isNotBlank() || gift.isNotBlank()) }
    var tried by rememberSaveable { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }

    val ref = person.ref(book)
    val parsedDate = if (date.isBlank()) "" else DateInput.parseLoose(date, book.today)
    val nameError = when {
        !tried || ref != null -> ""
        person.name.isBlank() -> "이름을 적어 주세요"
        else -> "이름이 같은 분이 여럿이에요. 위에서 골라 주세요"
    }
    val amountMissing = amount.isEmpty() && gift.isBlank()

    fun save() {
        tried = true
        if (ref == null || parsedDate == null || amountMissing || saving) return
        saving = true
        actions.saveRecord(
            LedgerRecord(
                id = original?.id ?: 0, personId = 0, direction = side, kind = kind, amount = amount.toLongOrNull() ?: 0,
                gift = gift.trim(), date = parsedDate, place = place.trim(), memo = memo.trim(),
                hostEventId = original?.hostEventId?.takeIf { side == Direction.RECEIVED }, thanked = original?.thanked ?: false,
            ),
            ref, schedule, done = go::back, failed = { saving = false },
        )
    }

    Column(Modifier.fillMaxSize().imePadding()) {
        TopBar(if (original == null) "기록하기" else "기록 고치기", go::back, close = true) {
            if (original != null) IconButton({ go.back(); actions.deleteRecord(original) }) { Icon(AppIcons.Trash, "기록 지우기") }
        }
        Centered(Modifier.weight(1f)) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                DirectionToggle(side) { side = it }
                PersonPicker(person, book, label = if (side == Direction.GIVEN) "누구에게 보냈나요" else "누구에게 받았나요", error = nameError)
                Choices((Kinds.names + kind).distinct(), kind, { kind = it })

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    AmountField(amount, { amount = it }, Kinds.of(kind).money, error = if (tried && amountMissing) "금액을 적거나, 화환·선물이면 아래에 적어 주세요" else "")
                    if (side == Direction.GIVEN) {
                        val hints = Insights.hints(person.person(book), person.relation, kind, book.ledger.people, book.ledger.records.filter { it.id != original?.id })
                        hints.forEach { Hint(it) { amount = it.amount.toString() } }
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        QUICK_AMOUNTS.forEach { man -> Choice("${man}만", amount == "${man}0000", { amount = "${man}0000" }) }
                    }
                }
                DateField(date, { date = it }, book.today, optional = true)
                if (more) {
                    LineField(gift, { gift = it }, "화환·선물", placeholder = "예: 근조 화환, 돌반지")
                    LineField(place, { place = it }, "장소")
                    LineField(memo, { memo = it }, "메모", singleLine = false)
                }
                Row {
                    if (!more) TextButton({ more = true }) { Text("화환·장소·메모도 적기") }
                    if (side == Direction.GIVEN && Kinds.of(kind).phrases.isNotEmpty()) TextButton({ go.envelope(kind) }) { Text("봉투에 쓸 말 보기") }
                }
            }
        }
        Centered(Modifier.background(ink.paper)) {
            PrimaryButton(if (original == null) "저장" else "고친 내용 저장", ::save, Modifier.fillMaxWidth().padding(16.dp), enabled = !saving)
        }
    }
}

@Composable
fun DirectionToggle(selected: Direction, onSelect: (Direction) -> Unit) {
    val ink = LocalInk.current
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(ink.fill).padding(4.dp)) {
        Direction.entries.forEach { d ->
            val on = d == selected
            Box(
                Modifier.weight(1f).heightIn(min = 48.dp).clip(RoundedCornerShape(8.dp))
                    .background(if (on) d.color() else ink.fill)
                    .selectable(on, role = Role.RadioButton) { onSelect(d) },
                contentAlignment = Alignment.Center,
            ) {
                Text(if (d == Direction.GIVEN) "보냈어요" else "받았어요", style = MaterialTheme.typography.labelLarge, color = if (on) ink.onInk else ink.soft)
            }
        }
    }
}

@Composable
private fun Hint(hint: AmountHint, onUse: () -> Unit) {
    val ink = LocalInk.current
    val text = when (hint) {
        is AmountHint.FromPerson -> {
            val year = hint.record.date.take(4)
            (if (year.isEmpty()) "" else "${year}년 ") + "${hint.record.kind} 때 ${Money.short(hint.amount)} 받았어요"
        }
        is AmountHint.MyUsual -> "${hint.relation} ${hint.kind}에는 보통 ${Money.short(hint.amount)} 보냈어요 (${hint.count}번)"
    }
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(ink.fill).clickable(onClick = onUse).padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        Text("넣기", Modifier.padding(start = 12.dp), style = MaterialTheme.typography.titleSmall)
    }
}
