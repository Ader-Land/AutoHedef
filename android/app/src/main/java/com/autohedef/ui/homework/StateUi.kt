package com.autohedef.ui.homework

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.autohedef.R
import com.autohedef.domain.Homework
import com.autohedef.domain.HwState
import com.autohedef.domain.SITE_ZONE
import com.autohedef.ui.components.SectionTitle
import com.autohedef.ui.components.Sheet
import com.autohedef.ui.components.clearListItemColors
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

val DAY_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("dd.MM.yyyy")

val HwState.icon: Int
    get() = when (this) {
        HwState.NEW -> R.drawable.ic_circle
        HwState.SEEN -> R.drawable.ic_visibility
        HwState.PLANNED -> R.drawable.ic_event
        HwState.STARTED -> R.drawable.ic_play
        HwState.PAUSED -> R.drawable.ic_pause
        HwState.STUCK -> R.drawable.ic_help
        HwState.FINISHED -> R.drawable.ic_done
        HwState.SUBMITTED -> R.drawable.ic_send
        HwState.FIX -> R.drawable.ic_replay
        HwState.DONE -> R.drawable.ic_done_all
        HwState.SKIPPED -> R.drawable.ic_block
    }

fun stateText(item: Homework): String = item.planned?.takeIf { item.state == HwState.PLANNED }
    ?.let { "${item.state.label} · ${it.format(DAY_FORMAT)}" } ?: item.state.label

@Composable
fun StateChip(item: Homework, onClick: () -> Unit) {
    AssistChip(
        onClick = onClick,
        label = { Text(stateText(item)) },
        leadingIcon = { Icon(painterResource(item.state.icon), null, Modifier.size(AssistChipDefaults.IconSize)) },
        modifier = Modifier.semantics { stateDescription = "Durumum: ${stateText(item)}. Değiştirmek için dokun" },
    )
}

/** Önerilen adımlar üstte, tüm durumlar altta. "Planladım" gün seçtirir. */
@Composable
fun StateSheet(item: Homework, onPick: (HwState, LocalDate?) -> Unit, onDismiss: () -> Unit) {
    var planning by remember { mutableStateOf(false) }

    fun choose(state: HwState) {
        if (state == HwState.PLANNED) {
            planning = true
        } else {
            onPick(state, null)
            onDismiss()
        }
    }

    Sheet(item.title, onDismiss) {
        @Composable
        fun row(state: HwState) {
            ListItem(
                headlineContent = { Text(state.label) },
                leadingContent = { Icon(painterResource(state.icon), null) },
                trailingContent = if (state == item.state) {
                    { Icon(painterResource(R.drawable.ic_done), null, tint = MaterialTheme.colorScheme.primary) }
                } else {
                    null
                },
                colors = clearListItemColors(),
                modifier = Modifier.semantics { selected = state == item.state }.clickable { choose(state) },
            )
        }
        if (item.state.next.isNotEmpty()) {
            SectionTitle("Sıradaki adım")
            item.state.next.forEach { row(it) }
            SectionTitle("Tüm durumlar")
        }
        HwState.entries.filter { it !in item.state.next }.forEach { row(it) }
    }

    if (planning) {
        DayDialog(item.planned ?: LocalDate.now(SITE_ZONE), { onPick(HwState.PLANNED, it); onDismiss() }, { planning = false })
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DayDialog(initial: LocalDate, onPick: (LocalDate) -> Unit, onDismiss: () -> Unit) {
    val state = rememberDatePickerState(initial.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                enabled = state.selectedDateMillis != null,
                onClick = {
                    state.selectedDateMillis?.let { onPick(toDate(it)) }
                    onDismiss()
                },
            ) { Text("Tamam") }
        },
        dismissButton = { TextButton(onDismiss) { Text("Vazgeç") } },
    ) { DatePicker(state) }
}

fun toDate(utcMillis: Long): LocalDate = Instant.ofEpochMilli(utcMillis).atZone(ZoneOffset.UTC).toLocalDate()
