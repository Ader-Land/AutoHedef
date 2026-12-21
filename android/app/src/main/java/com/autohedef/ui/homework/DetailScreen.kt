package com.autohedef.ui.homework

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.autohedef.domain.HwState
import com.autohedef.domain.SITE_ZONE
import com.autohedef.ui.components.ErrorBanner
import com.autohedef.ui.components.Message
import com.autohedef.ui.components.ScreenScaffold
import com.autohedef.ui.components.ScrollColumn
import com.autohedef.ui.components.SectionTitle
import java.time.LocalDate

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DetailScreen(model: HomeworkViewModel, id: String, onBack: () -> Unit) {
    val state by model.state.collectAsStateWithLifecycle()
    val item = state.list.firstOrNull { it.id == id }
    var choosing by rememberSaveable { mutableStateOf(false) }
    var attempt by remember { mutableIntStateOf(0) }
    var error by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(false) }

    val needsDetail = item != null && item.detail == null && !item.removed
    LaunchedEffect(id, needsDetail, attempt) {
        if (needsDetail) {
            loading = true
            error = model.loadDetail(id)
            loading = false
        }
    }
    // Açıklamayı ilk görüşte "Yeni" olmaktan çıkar.
    LaunchedEffect(id, item?.detail != null) {
        if (item?.detail != null && item.state == HwState.NEW) model.setState(id, HwState.SEEN)
    }

    ScreenScaffold("Ödev", onBack) { modifier ->
        if (item == null) {
            Message(if (state.loaded) "Ödev bulunamadı." else "Yükleniyor…", modifier)
            return@ScreenScaffold
        }
        ScrollColumn(modifier) {
            Text(
                item.title,
                Modifier.padding(horizontal = 16.dp).semantics { heading() },
                style = MaterialTheme.typography.headlineSmall,
            )
            Text(
                "${item.course} · ${item.teacher}",
                Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            ListItem(
                headlineContent = { Text("${item.due.format(DAY_FORMAT)} · ${daysLeft(item.due, LocalDate.now(SITE_ZONE))}") },
                overlineContent = { Text("Teslim") },
            )
            ListItem(
                headlineContent = { Text(item.school + if (item.removed) " · siteden kaldırıldı" else "") },
                overlineContent = { Text("Okul sonucu") },
            )

            SectionTitle("Durumum")
            FlowRow(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StateChip(item) { choosing = true }
                item.state.next.filter { it != HwState.PLANNED }.forEach { next ->
                    FilledTonalButton({ model.setState(item.id, next) }) {
                        Icon(painterResource(next.icon), null, Modifier.padding(end = 8.dp))
                        Text(next.label)
                    }
                }
            }

            SectionTitle("Açıklama")
            val detail = item.detail
            if (detail != null) {
                SelectionContainer {
                    Text(detail.body.ifEmpty { "Açıklama yok." }, Modifier.padding(horizontal = 16.dp).fillMaxWidth())
                }
                if (detail.type.isNotEmpty()) {
                    ListItem(headlineContent = { Text(detail.type) }, overlineContent = { Text("Ödev tipi") })
                }
                if (detail.given.isNotEmpty()) {
                    ListItem(headlineContent = { Text(detail.given) }, overlineContent = { Text("Veriliş") })
                }
                if (detail.attachments.isNotEmpty()) {
                    SectionTitle("Ekli dosyalar")
                    detail.attachments.forEach { name ->
                        ListItem(headlineContent = { Text(name) }, supportingContent = { Text("OkulSis'ten indir") })
                    }
                }
            } else if (loading) {
                LinearProgressIndicator(Modifier.fillMaxWidth().padding(16.dp))
            } else if (item.removed) {
                Text("Ödev siteden kaldırıldığı için açıklaması alınamıyor.", Modifier.padding(horizontal = 16.dp))
            } else {
                error?.let { ErrorBanner(it, action = "Tekrar dene", onAction = { attempt++ }) }
            }
        }
    }

    if (choosing && item != null) {
        StateSheet(item, { new, day -> model.setState(item.id, new, day) }, { choosing = false })
    }
}
