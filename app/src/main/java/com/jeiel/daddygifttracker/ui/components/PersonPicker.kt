package com.jeiel.daddygifttracker.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.jeiel.daddygifttracker.data.Person
import com.jeiel.daddygifttracker.data.PersonRef
import com.jeiel.daddygifttracker.domain.Book
import com.jeiel.daddygifttracker.domain.NameSearch
import com.jeiel.daddygifttracker.domain.Relations
import com.jeiel.daddygifttracker.ui.theme.LocalInk

/** 이름 칸의 상태. 장부의 사람을 고르면 [id]가 차고, 이름을 고치면 다시 빈다. */
class PersonInput(id: Int? = null, name: String = "", relation: String = "", asNew: Boolean = false) {
    var id by mutableStateOf(id)
    var name by mutableStateOf(name)
    var relation by mutableStateOf(relation)
    /** 이름이 같은 사람이 장부에 있어도 다른 사람으로 적겠다고 고른 상태. */
    var asNew by mutableStateOf(asNew)

    fun type(text: String) { name = text; id = null; asNew = false }
    fun pick(person: Person) { id = person.id; name = person.name; relation = person.relationType; asNew = false }
    fun clear() { type("") }

    /** 이름만 치고 고르지 않았어도 같은 이름이 하나뿐이면 그 사람으로 본다. 둘 이상이면 고를 때까지 null. */
    fun ref(book: Book): PersonRef? {
        val typed = name.trim()
        if (typed.isEmpty()) return null
        id?.takeIf { it in book.people }?.let { return PersonRef(it) }
        val same = if (asNew) emptyList() else book.ledger.people.filter { it.name == typed }
        return when (same.size) {
            0 -> PersonRef(null, typed, relation)
            1 -> PersonRef(same.single().id)
            else -> null
        }
    }

    fun person(book: Book): Person? = ref(book)?.id?.let(book.people::get)

    companion object {
        fun of(person: Person?) = PersonInput(person?.id, person?.name.orEmpty(), person?.relationType.orEmpty())

        val Saver: Saver<PersonInput, Any> = listSaver(
            { listOf(it.id ?: 0, it.name, it.relation, it.asNew) },
            { PersonInput((it[0] as Int).takeIf { id -> id > 0 }, it[1] as String, it[2] as String, it[3] as Boolean) },
        )
    }
}

fun personDetail(person: Person): String =
    listOf(person.relationType, person.groupName).filter { it.isNotBlank() }.joinToString(" · ")

/**
 * 이름을 치면 장부의 사람을 바로 아래에 보인다. 목록이 자판이나 입력칸을 덮지 않고,
 * 목록에 없는 이름도 그대로 저장할 수 있다.
 */
@Composable
fun PersonPicker(
    input: PersonInput, book: Book, modifier: Modifier = Modifier, label: String = "이름",
    error: String = "", askRelation: Boolean = true, imeAction: ImeAction = ImeAction.Default,
    trailing: @Composable (() -> Unit)? = null,
) {
    val ink = LocalInk.current
    Column(modifier.fillMaxWidth()) {
        LineField(
            input.name, input::type, label, placeholder = "홍길동",
            error = error,
            textStyle = MaterialTheme.typography.titleLarge,
            keyboard = KeyboardOptions(imeAction = imeAction),
            trailing = if (input.name.isNotEmpty()) ({ IconButton(input::clear) { Icon(AppIcons.Close, "이름 지우기") } }) else trailing,
        )
        val typed = input.name.trim()
        if (typed.isEmpty()) return@Column
        val chosen = input.id?.let(book.people::get)
        if (chosen == null && !input.asNew) {
            val found = book.ledger.people.filter { NameSearch.matches(typed, it.name) }
                .sortedWith(compareByDescending<Person> { it.name == typed }.thenByDescending { book.balances[it.id]?.lastDate.orEmpty() })
            found.take(4).forEach { person ->
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable { input.pick(person) }.padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(person.name, style = MaterialTheme.typography.titleMedium)
                    Text(personDetail(person), Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = ink.soft)
                    Text("기록 ${book.balances[person.id]?.count ?: 0}건", style = MaterialTheme.typography.bodySmall, color = ink.soft)
                }
                Line()
            }
            if (found.any { it.name == typed }) {
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable { input.asNew = true }.padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) { Text("이름이 같은 다른 사람이에요", style = MaterialTheme.typography.bodyMedium, color = ink.soft) }
            }
        }
        val isNew = input.ref(book)?.id == null && (input.asNew || book.ledger.people.none { it.name == typed })
        if (isNew && askRelation) {
            Text("처음 적는 분이에요. 어떤 사이인가요?", Modifier.padding(start = 16.dp, top = 12.dp, bottom = 8.dp), style = MaterialTheme.typography.bodySmall, color = ink.soft)
            Choices(Relations.all, input.relation, { input.relation = if (input.relation == it) "" else it })
        }
    }
}
