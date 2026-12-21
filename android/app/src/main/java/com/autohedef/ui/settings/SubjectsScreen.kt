package com.autohedef.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.autohedef.domain.MAX_WEIGHT
import com.autohedef.domain.Subject
import com.autohedef.domain.SubjectConfig
import com.autohedef.schedule.Controller
import com.autohedef.ui.components.NumberField
import com.autohedef.ui.components.ScreenScaffold
import com.autohedef.ui.components.ScrollColumn
import com.autohedef.ui.components.Sheet
import kotlin.math.roundToInt

private fun summary(config: SubjectConfig): String = when {
    config.fixed != null -> "Her gün ${config.fixed}"
    config.weight == 0 -> "Kapalı"
    else -> "Ağırlık ${config.weight} · ${config.min}–${config.max} soru"
}

@Composable
fun SubjectsScreen(controller: Controller, onBack: () -> Unit) {
    var settings by remember { mutableStateOf(controller.store.settings) }
    var editing by remember { mutableStateOf<Subject?>(null) }

    ScreenScaffold("Dersler", onBack) { modifier ->
        ScrollColumn(modifier) {
            Text(
                "Sabit sayılı ders her gün girilir. Diğerlerinden ağırlığa göre günde 1–2 ders seçilir.",
                Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Subject.entries.forEach { subject ->
                ListItem(
                    headlineContent = { Text(subject.label) },
                    supportingContent = { Text(summary(settings.config(subject))) },
                    modifier = Modifier.clickable(onClickLabel = "Düzenle") { editing = subject },
                )
            }
        }
    }

    editing?.let { subject ->
        SubjectSheet(subject, settings.config(subject), onDismiss = { editing = null }) { config ->
            settings = settings.copy(subjects = settings.subjects + (subject to config))
            controller.updateSettings(settings)
            editing = null
        }
    }
}

@Composable
private fun SubjectSheet(subject: Subject, config: SubjectConfig, onDismiss: () -> Unit, onSave: (SubjectConfig) -> Unit) {
    var isFixed by remember { mutableStateOf(config.fixed != null) }
    var fixed by remember { mutableStateOf(config.fixed?.toString() ?: "20") }
    var weight by remember { mutableIntStateOf(config.weight) }
    var min by remember { mutableStateOf(config.min.toString()) }
    var max by remember { mutableStateOf(config.max.toString()) }
    val low = min.toIntOrNull()
    val high = max.toIntOrNull()
    val rangeError = !isFixed && (low == null || high == null || low < 1 || high < low)
    val valid = if (isFixed) fixed.toIntOrNull() != null else !rangeError
    val field = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)

    Sheet(subject.label, onDismiss) {
        SingleChoiceSegmentedButtonRow(field.fillMaxWidth()) {
            listOf("Otomatik", "Sabit sayı").forEachIndexed { i, label ->
                SegmentedButton(
                    selected = isFixed == (i == 1),
                    onClick = { isFixed = i == 1 },
                    shape = SegmentedButtonDefaults.itemShape(i, 2),
                ) { Text(label) }
            }
        }
        if (isFixed) {
            NumberField("Her gün girilecek sayı", fixed, { fixed = it }, field.fillMaxWidth(), ImeAction.Done)
        } else {
            Text(if (weight == 0) "Ağırlık: 0 (hiç seçilmez)" else "Ağırlık: $weight", field)
            Slider(
                value = weight.toFloat(),
                onValueChange = { weight = it.roundToInt() },
                valueRange = 0f..MAX_WEIGHT.toFloat(),
                steps = MAX_WEIGHT - 1,
                modifier = field.semantics { contentDescription = "Ağırlık" },
            )
            Row(field, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NumberField("En az", min, { min = it }, Modifier.weight(1f))
                NumberField("En çok", max, { max = it }, Modifier.weight(1f), ImeAction.Done)
            }
            if (rangeError) {
                Text("En az 1 olmalı; en çok, en azdan küçük olamaz.", field, color = MaterialTheme.colorScheme.error)
            }
        }
        Button(
            onClick = {
                onSave(
                    SubjectConfig(
                        fixed = if (isFixed) fixed.toInt() else null,
                        weight = weight,
                        min = low?.coerceAtLeast(1) ?: config.min,
                        max = high?.coerceAtLeast(low ?: 1) ?: config.max,
                    ),
                )
            },
            enabled = valid,
            modifier = field.fillMaxWidth(),
        ) { Text("Kaydet") }
    }
}
