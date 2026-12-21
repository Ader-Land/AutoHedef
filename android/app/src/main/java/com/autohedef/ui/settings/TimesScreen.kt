package com.autohedef.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.autohedef.domain.DaySchedule
import com.autohedef.schedule.Controller
import com.autohedef.ui.components.ErrorBanner
import com.autohedef.ui.components.ScreenScaffold
import com.autohedef.ui.components.ScrollColumn
import com.autohedef.ui.theme.tabular
import java.time.LocalTime
import java.time.format.DateTimeFormatter

private val CLOCK = DateTimeFormatter.ofPattern("HH:mm")

private enum class Slot(val label: String) { NOTIFY("Bildirim"), START("Giriş başlangıcı"), END("Giriş bitişi") }

private fun DaySchedule.get(slot: Slot) = when (slot) {
    Slot.NOTIFY -> notify
    Slot.START -> start
    Slot.END -> end
}

private fun DaySchedule.with(slot: Slot, time: LocalTime) = when (slot) {
    Slot.NOTIFY -> copy(notify = time)
    Slot.START -> copy(start = time)
    Slot.END -> copy(end = time)
}

@Composable
fun TimesScreen(controller: Controller, onBack: () -> Unit) {
    var settings by remember { mutableStateOf(controller.store.settings) }
    var weekend by rememberSaveable { mutableIntStateOf(0) }
    var picking by remember { mutableStateOf<Slot?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    val schedule = if (weekend == 1) settings.weekend else settings.weekday

    ScreenScaffold("Saatler", onBack) { modifier ->
        ScrollColumn(modifier) {
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                listOf("Hafta içi", "Hafta sonu").forEachIndexed { i, label ->
                    SegmentedButton(
                        selected = weekend == i,
                        onClick = { weekend = i; error = null },
                        shape = SegmentedButtonDefaults.itemShape(i, 2),
                    ) { Text(label) }
                }
            }
            Slot.entries.forEach { slot ->
                ListItem(
                    headlineContent = { Text(slot.label) },
                    trailingContent = {
                        Text(schedule.get(slot).format(CLOCK), style = MaterialTheme.typography.titleLarge.tabular())
                    },
                    modifier = Modifier.clickable(onClickLabel = "Saati değiştir") { picking = slot },
                )
            }
            error?.let { ErrorBanner("$it Değişiklik kaydedilmedi.") }
            Text(
                "Giriş, aralığın içinden her gün rastgele seçilen dakikada yapılır. Saatler Türkiye saatidir.",
                Modifier.padding(16.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    picking?.let { slot ->
        TimeDialog(slot.label, schedule.get(slot), { picking = null }) { time ->
            val changed = schedule.with(slot, time)
            error = changed.error()
            if (error == null) {
                settings = if (weekend == 1) settings.copy(weekend = changed) else settings.copy(weekday = changed)
                controller.updateSettings(settings)
            }
            picking = null
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeDialog(title: String, initial: LocalTime, onDismiss: () -> Unit, onPick: (LocalTime) -> Unit) {
    val state = rememberTimePickerState(initial.hour, initial.minute, is24Hour = true)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { TimePicker(state) },
        confirmButton = { TextButton({ onPick(LocalTime.of(state.hour, state.minute)) }) { Text("Tamam") } },
        dismissButton = { TextButton(onDismiss) { Text("Vazgeç") } },
    )
}
