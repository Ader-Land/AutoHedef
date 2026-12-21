package com.autohedef.ui.homework

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.autohedef.R
import com.autohedef.domain.Attachment
import com.autohedef.domain.DueScope
import com.autohedef.domain.Homework
import com.autohedef.domain.HomeworkQuery
import com.autohedef.domain.HwState
import com.autohedef.domain.Removed
import com.autohedef.domain.SortKey
import com.autohedef.ui.components.SectionTitle
import com.autohedef.ui.components.Sheet
import com.autohedef.ui.components.clearListItemColors
import java.time.LocalDate
import java.time.ZoneOffset

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> Chips(title: String, options: List<Pair<T, String>>, selected: (T) -> Boolean, onClick: (T) -> Unit) {
    if (options.isEmpty()) return
    SectionTitle(title)
    FlowRow(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { (value, label) ->
            FilterChip(selected(value), { onClick(value) }, label = { Text(label) })
        }
    }
}

private fun <T> Set<T>.toggle(value: T) = if (value in this) this - value else this + value

@Composable
fun FilterSheet(
    query: HomeworkQuery,
    all: List<Homework>,
    showScope: Boolean,
    count: Int,
    onChange: (HomeworkQuery) -> Unit,
    onDismiss: () -> Unit,
) {
    fun values(pick: (Homework) -> String?) =
        all.mapNotNull(pick).filter { it.isNotBlank() }.distinct().sorted().map { it to it }

    Sheet("Filtrele", onDismiss) {
        SectionTitle("Alanda ara")
        TextFilter("Başlık", query.title) { onChange(query.copy(title = it)) }
        TextFilter("Açıklama", query.body) { onChange(query.copy(body = it)) }
        TextFilter("Ekli dosya adı", query.file) { onChange(query.copy(file = it)) }

        Chips("Ders", values { it.course }, { it in query.courses }) { onChange(query.copy(courses = query.courses.toggle(it))) }
        Chips("Öğretmen", values { it.teacher }, { it in query.teachers }) {
            onChange(query.copy(teachers = query.teachers.toggle(it)))
        }
        Chips("Ödev tipi", values { it.detail?.type }, { it in query.types }) {
            onChange(query.copy(types = query.types.toggle(it)))
        }
        Chips("Durumum", HwState.entries.map { it to it.label }, { it in query.states }) {
            onChange(query.copy(states = query.states.toggle(it)))
        }
        Chips("Okul sonucu", values { it.school }, { it in query.schools }) {
            onChange(query.copy(schools = query.schools.toggle(it)))
        }

        SectionTitle("Tarih aralığı")
        DateRangeRow("Teslim", query.dueFrom, query.dueTo) { from, to -> onChange(query.copy(dueFrom = from, dueTo = to)) }
        DateRangeRow("Veriliş", query.givenFrom, query.givenTo) { from, to ->
            onChange(query.copy(givenFrom = from, givenTo = to))
        }

        if (showScope) {
            Chips("Teslim durumu", DueScope.entries.map { it to it.label }, { it == query.scope }) {
                onChange(query.copy(scope = it))
            }
        }
        Chips("Ekli dosya", Attachment.entries.map { it to it.label }, { it == query.attachment }) {
            onChange(query.copy(attachment = it))
        }
        Chips("Siteden kaldırılanlar", Removed.entries.map { it to it.label }, { it == query.removed }) {
            onChange(query.copy(removed = it))
        }

        TextButton({ onChange(query.cleared()) }, Modifier.padding(horizontal = 8.dp, vertical = 8.dp)) {
            Text("Tümünü temizle")
        }
        Button(onDismiss, Modifier.fillMaxWidth().padding(horizontal = 16.dp)) { Text("$count ödevi göster") }
    }
}

@Composable
private fun TextFilter(label: String, value: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value, onChange, Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        label = { Text(label) }, singleLine = true,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DateRangeRow(title: String, from: LocalDate?, to: LocalDate?, onChange: (LocalDate?, LocalDate?) -> Unit) {
    var picking by remember { mutableStateOf(false) }
    val text = if (from == null && to == null) {
        "Her zaman"
    } else {
        "${from?.format(DAY_FORMAT) ?: "…"} – ${to?.format(DAY_FORMAT) ?: "…"}"
    }
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = { Text(text) },
        leadingContent = { Icon(painterResource(R.drawable.ic_event), null) },
        trailingContent = if (from == null && to == null) {
            null
        } else {
            { TextButton({ onChange(null, null) }) { Text("Kaldır") } }
        },
        colors = clearListItemColors(),
        modifier = Modifier.clickable { picking = true },
    )
    if (picking) {
        fun millis(date: LocalDate?) = date?.atStartOfDay(ZoneOffset.UTC)?.toInstant()?.toEpochMilli()
        val state = rememberDateRangePickerState(millis(from), millis(to))
        DatePickerDialog(
            onDismissRequest = { picking = false },
            confirmButton = {
                TextButton({
                    val start = state.selectedStartDateMillis?.let(::toDate)
                    // Tek gün seçildiyse aralık o gündür.
                    onChange(start, state.selectedEndDateMillis?.let(::toDate) ?: start)
                    picking = false
                }) { Text("Tamam") }
            },
            dismissButton = { TextButton({ picking = false }) { Text("Vazgeç") } },
        ) { DateRangePicker(state, Modifier.height(480.dp)) }
    }
}

@Composable
fun SortSheet(
    query: HomeworkQuery,
    customSort: Boolean,
    onChange: (HomeworkQuery) -> Unit,
    onDefault: () -> Unit,
    onDismiss: () -> Unit,
) {
    Sheet("Sırala", onDismiss) {
        Chips("Ölçüt", SortKey.entries.map { it to it.label }, { it == query.sort }) { onChange(query.copy(sort = it)) }
        Chips("Yön", listOf(true to "Artan", false to "Azalan"), { it == query.ascending }) {
            onChange(query.copy(ascending = it))
        }
        Chips("Eşitse", SortKey.entries.map { it to it.label }, { it == query.then }) { onChange(query.copy(then = it)) }
        Chips("Eşitlik yönü", listOf(true to "Artan", false to "Azalan"), { it == query.thenAscending }) {
            onChange(query.copy(thenAscending = it))
        }
        if (customSort) {
            ListItem(
                headlineContent = { Text("Varsayılan sıraya dön") },
                leadingContent = { Icon(painterResource(R.drawable.ic_replay), null) },
                colors = clearListItemColors(),
                modifier = Modifier.semantics { selected = false }.clickable { onDefault(); onDismiss() },
            )
        }
    }
}
