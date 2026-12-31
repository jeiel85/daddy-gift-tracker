package com.jeiel.daddygifttracker.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.jeiel.daddygifttracker.data.Settings
import com.jeiel.daddygifttracker.domain.Kinds
import com.jeiel.daddygifttracker.ui.components.AppIcons
import com.jeiel.daddygifttracker.ui.components.Card
import com.jeiel.daddygifttracker.ui.components.Centered
import com.jeiel.daddygifttracker.ui.components.Choice
import com.jeiel.daddygifttracker.ui.components.EnvelopeBack
import com.jeiel.daddygifttracker.ui.components.EnvelopeFront
import com.jeiel.daddygifttracker.ui.components.Line
import com.jeiel.daddygifttracker.ui.components.LineField
import com.jeiel.daddygifttracker.ui.components.SectionTitle
import com.jeiel.daddygifttracker.ui.components.TopBar
import com.jeiel.daddygifttracker.ui.theme.LocalInk
import com.jeiel.daddygifttracker.viewmodel.LedgerActions

/** 봉투를 앞에 두고 보고 따라 쓰는 화면. */
@Composable
fun EnvelopeScreen(settings: Settings, actions: LedgerActions, go: Navigator, initialKind: String) {
    val kinds = Kinds.all.filter { it.phrases.isNotEmpty() }
    var kindName by rememberSaveable { mutableStateOf(kinds.firstOrNull { it.name == initialKind }?.name ?: kinds.first().name) }
    var index by rememberSaveable { mutableIntStateOf(0) }
    var hanja by rememberSaveable { mutableStateOf(true) }
    val kind = Kinds.of(kindName)
    val phrase = kind.phrases[index.coerceAtMost(kind.phrases.lastIndex)]
    val soft = LocalInk.current.soft

    Column(Modifier.fillMaxSize().imePadding()) {
        TopBar("봉투 쓰기", go::back)
        Centered(Modifier.weight(1f)) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 32.dp)) {
                Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    kinds.forEach { Choice(it.name, it.name == kindName, { kindName = it.name; index = 0 }) }
                }
                Row(Modifier.align(Alignment.CenterHorizontally).widthIn(max = 380.dp).fillMaxWidth().padding(horizontal = 28.dp, vertical = 24.dp), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        EnvelopeFront(if (hanja) phrase.hanja else phrase.hangul)
                        Text("앞면", Modifier.padding(top = 12.dp), style = MaterialTheme.typography.bodySmall, color = soft)
                    }
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        EnvelopeBack(settings.myName.ifBlank { "홍길동" }, settings.myGroup)
                        Text("뒷면", Modifier.padding(top = 12.dp), style = MaterialTheme.typography.bodySmall, color = soft)
                    }
                }
                Row(Modifier.align(Alignment.CenterHorizontally), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Choice("한자", hanja, { hanja = true })
                    Choice("한글", !hanja, { hanja = false })
                }
                SectionTitle("앞면에 쓰는 말")
                Card(Modifier.padding(horizontal = 16.dp)) {
                    kind.phrases.forEachIndexed { i, item ->
                        if (i > 0) Line()
                        Row(Modifier.fillMaxWidth().clickable { index = i }.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("${item.hangul}  ${item.hanja}", Modifier.semantics { contentDescription = item.hangul }, style = MaterialTheme.typography.titleMedium)
                                Text(item.meaning, style = MaterialTheme.typography.bodySmall, color = soft)
                            }
                            if (item == phrase) Icon(AppIcons.Check, "고름")
                        }
                    }
                }
                SectionTitle("뒷면에 쓰는 내 이름")
                Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LineField(settings.myName, { text -> actions.updateSettings { it.copy(myName = text.take(10)) } }, "이름")
                    LineField(settings.myGroup, { text -> actions.updateSettings { it.copy(myGroup = text.take(12)) } }, "소속(없으면 비워 두기)")
                    Text("왼쪽 아래에 세로로 이름을 쓰고, 소속은 이름 오른쪽에 조금 작게 씁니다. 집안이나 지역에 따라 다를 수 있어요.", Modifier.padding(start = 16.dp), style = MaterialTheme.typography.bodySmall, color = soft, textAlign = TextAlign.Start)
                }
            }
        }
    }
}
