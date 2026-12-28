package com.autohedef.ui.homework

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.autohedef.R
import com.autohedef.domain.Homework
import com.autohedef.domain.HomeworkQuery
import com.autohedef.domain.SITE_ZONE
import com.autohedef.ui.components.ActionIcon
import com.autohedef.ui.components.ErrorBanner
import com.autohedef.ui.components.LoginForm
import com.autohedef.ui.components.Message
import com.autohedef.ui.components.ScreenScaffold
import com.autohedef.ui.components.SectionTitle
import com.autohedef.ui.components.UpdateCard
import java.time.Instant
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private val CLOCK = DateTimeFormatter.ofPattern("HH:mm")

@Composable
fun HomeworkScreen(model: HomeworkViewModel, onReport: () -> Unit, onOpen: (String) -> Unit) {
    val state by model.state.collectAsStateWithLifecycle()

    ScreenScaffold(
        "Ödevler",
        actions = {
            if (state.signedIn) {
                ActionIcon(R.drawable.ic_report, "Ödev karnesi", onReport)
                ActionIcon(R.drawable.ic_refresh, "Yenile", model::refresh, enabled = !model.refreshing)
            }
        },
    ) { modifier ->
        when {
            !state.loaded -> Message("Yükleniyor…", modifier)
            !state.signedIn -> SchoolLogin(model, modifier)
            else -> HomeworkList(model, state, modifier, onOpen)
        }
    }
}

@Composable
fun SchoolLogin(model: HomeworkViewModel, modifier: Modifier = Modifier, onDone: () -> Unit = {}) {
    LoginForm(
        title = "Ödev takibi",
        explanation = "OkulSis bilgilerin yalnızca bu telefonda, şifrelenerek saklanır. Siteye hiçbir cevap gönderilmez.",
        usernameLabel = "OkulSis kullanıcı adı",
        modifier = modifier,
        signIn = model::signIn,
        onDone = onDone,
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun HomeworkList(model: HomeworkViewModel, state: HomeworkState, modifier: Modifier, onOpen: (String) -> Unit) {
    var filtering by rememberSaveable { mutableStateOf(false) }
    var sorting by rememberSaveable { mutableStateOf(false) }
    var choosing by rememberSaveable { mutableStateOf<String?>(null) }
    val today = LocalDate.now(SITE_ZONE)
    val view = model.view
    val query = effectiveQuery(model.query, view, model.customSort)
    val shown = remember(state.list, query, today) { query.apply(state.list, today) }
    val groups = remember(shown, query.sort, today) { grouped(shown, query.sort, today) }

    PullToRefreshBox(model.refreshing, model::refresh, modifier) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
            item(key = "controls") {
                Column {
                    UpdateCard()
                    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                        HomeworkView.entries.forEachIndexed { i, option ->
                            SegmentedButton(
                                selected = view == option,
                                onClick = { model.view = option },
                                shape = SegmentedButtonDefaults.itemShape(i, HomeworkView.entries.size),
                            ) { Text(option.label, maxLines = 1) }
                        }
                    }
                    SearchBar(model, { filtering = true }, { sorting = true })
                    ActiveFilters(model.query, view, { model.query = it })
                    val last = if (state.lastCheck > 0) {
                        Instant.ofEpochMilli(state.lastCheck).atZone(SITE_ZONE).format(CLOCK)
                    } else {
                        "henüz yok"
                    }
                    val details = state.list.count { it.detail != null }
                    Text(
                        "${shown.size} ödev · son kontrol $last" +
                            (if (state.tracking) "" else " · takip kapalı") +
                            (if (details < state.list.size) " · detay $details/${state.list.size}" else ""),
                        Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (state.error.isNotEmpty()) {
                        ErrorBanner(state.error, action = "Tekrar dene", onAction = model::refresh)
                    }
                }
            }
            if (shown.isEmpty()) {
                item(key = "empty") {
                    when {
                        state.list.isEmpty() -> Message("Henüz ödev alınmadı.", action = "Yenile", onAction = model::refresh)
                        model.query.activeFilters > 0 -> Message(
                            "Aramana uyan ödev yok.",
                            action = "Filtreleri temizle",
                            onAction = { model.query = model.query.cleared() },
                        )
                        view == HomeworkView.UPCOMING -> Message("Teslim tarihi yaklaşan ödev yok.")
                        else -> Message("Bu görünümde ödev yok.")
                    }
                }
            }
            groups.forEach { (title, items) ->
                if (title != null) item(key = "h-$title-${items.first().id}") { SectionTitle(title) }
                items(items, key = { it.id }) { item ->
                    HomeworkRow(item, today, { onOpen(item.id) }, { choosing = item.id })
                    HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                }
            }
        }
    }

    if (filtering) {
        FilterSheet(
            model.query, state.list, view == HomeworkView.ALL, shown.size,
            { model.query = it }, { filtering = false },
        )
    }
    if (sorting) {
        SortSheet(
            query, model.customSort,
            { new ->
                model.query = model.query.copy(
                    sort = new.sort, ascending = new.ascending, then = new.then, thenAscending = new.thenAscending,
                )
                model.customSort = true
            },
            { model.customSort = false },
            { sorting = false },
        )
    }
    state.list.firstOrNull { it.id == choosing }?.let { item ->
        StateSheet(item, { new, day -> model.setState(item.id, new, day) }, { choosing = null })
    }
}

@Composable
private fun SearchBar(model: HomeworkViewModel, onFilter: () -> Unit, onSort: () -> Unit) {
    val count = model.query.activeFilters
    OutlinedTextField(
        value = model.query.text,
        onValueChange = { model.query = model.query.copy(text = it) },
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp),
        singleLine = true,
        placeholder = { Text("Ödevlerde ara") },
        leadingIcon = { Icon(painterResource(R.drawable.ic_search), null) },
        trailingIcon = {
            androidx.compose.foundation.layout.Row {
                if (model.query.text.isNotEmpty()) {
                    ActionIcon(R.drawable.ic_close, "Aramayı temizle", { model.query = model.query.copy(text = "") })
                }
                IconButton(onFilter) {
                    BadgedBox(badge = { if (count > 0) Badge { Text("$count") } }) {
                        Icon(painterResource(R.drawable.ic_filter), "Filtrele, $count etkin filtre")
                    }
                }
                ActionIcon(R.drawable.ic_sort, "Sırala", onSort)
            }
        },
    )
}

/** Etkin filtreler; dokununca kalkar. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ActiveFilters(query: HomeworkQuery, view: HomeworkView, onChange: (HomeworkQuery) -> Unit) {
    val clean = HomeworkQuery()
    val chips = buildList {
        if (query.title.isNotBlank()) add("Başlık: ${query.title}" to query.copy(title = ""))
        if (query.body.isNotBlank()) add("Açıklama: ${query.body}" to query.copy(body = ""))
        if (query.file.isNotBlank()) add("Dosya: ${query.file}" to query.copy(file = ""))
        query.courses.forEach { add(it to query.copy(courses = query.courses - it)) }
        query.teachers.forEach { add(it to query.copy(teachers = query.teachers - it)) }
        query.types.forEach { add(it to query.copy(types = query.types - it)) }
        query.states.forEach { add(it.label to query.copy(states = query.states - it)) }
        query.schools.forEach { add(it to query.copy(schools = query.schools - it)) }
        if (query.dueFrom != null || query.dueTo != null) add("Teslim aralığı" to query.copy(dueFrom = null, dueTo = null))
        if (query.givenFrom != null || query.givenTo != null) {
            add("Veriliş aralığı" to query.copy(givenFrom = null, givenTo = null))
        }
        if (view == HomeworkView.ALL && query.scope != clean.scope) add(query.scope.label to query.copy(scope = clean.scope))
        if (query.attachment != clean.attachment) add(query.attachment.label to query.copy(attachment = clean.attachment))
        if (query.removed != clean.removed) add("Kaldırılan: ${query.removed.label}" to query.copy(removed = clean.removed))
    }
    if (chips.isEmpty()) return
    FlowRow(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        chips.forEach { (label, without) ->
            InputChip(
                selected = true,
                onClick = { onChange(without) },
                label = { Text(label) },
                trailingIcon = { Icon(painterResource(R.drawable.ic_close), "Kaldır") },
            )
        }
    }
}

@Composable
private fun HomeworkRow(item: Homework, today: LocalDate, onOpen: () -> Unit, onState: () -> Unit) {
    ListItem(
        headlineContent = { Text(item.title) },
        supportingContent = {
            Column {
                Text("${item.course} · ${daysLeft(item.due, today)}")
                Text("Okul: ${item.school}" + if (item.removed) " · siteden kaldırıldı" else "")
                StateChip(item, onState)
            }
        },
        trailingContent = { Text(item.due.format(DateTimeFormatter.ofPattern("dd.MM"))) },
        modifier = Modifier.clickable(onClickLabel = "Ayrıntıları aç", onClick = onOpen),
    )
}
