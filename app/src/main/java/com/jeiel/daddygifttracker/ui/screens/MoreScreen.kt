package com.jeiel.daddygifttracker.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.Settings as SystemSettings
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import com.jeiel.daddygifttracker.AppLock
import com.jeiel.daddygifttracker.BuildConfig
import com.jeiel.daddygifttracker.data.Settings
import com.jeiel.daddygifttracker.data.ThemeMode
import com.jeiel.daddygifttracker.domain.Book
import com.jeiel.daddygifttracker.domain.Days
import com.jeiel.daddygifttracker.ui.components.AppIcons
import com.jeiel.daddygifttracker.ui.components.Card
import com.jeiel.daddygifttracker.ui.components.Centered
import com.jeiel.daddygifttracker.ui.components.Choice
import com.jeiel.daddygifttracker.ui.components.Confirm
import com.jeiel.daddygifttracker.ui.components.Line
import com.jeiel.daddygifttracker.ui.components.SectionTitle
import com.jeiel.daddygifttracker.ui.components.TopBar
import com.jeiel.daddygifttracker.ui.theme.LocalInk
import com.jeiel.daddygifttracker.viewmodel.LedgerActions

/** 파일 고르기 창을 여는 일. 결과는 [LedgerActions]로 간다. */
class FilePickers(val createBackup: () -> Unit, val openBackup: () -> Unit, val exportCsv: () -> Unit)

@Composable
fun MoreScreen(book: Book, settings: Settings, actions: LedgerActions, go: Navigator, pickers: FilePickers, canUndoRestore: Boolean) {
    val context = LocalContext.current
    var clearing by rememberSaveable { mutableStateOf(false) }
    var undoing by rememberSaveable { mutableStateOf(false) }
    val notificationsOn = NotificationManagerCompat.from(context).areNotificationsEnabled()
    Column(Modifier.fillMaxSize()) {
        TopBar("더보기")
        Centered(Modifier.weight(1f)) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 104.dp)) {
                Group {
                    Item("봉투 쓰기", "축결혼, 부의처럼 봉투에 쓸 말") { go.envelope() }
                    Item("연도별 보기", "해마다 주고받은 금액") { go.stats() }
                }

                SectionTitle("백업")
                Group {
                    if (settings.backupUri.isEmpty()) {
                        Item("자동 백업 켜기", "파일을 한 번 정해 두면 기록이 바뀔 때마다 저장해요. 구글 드라이브에 두면 휴대폰을 잃어버려도 남아요", onClick = pickers.createBackup)
                    } else {
                        Item(settings.backupName, backupStatus(settings, book), onClick = actions::backUpNow, action = "지금 백업")
                        Item("백업 파일 바꾸기", "", onClick = pickers.createBackup)
                        Item("자동 백업 끄기", "이미 만든 파일은 그대로 남아요", onClick = actions::stopAutoBackup)
                    }
                    Item("백업 파일로 되살리기", "새 휴대폰으로 옮길 때도 써요", onClick = pickers.openBackup)
                    if (canUndoRestore) Item("되살리기 전으로 돌아가기", "마지막으로 되살리기 직전의 장부로 바꿔요") { undoing = true }
                }

                SectionTitle("표로 주고받기")
                Group {
                    Item("엑셀·CSV 가져오기", "다른 앱이나 직접 만든 표를 읽어요") { go.import() }
                    Item("CSV로 내보내기", "엑셀에서 바로 열려요", onClick = pickers.exportCsv)
                }

                SectionTitle("알림")
                Group {
                    if (!notificationsOn) Item("휴대폰 설정에서 알림이 꺼져 있어요", "눌러서 켜기") {
                        val intent = Intent(SystemSettings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
                        runCatching { context.startActivity(intent) }.onFailure { actions.notify("설정을 열지 못했어요") }
                    }
                    Toggle("하루 전 저녁 7시쯤", "봉투와 옷을 미리 챙기도록", settings.notifyDayBefore) { on -> actions.updateSettings { it.copy(notifyDayBefore = on) } }
                    Toggle("당일 아침 9시쯤", "", settings.notifySameDay) { on -> actions.updateSettings { it.copy(notifySameDay = on) } }
                    Toggle("생일 아침 9시쯤", "", settings.notifyBirthday) { on -> actions.updateSettings { it.copy(notifyBirthday = on) } }
                }

                SectionTitle("보안과 화면")
                Group {
                    Toggle("앱 잠금", "휴대폰의 지문·얼굴·비밀번호로 열어요. 켜면 화면 캡처도 막아요", settings.appLock) { on ->
                        if (on && !AppLock.available(context)) actions.notify("먼저 휴대폰에 화면 잠금을 설정해 주세요")
                        else actions.updateSettings { it.copy(appLock = on) }
                    }
                    Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("화면", Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                        listOf(ThemeMode.SYSTEM to "자동", ThemeMode.LIGHT to "밝게", ThemeMode.DARK to "어둡게").forEach { (mode, label) ->
                            Choice(label, settings.theme == mode, { actions.updateSettings { it.copy(theme = mode) } })
                        }
                    }
                }

                SectionTitle("정보")
                Group {
                    Item("장부 모두 지우기", "사람 ${book.ledger.people.size}명, 기록 ${book.ledger.records.size}건") { clearing = true }
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("버전 ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.bodyLarge)
                        Text(
                            "기록은 이 휴대폰에만 저장되고, 이 앱은 인터넷을 쓰지 않아요. 백업·내보내기 파일은 암호가 걸려 있지 않으니 아무에게나 보내지 마세요.\n\n글꼴: Pretendard, 본명조 (SIL Open Font License 1.1)",
                            style = MaterialTheme.typography.bodySmall, color = LocalInk.current.soft,
                        )
                    }
                }
            }
        }
    }
    if (clearing) Confirm(
        "장부를 모두 지울까요?", "사람 ${book.ledger.people.size}명과 기록 ${book.ledger.records.size}건이 이 휴대폰에서 사라지고, 되돌릴 수 없어요. 따로 저장한 백업 파일은 그대로 남아요.",
        "모두 지우기", actions::clearAll, { clearing = false },
    )
    if (undoing) Confirm("되살리기 전으로 돌아갈까요?", "되살린 뒤에 새로 적은 기록은 사라져요.", "돌아가기", actions::undoRestore, { undoing = false })
}

private fun backupStatus(settings: Settings, book: Book): String = when {
    settings.backupError.isNotEmpty() -> settings.backupError
    settings.lastBackupAt == 0L -> "기록이 생기면 저장해요"
    else -> {
        val day = Days.ofMillis(settings.lastBackupAt)
        val ago = Days.between(day, book.today)
        "마지막 백업 " + (if (ago == 0) "오늘" else Days.dotted(day)) + if (settings.needsBackup) ". 앱을 나가면 바뀐 내용을 저장해요" else ""
    }
}

@Composable
private fun Group(content: @Composable () -> Unit) = Card(Modifier.padding(horizontal = 16.dp)) { content() }

@Composable
private fun Item(title: String, detail: String, action: String = "", onClick: () -> Unit) {
    val ink = LocalInk.current
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).heightIn(min = 56.dp).padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (detail.isNotEmpty()) Text(detail, style = MaterialTheme.typography.bodySmall, color = ink.soft)
        }
        if (action.isEmpty()) Icon(AppIcons.Forward, null, tint = ink.soft)
        else Text(action, Modifier.padding(start = 12.dp), style = MaterialTheme.typography.titleSmall)
    }
    Line()
}

@Composable
private fun Toggle(title: String, detail: String, on: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().toggleable(on, role = Role.Switch, onValueChange = onChange).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (detail.isNotEmpty()) Text(detail, style = MaterialTheme.typography.bodySmall, color = LocalInk.current.soft)
        }
        Switch(on, null)
    }
    Line()
}
