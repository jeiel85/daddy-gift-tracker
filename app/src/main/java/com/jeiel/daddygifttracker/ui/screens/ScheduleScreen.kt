package com.jeiel.daddygifttracker.ui.screens

import android.content.ClipboardManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.jeiel.daddygifttracker.data.Schedule
import com.jeiel.daddygifttracker.domain.Book
import com.jeiel.daddygifttracker.domain.DateInput
import com.jeiel.daddygifttracker.domain.Days
import com.jeiel.daddygifttracker.domain.InviteParser
import com.jeiel.daddygifttracker.domain.Kinds
import com.jeiel.daddygifttracker.ui.components.AppIcons
import com.jeiel.daddygifttracker.ui.components.Centered
import com.jeiel.daddygifttracker.ui.components.Choices
import com.jeiel.daddygifttracker.ui.components.DateField
import com.jeiel.daddygifttracker.ui.components.LineField
import com.jeiel.daddygifttracker.ui.components.PersonInput
import com.jeiel.daddygifttracker.ui.components.PersonPicker
import com.jeiel.daddygifttracker.ui.components.PrimaryButton
import com.jeiel.daddygifttracker.ui.components.SecondaryButton
import com.jeiel.daddygifttracker.ui.components.TopBar
import com.jeiel.daddygifttracker.viewmodel.LedgerActions

/** 다가오는 경조사를 적는다. [shared]는 다른 앱에서 공유받은 청첩장이나 부고. */
@Composable
fun ScheduleScreen(book: Book, actions: LedgerActions, go: Navigator, scheduleId: Int, personId: Int, shared: String?, onSharedUsed: () -> Unit) {
    val context = LocalContext.current
    val original = remember { book.ledger.schedules.firstOrNull { it.id == scheduleId } }
    val person = rememberSaveable(saver = PersonInput.Saver) { PersonInput.of(book.people[original?.personId ?: personId]) }
    var kind by rememberSaveable { mutableStateOf(original?.kind ?: "결혼") }
    var title by rememberSaveable { mutableStateOf(original?.title.orEmpty()) }
    var date by rememberSaveable { mutableStateOf(original?.date?.let(Days::dotted).orEmpty()) }
    var time by rememberSaveable { mutableStateOf(original?.time.orEmpty()) }
    var place by rememberSaveable { mutableStateOf(original?.place.orEmpty()) }
    var memo by rememberSaveable { mutableStateOf(original?.memo.orEmpty()) }
    var tried by rememberSaveable { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }

    fun fill(text: String) {
        val invite = InviteParser.parse(text, book.today)
        if (invite.date.isEmpty() && invite.place.isEmpty()) {
            actions.notify("글에서 날짜나 장소를 찾지 못했어요")
            return
        }
        kind = invite.kind
        if (invite.title.isNotEmpty()) title = invite.title
        if (invite.date.isNotEmpty()) date = Days.dotted(invite.date)
        if (invite.time.isNotEmpty()) time = invite.time
        if (invite.place.isNotEmpty()) place = invite.place
        actions.notify("글에서 찾은 내용을 채웠어요. 맞는지 확인해 주세요")
    }
    LaunchedEffect(shared) { if (shared != null) { fill(shared); onSharedUsed() } }

    val ref = person.ref(book)
    val parsedDate = DateInput.parseLoose(date, book.today)
    val parsedTime = parseTime(time)
    val nameUnclear = person.name.isNotBlank() && ref == null

    fun save() {
        tried = true
        if (parsedDate == null || parsedTime == null || nameUnclear || saving) return
        saving = true
        actions.saveSchedule(
            Schedule(original?.id ?: 0, null, title.trim().ifBlank { kind }, kind, parsedDate, parsedTime, place.trim(), memo.trim(), original?.isDone ?: false),
            ref, done = go::back, failed = { saving = false },
        )
    }

    Column(Modifier.fillMaxSize().imePadding()) {
        TopBar(if (original == null) "다가오는 경조사" else "일정", go::back, close = true) {
            if (original != null) IconButton({ go.back(); actions.deleteSchedule(original) }) { Icon(AppIcons.Trash, "일정 지우기") }
        }
        Centered(Modifier.weight(1f)) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                if (original == null) SecondaryButton("복사한 청첩장·부고 붙여넣기", {
                    val copied = context.getSystemService(ClipboardManager::class.java).primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()
                    if (copied.isNullOrBlank()) actions.notify("복사해 둔 글이 없어요") else fill(copied)
                }, Modifier.fillMaxWidth(), AppIcons.Paste)
                else if (!original.isDone) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PrimaryButton("보낸 돈 기록", { go.back(); go.record(personId = original.personId ?: 0, scheduleId = original.id) }, Modifier.weight(1f))
                    SecondaryButton("기록 없이 끝내기", { go.back(); actions.setScheduleDone(original, true) }, Modifier.weight(1f))
                }
                PersonPicker(person, book, label = "누구의 경조사인가요", error = if (nameUnclear && tried) "이름이 같은 분이 여럿이에요. 위에서 골라 주세요" else "")
                Choices((Kinds.names + kind).distinct(), kind, { kind = it })
                LineField(title, { title = it }, "제목", placeholder = "예: 큰딸 결혼식")
                DateField(date, { date = it }, book.today, showError = tried)
                LineField(
                    time, { time = it }, "시각", placeholder = "예: 1330, 오후 1시 30분",
                    help = parsedTime?.let(Days::time).orEmpty(), error = if (parsedTime == null) "시각을 읽지 못했어요. 1330처럼 적어 주세요" else "",
                )
                LineField(place, { place = it }, "장소")
                LineField(memo, { memo = it }, "메모", singleLine = false)
                if (Kinds.of(kind).phrases.isNotEmpty()) TextButton({ go.envelope(kind) }) { Text("봉투에 쓸 말 보기") }
            }
        }
        Centered { PrimaryButton("저장", ::save, Modifier.fillMaxWidth().padding(16.dp), enabled = !saving) }
    }
}

/** 빈 칸은 빈 글자, 읽지 못하면 null. */
fun parseTime(raw: String): String? {
    val text = raw.trim()
    if (text.isEmpty()) return ""
    val digits = text.takeIf { it.length in 3..4 && it.all { c -> c in '0'..'9' } }
    return InviteParser.time(if (digits != null) digits.dropLast(2) + ":" + digits.takeLast(2) else text)
}
