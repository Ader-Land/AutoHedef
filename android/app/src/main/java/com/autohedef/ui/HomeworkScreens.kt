package com.autohedef.ui

import android.app.DatePickerDialog
import android.content.Context
import android.content.SharedPreferences
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.autohedef.data.HomeworkStore
import com.autohedef.domain.Homework
import com.autohedef.domain.HwState
import com.autohedef.domain.SITE_ZONE
import com.autohedef.domain.Tracker
import com.autohedef.schedule.HomeworkService
import com.autohedef.schedule.HomeworkSync
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

private val DAY = DateTimeFormatter.ofPattern("dd.MM.yyyy")
private val CLOCK = DateTimeFormatter.ofPattern("HH:mm")

@Composable
fun HomeworkSection() {
    val context = LocalContext.current.applicationContext
    val store = remember { HomeworkStore(context) }
    // Servis arka planda yazdıkça ekran yenilensin.
    var version by remember { mutableIntStateOf(0) }
    DisposableEffect(store) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> version++ }
        store.prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { store.prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    val signedIn = remember(version) { store.account != null }
    if (signedIn) HomeworkList(store, version) else OkulSisLogin(store, version)
}

@Composable
private fun OkulSisLogin(store: HomeworkStore, version: Int) {
    val context = LocalContext.current.applicationContext
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Ödev takibi", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
        Text("OkulSis bilgilerin ayrıca gerekiyor. Yalnızca bu telefonda, şifrelenerek saklanır. Siteye hiçbir cevap gönderilmez.")
        OutlinedTextField(
            username, { username = it }, Modifier.fillMaxWidth(),
            label = { Text("OkulSis kullanıcı adı") }, singleLine = true,
        )
        OutlinedTextField(
            password, { password = it }, Modifier.fillMaxWidth(),
            label = { Text("OkulSis şifresi") }, singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        )
        if (error.isNotEmpty()) Text(error, color = MaterialTheme.colorScheme.error)
        Button(
            enabled = !busy && username.isNotBlank() && password.isNotEmpty(),
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                busy = true
                error = ""
                scope.launch {
                    try {
                        withContext(Dispatchers.IO) { HomeworkSync.signIn(context, username.trim(), password) }
                        HomeworkService.apply(context)
                    } catch (e: Exception) {
                        error = e.message ?: "Bağlantı kurulamadı."
                    }
                    busy = false
                }
            },
        ) { Text(if (busy) "Giriş yapılıyor…" else "Giriş yap") }
    }
}

@Composable
private fun HomeworkList(store: HomeworkStore, version: Int) {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    var past by rememberSaveable { mutableIntStateOf(0) }
    var stateFilter by rememberSaveable { mutableStateOf<String?>(null) }
    var courseFilter by rememberSaveable { mutableStateOf<String?>(null) }
    var settings by rememberSaveable { mutableStateOf(false) }
    var refreshing by remember { mutableStateOf(false) }

    val today = LocalDate.now(SITE_ZONE)
    val all = remember(version) { store.list }
    val everything = past == 2
    val shown = if (everything) AllHomeworkFilters.query.apply(all, today) else all
        .filter { Tracker.upcoming(it, today) == (past == 0) }
        .filter { stateFilter == null || it.state.name == stateFilter }
        .filter { courseFilter == null || it.course == courseFilter }
        .let { list -> if (past == 0) list.sortedBy { it.due } else list.sortedByDescending { it.due } }

    Column(Modifier.fillMaxSize()) {
        PrimaryTabRow(selectedTabIndex = past) {
            listOf("Geçmeyenler", "Geçenler", "Tümü").forEachIndexed { i, title ->
                Tab(selected = past == i, onClick = { past = i }, text = { Text(title, maxLines = 1) })
            }
        }
        LazyColumn(
            Modifier.fillMaxSize().padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                val last = store.lastCheck.takeIf { it > 0 }
                    ?.let { Instant.ofEpochMilli(it).atZone(SITE_ZONE).format(CLOCK) } ?: "henüz yok"
                Row(
                    Modifier.fillMaxWidth().padding(top = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(if (store.tracking) "Son kontrol: $last" else "Takip kapalı · $last")
                    Row {
                        TextButton(
                            enabled = !refreshing,
                            onClick = {
                                refreshing = true
                                scope.launch {
                                    withContext(Dispatchers.IO) { HomeworkSync.sync(context) }
                                    refreshing = false
                                }
                            },
                        ) { Text(if (refreshing) "…" else "Yenile") }
                        TextButton({ settings = !settings }) { Text("Ayarlar") }
                    }
                }
                if (store.error.isNotEmpty()) Text(store.error, color = MaterialTheme.colorScheme.error)
                if (settings) HomeworkSettings(store, version)
                if (everything) {
                    AllHomeworkControls(all, today)
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Picker(
                            stateFilter?.let { HwState.valueOf(it).label } ?: "Tüm durumlar",
                            listOf<Pair<String?, String>>(null to "Tüm durumlar") +
                                HwState.entries.map { it.name to "${it.emoji} ${it.label}" },
                        ) { stateFilter = it }
                        Picker(
                            courseFilter ?: "Tüm dersler",
                            listOf<Pair<String?, String>>(null to "Tüm dersler") +
                                all.map { it.course }.distinct().sorted().map { it to it },
                        ) { courseFilter = it }
                    }
                    Text("${shown.size} ödev")
                }
            }
            items(shown, key = { it.id }) { HomeworkCard(store, it, today) }
        }
    }
}

@Composable
fun <T> Picker(current: String, options: List<Pair<T, String>>, onPick: (T) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        OutlinedButton({ open = true }) { Text("$current ▾", maxLines = 1) }
        DropdownMenu(open, { open = false }) {
            options.forEach { (value, label) ->
                DropdownMenuItem(text = { Text(label) }, onClick = { open = false; onPick(value) })
            }
        }
    }
}

@Composable
private fun HomeworkSettings(store: HomeworkStore, version: Int) {
    val context = LocalContext.current.applicationContext
    val tracking = remember(version) { store.tracking }
    val scope = rememberCoroutineScope()
    Section("Takip ayarları") {
        Toggle("Ödev takibi", tracking) { store.tracking = it; HomeworkService.apply(context) }
        Text("Açıkken ekranda sabit bir bildirim durur ve pil daha çok harcanır.")
        Picker("${store.interval} dakikada bir", listOf(1 to "1 dakikada bir", 2 to "2 dakikada bir")) {
            store.interval = it
            HomeworkService.apply(context)
        }
        Toggle("Gece 00–07 arası 30 dakikada bir", store.nightSlow) { store.nightSlow = it; HomeworkService.apply(context) }
        Picker("Hatırlatma saati: ${store.reminderHour}.00", (7..22).map { it to "$it.00" }) { store.reminderHour = it }
        OutlinedButton({
            store.tracking = false
            HomeworkService.apply(context)
            // Süren bir kontrol varsa bitmesini bekler; arayüzü kilitlemesin.
            scope.launch(Dispatchers.IO) { HomeworkSync.signOut(context) }
        }) { Text("OkulSis hesabından çık (durumlar silinir)") }
    }
}

@Composable
private fun Toggle(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, Modifier.weight(1f))
        Switch(checked, onChange)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HomeworkCard(store: HomeworkStore, item: Homework, today: LocalDate) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var expanded by rememberSaveable(item.id) { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }

    fun load() {
        if (loading) return
        loading = true
        error = ""
        scope.launch {
            try {
                withContext(Dispatchers.IO) { HomeworkSync.loadDetail(context.applicationContext, item.id) }
            } catch (e: Exception) {
                error = e.message ?: "Detay alınamadı."
            }
            loading = false
        }
    }

    fun setState(state: HwState) {
        if (state == HwState.PLANNED) {
            pickDate(context, item.planned ?: today) { date ->
                store.edit(item.id) { it.copy(state = state, planned = date) }
            }
        } else {
            store.edit(item.id) { it.copy(state = state) }
        }
    }

    // Açıklamayı ilk görüşte "Yeni" olmaktan çıkar.
    LaunchedEffect(expanded, item.detail != null) {
        if (expanded && item.detail != null && item.state == HwState.NEW) store.edit(item.id) { it.copy(state = HwState.SEEN) }
    }

    Card(
        onClick = {
            expanded = !expanded
            if (expanded && item.detail == null && !item.removed) load()
        },
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(item.title, style = MaterialTheme.typography.titleMedium)
            Text("${item.course} · ${item.teacher}", style = MaterialTheme.typography.bodySmall)
            val days = ChronoUnit.DAYS.between(today, item.due)
            val left = when {
                days < 0 -> "${-days} gün geçti"
                days == 0L -> "bugün"
                days == 1L -> "yarın"
                else -> "$days gün kaldı"
            }
            Text("Teslim: ${item.due.format(DAY)} · $left")
            Text(
                "Okul: ${item.school}" + if (item.removed) " · siteden kaldırıldı" else "",
                style = MaterialTheme.typography.bodySmall,
            )
            val planned = item.planned?.takeIf { item.state == HwState.PLANNED }
            Picker(
                "${item.state.emoji} ${item.state.label}" + (planned?.let { " · ${it.format(DAY)}" } ?: ""),
                HwState.entries.map { it to "${it.emoji} ${it.label}" },
                ::setState,
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item.state.next.forEach { next ->
                    TextButton({ setState(next) }) { Text("${next.emoji} ${next.label}") }
                }
            }
            if (expanded) {
                val detail = item.detail
                when {
                    loading -> Text("Detay alınıyor…")
                    detail != null -> {
                        if (detail.type.isNotEmpty()) Text("Ödev tipi: ${detail.type}")
                        if (detail.given.isNotEmpty()) Text("Veriliş: ${detail.given}")
                        Text(detail.body.ifEmpty { "Açıklama yok." })
                        if (detail.attachments.isNotEmpty()) {
                            Text("Ekli dosyalar (OkulSis'ten indir): ${detail.attachments.joinToString()}")
                        }
                    }
                    error.isNotEmpty() -> {
                        Text(error, color = MaterialTheme.colorScheme.error)
                        TextButton(::load) { Text("Tekrar dene") }
                    }
                }
            }
        }
    }
}

fun pickDate(context: Context, initial: LocalDate, onPick: (LocalDate) -> Unit) {
    DatePickerDialog(
        context,
        { _, year, month, day -> onPick(LocalDate.of(year, month + 1, day)) },
        initial.year, initial.monthValue - 1, initial.dayOfMonth,
    ).show()
}
