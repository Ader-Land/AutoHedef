package com.autohedef.ui.tomorrow

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.autohedef.domain.dishName
import com.autohedef.domain.mainDish
import java.time.format.DateTimeFormatter
import java.util.Locale

private val DAY = DateTimeFormatter.ofPattern("d MMMM", Locale.forLanguageTag("tr"))

/** Okuma sonucu; menü ancak onaylanınca kaydedilir. */
@Composable
fun MenuDialog(model: TomorrowViewModel) {
    when (val step = model.importing) {
        null -> Unit
        MenuImport.Reading -> AlertDialog(
            onDismissRequest = {},
            title = { Text("Menü okunuyor") },
            text = { LinearProgressIndicator(Modifier.fillMaxWidth()) },
            confirmButton = {},
            dismissButton = { TextButton(model::closeImport) { Text("Vazgeç") } },
        )
        is MenuImport.Failed -> AlertDialog(
            onDismissRequest = model::closeImport,
            title = { Text("Menü eklenemedi") },
            text = { Text(step.reason) },
            confirmButton = { TextButton(model::closeImport) { Text("Tamam") } },
        )
        is MenuImport.Ready -> {
            val menu = step.menu
            val month = menu.month
            AlertDialog(
                onDismissRequest = model::closeImport,
                title = { Text(if (month == null) "Yemek menüsü" else "${monthName(month)} ${month.year} menüsü") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("${menu.days.size} günün yemeği okundu.")
                        menu.days.toSortedMap().entries.take(3).forEach { (date, dishes) ->
                            Text("${date.format(DAY)}: ${dishName(mainDish(dishes).orEmpty())}")
                        }
                    }
                },
                confirmButton = { TextButton({ model.saveMenu(menu) }) { Text("Kaydet") } },
                dismissButton = { TextButton(model::closeImport) { Text("Vazgeç") } },
            )
        }
    }
}
