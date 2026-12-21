package com.autohedef.ui.today

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.autohedef.data.DayPlan
import com.autohedef.domain.Subject
import com.autohedef.ui.components.NumberField
import com.autohedef.ui.components.Sheet

@Composable
fun PlanSheet(plan: DayPlan, onApprove: (Map<Subject, Int>) -> Unit, onDismiss: () -> Unit) {
    var fields by remember(plan.date) { mutableStateOf(plan.values.mapValues { it.value.toString() }) }
    var showAll by remember { mutableStateOf(false) }
    // Sıfırlanan alan yazarken listeden kaybolmasın diye görünürlük başlangıç değerine göre.
    val shown = Subject.entries.filter { showAll || (plan.values[it] ?: 0) > 0 }

    Sheet("Sayıları düzenle", onDismiss) {
        shown.forEach { subject ->
            NumberField(
                subject.label,
                fields[subject].orEmpty(),
                { fields = fields + (subject to it) },
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            )
        }
        if (!showAll) TextButton({ showAll = true }, Modifier.padding(horizontal = 8.dp)) { Text("Ders ekle") }
        Button(
            onClick = {
                onApprove(fields.mapValues { it.value.toIntOrNull() ?: 0 })
                onDismiss()
            },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        ) { Text("Onayla") }
    }
}
