package com.jeiel.daddygifttracker.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.jeiel.daddygifttracker.data.LedgerRecord
import com.jeiel.daddygifttracker.domain.Days
import com.jeiel.daddygifttracker.ui.components.Card
import com.jeiel.daddygifttracker.ui.components.Centered
import com.jeiel.daddygifttracker.ui.components.PrimaryButton
import com.jeiel.daddygifttracker.ui.components.RecordRow
import com.jeiel.daddygifttracker.ui.components.SecondaryButton
import com.jeiel.daddygifttracker.ui.components.SectionTitle
import com.jeiel.daddygifttracker.ui.components.TopBar
import com.jeiel.daddygifttracker.ui.theme.LocalInk
import com.jeiel.daddygifttracker.viewmodel.ImportState
import com.jeiel.daddygifttracker.viewmodel.LedgerActions

@Composable
fun ImportScreen(state: ImportState?, actions: LedgerActions, go: Navigator, pick: () -> Unit) {
    val soft = LocalInk.current.soft
    var saving by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize()) {
        TopBar("엑셀·CSV 가져오기", { actions.closeImport(); go.back() }, close = true)
        Centered(Modifier.weight(1f)) {
            LazyColumn(Modifier.fillMaxSize()) {
                val preview = state?.preview
                if (preview == null) item {
                    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        if (state != null) {
                            Text(state.fileName, style = MaterialTheme.typography.titleMedium)
                            Text(state.error, style = MaterialTheme.typography.bodyMedium, color = LocalInk.current.given)
                        }
                        Text("첫 줄에 '이름'과 '금액' 제목이 있으면 읽을 수 있어요. 열 순서는 상관없어요.", style = MaterialTheme.typography.bodyLarge)
                        Card {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("함께 읽는 칸", style = MaterialTheme.typography.titleSmall)
                                Text("날짜, 관계, 소속, 종류, 장소, 메모, 전화번호, 구분(보냄·받음)", style = MaterialTheme.typography.bodyMedium)
                                Text("금액은 100,000이나 10만원처럼 적혀 있어도 돼요. '보낸 금액'과 '받은 금액'이 따로 있는 표도 읽어요.", style = MaterialTheme.typography.bodySmall, color = soft)
                            }
                        }
                        PrimaryButton("파일 고르기", pick, Modifier.fillMaxWidth())
                    }
                } else {
                    item {
                        Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(state.fileName, style = MaterialTheme.typography.bodyMedium, color = soft)
                            Text("${preview.rows.size}건을 읽었어요", style = MaterialTheme.typography.headlineSmall)
                            if (preview.inTenThousands) Text("금액이 모두 작아서 만원 단위로 읽었어요. 아래 금액이 맞는지 봐 주세요.", style = MaterialTheme.typography.bodyMedium)
                            if (preview.directionAssumed) {
                                Text("표에 보냄·받음이 없어요. 어느 쪽 기록인가요?", style = MaterialTheme.typography.bodyMedium)
                                DirectionToggle(state.direction, actions::setImportDirection)
                            }
                            SecondaryButton("다른 파일 고르기", pick)
                        }
                    }
                    if (preview.skipped.isNotEmpty()) {
                        item { SectionTitle("건너뛸 줄", trailing = "${preview.skipped.size}줄") }
                        items(preview.skipped.take(20)) {
                            Text("${it.line}번째 줄: ${it.reason}", Modifier.padding(horizontal = 20.dp, vertical = 3.dp), style = MaterialTheme.typography.bodySmall, color = soft)
                        }
                        if (preview.skipped.size > 20) item { Text("그 밖에 ${preview.skipped.size - 20}줄", Modifier.padding(horizontal = 20.dp), style = MaterialTheme.typography.bodySmall, color = soft) }
                    }
                    item { SectionTitle("미리 보기", trailing = if (preview.rows.size > 50) "앞의 50건" else "") }
                    items(preview.rows.take(50)) { row ->
                        RecordRow(
                            LedgerRecord(personId = 0, direction = row.direction, kind = row.kind, amount = row.amount, gift = row.gift, date = row.date),
                            row.name, listOf(row.kind, Days.dotted(row.date), row.relation, row.place).filter { it.isNotBlank() }.joinToString(" · "), {},
                        )
                    }
                }
            }
        }
        val count = state?.preview?.rows?.size ?: 0
        if (count > 0) Centered {
            PrimaryButton("${count}건 가져오기", { saving = true; actions.confirmImport(go::back, failed = { saving = false }) }, Modifier.fillMaxWidth().padding(16.dp), enabled = !saving)
        }
    }
}
