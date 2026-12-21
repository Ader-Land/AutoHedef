package com.autohedef.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.autohedef.domain.Attachment
import com.autohedef.domain.DueScope
import com.autohedef.domain.Homework
import com.autohedef.domain.HomeworkQuery
import com.autohedef.domain.HwState
import com.autohedef.domain.Removed
import com.autohedef.domain.SortKey
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** Uygulama açık kaldıkça seçimler korunur. */
object AllHomeworkFilters {
    var query by mutableStateOf(HomeworkQuery())
    var expanded by mutableStateOf(false)
}

private val DAY = DateTimeFormatter.ofPattern("dd.MM.yyyy")

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AllHomeworkControls(all: List<Homework>, today: LocalDate) {
    val query = AllHomeworkFilters.query
    fun set(new: HomeworkQuery) {
        AllHomeworkFilters.query = new
    }

    Text("Detaylar: ${all.count { it.detail != null }}/${all.size}")
    SearchField("Her şeyde ara", query.text) { set(query.copy(text = it)) }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        TextButton({ AllHomeworkFilters.expanded = !AllHomeworkFilters.expanded }) {
            Text(if (AllHomeworkFilters.expanded) "Filtreleri gizle ▴" else "Ayrıntılı arama ve filtreler ▾")
        }
        if (query.activeFilters > 0) TextButton({ set(query.cleared()) }) { Text("Temizle (${query.activeFilters})") }
    }

    if (AllHomeworkFilters.expanded) {
        SearchField("Başlıkta ara", query.title) { set(query.copy(title = it)) }
        SearchField("Açıklamada ara", query.body) { set(query.copy(body = it)) }
        SearchField("Ekli dosya adında ara", query.file) { set(query.copy(file = it)) }

        fun values(pick: (Homework) -> String?) =
            all.mapNotNull(pick).filter { it.isNotBlank() }.distinct().sorted().map { it to it }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MultiPicker("Ders", values { it.course }, query.courses) { set(query.copy(courses = it)) }
            MultiPicker("Öğretmen", values { it.teacher }, query.teachers) { set(query.copy(teachers = it)) }
            MultiPicker("Ödev tipi", values { it.detail?.type }, query.types) { set(query.copy(types = it)) }
            MultiPicker("Durumum", HwState.entries.map { it to "${it.emoji} ${it.label}" }, query.states) {
                set(query.copy(states = it))
            }
            MultiPicker("Okul sonucu", values { it.school }, query.schools) { set(query.copy(schools = it)) }
        }
        DateRange("Teslim", query.dueFrom, query.dueTo) { from, to -> set(query.copy(dueFrom = from, dueTo = to)) }
        DateRange("Veriliş", query.givenFrom, query.givenTo) { from, to -> set(query.copy(givenFrom = from, givenTo = to)) }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Picker("Tarih: ${query.scope.label}", DueScope.entries.map { it to it.label }) { set(query.copy(scope = it)) }
            Picker("Ek: ${query.attachment.label}", Attachment.entries.map { it to it.label }) {
                set(query.copy(attachment = it))
            }
            Picker("Kaldırılan: ${query.removed.label}", Removed.entries.map { it to it.label }) {
                set(query.copy(removed = it))
            }
        }
    }

    val keys = SortKey.entries.map { it to it.label }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Picker("Sırala: ${query.sort.label}", keys) { set(query.copy(sort = it)) }
        OutlinedButton({ set(query.copy(ascending = !query.ascending)) }) {
            Text(if (query.ascending) "↑ Artan" else "↓ Azalan")
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Picker("Sonra: ${query.then.label}", keys) { set(query.copy(then = it)) }
        OutlinedButton({ set(query.copy(thenAscending = !query.thenAscending)) }) {
            Text(if (query.thenAscending) "↑ Artan" else "↓ Azalan")
        }
    }
    Text("${query.apply(all, today).size} ödev")
}

@Composable
private fun SearchField(label: String, value: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value, onChange, Modifier.fillMaxWidth(), label = { Text(label) }, singleLine = true,
        trailingIcon = if (value.isEmpty()) null else {
            { TextButton({ onChange("") }) { Text("✕") } }
        },
    )
}

/** Birden fazla değer seçilebilen açılır liste. */
@Composable
private fun <T> MultiPicker(title: String, options: List<Pair<T, String>>, selected: Set<T>, onChange: (Set<T>) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        OutlinedButton({ open = true }) {
            Text(if (selected.isEmpty()) "$title ▾" else "$title (${selected.size}) ▾")
        }
        DropdownMenu(open, { open = false }) {
            if (options.isEmpty()) DropdownMenuItem(text = { Text("Henüz seçenek yok") }, onClick = { open = false })
            options.forEach { (value, label) ->
                val on = value in selected
                DropdownMenuItem(
                    text = { Text(if (on) "☑ $label" else "☐ $label") },
                    onClick = { onChange(if (on) selected - value else selected + value) },
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DateRange(title: String, from: LocalDate?, to: LocalDate?, onChange: (LocalDate?, LocalDate?) -> Unit) {
    val context = LocalContext.current
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton({ pickDate(context, from ?: LocalDate.now()) { onChange(it, to) } }) {
            Text("$title ≥ ${from?.format(DAY) ?: "…"}")
        }
        OutlinedButton({ pickDate(context, to ?: from ?: LocalDate.now()) { onChange(from, it) } }) {
            Text("$title ≤ ${to?.format(DAY) ?: "…"}")
        }
        if (from != null || to != null) TextButton({ onChange(null, null) }) { Text("✕") }
    }
}
