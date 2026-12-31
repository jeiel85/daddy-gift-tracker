package com.jeiel.daddygifttracker.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.jeiel.daddygifttracker.data.Direction
import com.jeiel.daddygifttracker.data.LedgerRecord
import com.jeiel.daddygifttracker.domain.DateInput
import com.jeiel.daddygifttracker.domain.Days
import com.jeiel.daddygifttracker.domain.Money
import com.jeiel.daddygifttracker.ui.theme.LocalInk

val Direction.label: String get() = if (this == Direction.GIVEN) "보냄" else "받음"

@Composable
fun Direction.color(): Color = if (this == Direction.GIVEN) LocalInk.current.given else LocalInk.current.received

/** 태블릿에서 줄이 너무 길어지지 않게 가운데로 모은다. */
@Composable
fun Centered(modifier: Modifier = Modifier, max: Dp = 640.dp, content: @Composable () -> Unit) {
    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        Box(Modifier.widthIn(max = max).fillMaxWidth()) { content() }
    }
}

@Composable
fun TopBar(title: String, onBack: (() -> Unit)? = null, close: Boolean = false, actions: @Composable RowScope.() -> Unit = {}) = Centered {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(start = if (onBack == null) 20.dp else 6.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) IconButton(onBack) { Icon(if (close) AppIcons.Close else AppIcons.Back, if (close) "닫기" else "뒤로") }
        Text(
            title, Modifier.weight(1f).padding(start = if (onBack == null) 0.dp else 4.dp).semantics { heading() },
            style = if (onBack == null) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleLarge,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        actions()
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier, trailing: String = "") {
    Row(modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 8.dp), verticalAlignment = Alignment.Bottom) {
        Text(text, Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.titleSmall)
        if (trailing.isNotEmpty()) Text(trailing, style = MaterialTheme.typography.bodySmall, color = LocalInk.current.soft)
    }
}

@Composable
fun Line(modifier: Modifier = Modifier) = HorizontalDivider(modifier, 1.dp, LocalInk.current.line)

@Composable
fun Choice(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val ink = LocalInk.current
    Box(
        modifier.heightIn(min = 44.dp).clip(RoundedCornerShape(8.dp))
            .background(if (selected) ink.ink else ink.sheet)
            .border(1.dp, if (selected) ink.ink else ink.line, RoundedCornerShape(8.dp))
            .selectable(selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, style = MaterialTheme.typography.bodyMedium, color = if (selected) ink.onInk else ink.ink, textAlign = TextAlign.Center) }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Choices(options: List<String>, selected: String, onSelect: (String) -> Unit, modifier: Modifier = Modifier) {
    FlowRow(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { Choice(it, it == selected, { onSelect(it) }) }
    }
}

/** 장부의 줄 위에 적는 것 같은 입력칸. */
@Composable
fun LineField(
    value: String,
    onChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    error: String = "",
    help: String = "",
    singleLine: Boolean = true,
    textStyle: TextStyle = MaterialTheme.typography.bodyLarge,
    keyboard: KeyboardOptions = KeyboardOptions.Default,
    actions: KeyboardActions = KeyboardActions.Default,
    transformation: VisualTransformation = VisualTransformation.None,
    trailing: @Composable (() -> Unit)? = null,
) {
    val ink = LocalInk.current
    TextField(
        value, onChange, modifier.fillMaxWidth(),
        textStyle = textStyle,
        label = { Text(label) },
        placeholder = if (placeholder.isEmpty()) null else ({ Text(placeholder, style = textStyle, color = ink.soft) }),
        supportingText = (error.ifEmpty { help }).takeIf { it.isNotEmpty() }?.let { { Text(it, style = MaterialTheme.typography.bodySmall) } },
        isError = error.isNotEmpty(),
        singleLine = singleLine,
        keyboardOptions = keyboard, keyboardActions = actions, visualTransformation = transformation,
        trailingIcon = trailing,
        colors = TextFieldDefaults.colors(
            focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent, errorContainerColor = Color.Transparent,
            focusedIndicatorColor = ink.ink, unfocusedIndicatorColor = ink.line,
            focusedLabelColor = ink.soft, unfocusedLabelColor = ink.soft,
        ),
    )
}

/** 숫자만 받아 세 자리마다 쉼표를 보인다. 저장되는 글에는 쉼표가 없다. */
object Grouping : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val raw = text.text
        val shown = if (raw.isEmpty()) "" else raw.reversed().chunked(3).joinToString(",").reversed()
        // 원문 i번째 자리 앞에 놓이는 쉼표 수. 뒤에서부터 세 자리씩 끊기므로 남은 자릿수로 센다.
        fun commasBefore(i: Int): Int = if (raw.isEmpty()) 0 else (raw.length - 1) / 3 - ((raw.length - i) / 3).coerceAtMost((raw.length - 1) / 3)
        val mapping = object : OffsetMapping {
            override fun originalToTransformed(offset: Int) = (offset + commasBefore(offset)).coerceIn(0, shown.length)
            override fun transformedToOriginal(offset: Int) = shown.take(offset).count { it != ',' }
        }
        return TransformedText(AnnotatedString(shown), mapping)
    }
}

@Composable
fun AmountField(digits: String, onChange: (String) -> Unit, label: String, modifier: Modifier = Modifier, error: String = "", keyboard: KeyboardOptions = KeyboardOptions.Default, actions: KeyboardActions = KeyboardActions.Default) {
    val amount = digits.toLongOrNull() ?: 0
    LineField(
        digits,
        { typed -> onChange(typed.filter { it in '0'..'9' }.trimStart('0').take(12)) },
        label, modifier, placeholder = "0", error = error,
        help = if (amount >= 10_000) Money.short(amount) else "",
        textStyle = MaterialTheme.typography.headlineMedium,
        keyboard = keyboard.copy(keyboardType = KeyboardType.Number), actions = actions,
        transformation = Grouping,
        trailing = { Text("원", Modifier.padding(end = 4.dp), style = MaterialTheme.typography.titleMedium, color = LocalInk.current.soft) },
    )
}

/** 날짜를 손으로 쳐도 되고 달력에서 골라도 된다. 읽은 결과를 바로 아래에 보여 준다. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateField(
    text: String, onChange: (String) -> Unit, today: String, modifier: Modifier = Modifier,
    label: String = "날짜", optional: Boolean = false, showError: Boolean = false,
) {
    var picking by remember { mutableStateOf(false) }
    val parsed = DateInput.parseLoose(text, today)
    LineField(
        text, onChange, label, modifier,
        placeholder = "예: 240315, 3월 15일, 어제",
        help = parsed?.let { Days.long(it) } ?: if (text.isBlank() && optional) "비워 두면 '날짜 모름'으로 적어요" else "",
        error = if (parsed == null && (text.isNotBlank() || (showError && !optional))) "날짜를 읽지 못했어요. 240315처럼 적어 주세요" else "",
        trailing = { IconButton({ picking = true }) { Icon(AppIcons.Calendar, "달력에서 고르기") } },
    )
    if (picking) {
        val state = rememberDatePickerState(Days.toUtcMillis(parsed ?: today))
        DatePickerDialog(
            onDismissRequest = { picking = false },
            confirmButton = {
                TextButton({
                    state.selectedDateMillis?.let { onChange(Days.dotted(Days.fromUtcMillis(it))) }
                    picking = false
                }) { Text("고르기") }
            },
            dismissButton = { TextButton({ picking = false }) { Text("취소") } },
        ) { DatePicker(state) }
    }
}

@Composable
fun PrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    Button(onClick, modifier.heightIn(min = 52.dp), enabled, shape = RoundedCornerShape(10.dp)) {
        Text(text, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
fun SecondaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null) {
    OutlinedButton(onClick, modifier.heightIn(min = 52.dp), shape = RoundedCornerShape(10.dp), border = androidx.compose.foundation.BorderStroke(1.dp, LocalInk.current.line)) {
        if (icon != null) Icon(icon, null, Modifier.padding(end = 6.dp).size(18.dp))
        Text(text, style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.Center)
    }
}

/** 기록 한 줄. 사람 화면에서는 이름 대신 종류를 앞세운다. */
@Composable
fun RecordRow(record: LedgerRecord, title: String, detail: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MiniEnvelope(record.kind)
        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = LocalInk.current.soft, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(amountText(record), style = MaterialTheme.typography.titleMedium, color = record.direction.color())
            Text(record.direction.label, style = MaterialTheme.typography.bodySmall, color = LocalInk.current.soft)
        }
    }
}

fun amountText(record: LedgerRecord): String =
    if (record.amount == 0L) record.gift.ifBlank { "금액 없음" }.let { if (it.length > 8) it.take(7) + "…" else it } else Money.short(record.amount)

@Composable
fun Card(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val ink = LocalInk.current
    Column(modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(ink.sheet).border(1.dp, ink.line, RoundedCornerShape(12.dp)), content = content)
}

@Composable
fun Empty(title: String, body: String, modifier: Modifier = Modifier, actions: @Composable ColumnScope.() -> Unit = {}) {
    Column(modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 48.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        Text(body, style = MaterialTheme.typography.bodyMedium, color = LocalInk.current.soft, textAlign = TextAlign.Center)
        actions()
    }
}

@Composable
fun Confirm(title: String, body: String, confirm: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        text = { Text(body, style = MaterialTheme.typography.bodyMedium) },
        confirmButton = { TextButton({ onConfirm(); onDismiss() }) { Text(confirm) } },
        dismissButton = { TextButton(onDismiss) { Text("취소") } },
    )
}
