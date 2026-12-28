package com.autohedef.ui.tomorrow

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.autohedef.R
import com.autohedef.domain.Block
import com.autohedef.domain.Homework
import com.autohedef.domain.SITE_ZONE
import com.autohedef.domain.SchoolDay
import com.autohedef.domain.Tracker
import com.autohedef.domain.courseName
import com.autohedef.domain.dishName
import com.autohedef.domain.mainDish
import com.autohedef.domain.teacherName
import com.autohedef.ui.components.ActionIcon
import com.autohedef.ui.components.ErrorBanner
import com.autohedef.ui.components.Message
import com.autohedef.ui.components.ScreenScaffold
import com.autohedef.ui.components.ScrollColumn
import com.autohedef.ui.components.SectionTitle
import com.autohedef.ui.components.UpdateCard
import com.autohedef.ui.homework.HomeworkState
import com.autohedef.ui.theme.tabular
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

private val TR = Locale.forLanguageTag("tr")
private val CLOCK = DateTimeFormatter.ofPattern("HH:mm")
private val LONG_DAY = DateTimeFormatter.ofPattern("d MMMM EEEE", TR)
private val STAMP = DateTimeFormatter.ofPattern("d MMMM HH:mm", TR)

/** Saatler ve öğle kartı aynı sütunda hizalanır. */
private val TIME_WIDTH = 60.dp

fun monthName(month: YearMonth): String = month.month.getDisplayName(TextStyle.FULL_STANDALONE, TR)

@Composable
fun TomorrowScreen(
    model: TomorrowViewModel,
    homework: HomeworkState,
    refreshing: Boolean,
    onRefresh: () -> Unit,
    onHomework: (String) -> Unit,
    onCourse: (String) -> Unit,
    onAddMenu: () -> Unit,
) {
    val state by model.state.collectAsStateWithLifecycle()
    var today by remember { mutableStateOf(LocalDate.now(SITE_ZONE)) }
    // Ekran gece açık kalırsa gün yenilensin.
    LifecycleResumeEffect(Unit) {
        today = LocalDate.now(SITE_ZONE)
        onPauseOrDispose {}
    }
    val next = remember(state, today) { state.calendar.next(today)?.date }

    ScreenScaffold(
        "Yarın",
        actions = {
            ActionIcon(R.drawable.ic_restaurant, "Yemek listesi ekle", onAddMenu)
            ActionIcon(R.drawable.ic_refresh, "Yenile", onRefresh, enabled = !refreshing)
        },
    ) { modifier ->
        if (!state.loaded || !homework.loaded) {
            Message("Yükleniyor…", modifier)
            return@ScreenScaffold
        }
        ScrollColumn(modifier) {
            UpdateCard()
            if (homework.error.isNotEmpty()) ErrorBanner(homework.error, action = "Tekrar dene", onAction = onRefresh)
            if (state.timetable.isEmpty()) {
                if (state.error.isNotEmpty() && homework.error.isEmpty()) ErrorBanner(state.error)
                Message(
                    if (refreshing) "Ders programı alınıyor…" else "Ders programı henüz alınmadı.",
                    action = "Programı al".takeIf { !refreshing }, onAction = onRefresh,
                )
                return@ScrollColumn
            }
            val date = model.picked?.takeIf { it >= today } ?: next ?: today.plusDays(1)
            val day = remember(state, date) { state.calendar.day(date) }

            DayStrip(state, today, date) { model.picked = it }
            Headline(day)
            val open = homework.list.filter { !it.removed && !it.state.closed }
            Due(open.filter { it.due == date }, onHomework)
            Timeline(
                day, state,
                homeworkOf = { course -> open.filter { it.course == course && Tracker.upcoming(it, today) } },
                onHomework, onCourse, onAddMenu,
            )
            Footer(state, day, model::mark)
        }
    }
}

@Composable
private fun DayStrip(state: TomorrowState, today: LocalDate, selectedDay: LocalDate, onPick: (LocalDate) -> Unit) {
    val days = remember(state.timetable, today) {
        (0L..13L).map { today.plusDays(it) }.filter { !state.timetable[it.dayOfWeek].isNullOrEmpty() }
    }
    val list = rememberLazyListState()
    LaunchedEffect(days) {
        val index = days.indexOf(selectedDay)
        if (index > 3) list.scrollToItem(index)
    }
    LazyRow(
        Modifier.fillMaxWidth(),
        state = list,
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        items(days, key = { it.toEpochDay() }) { date ->
            val chosen = date == selectedDay
            val off = state.calendar.day(date).holiday != null
            Surface(
                onClick = { onPick(date) },
                shape = MaterialTheme.shapes.large,
                color = if (chosen) MaterialTheme.colorScheme.primary else Color.Transparent,
                contentColor = when {
                    chosen -> MaterialTheme.colorScheme.onPrimary
                    off -> MaterialTheme.colorScheme.onSurfaceVariant
                    else -> MaterialTheme.colorScheme.onSurface
                },
                modifier = Modifier.clearAndSetSemantics {
                    contentDescription = date.format(LONG_DAY) + if (off) ", ders yok" else ""
                    role = Role.Tab
                    selected = chosen
                    onClick { onPick(date); true }
                },
            ) {
                Column(
                    Modifier.widthIn(min = 52.dp).heightIn(min = 60.dp).padding(horizontal = 8.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(date.dayOfWeek.getDisplayName(TextStyle.SHORT, TR), style = MaterialTheme.typography.labelMedium)
                    Text("${date.dayOfMonth}", style = MaterialTheme.typography.titleMedium.tabular())
                    if (off) Text("Tatil", style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

@Composable
private fun Headline(day: SchoolDay) {
    Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 4.dp)) {
        Text(
            day.date.format(LONG_DAY),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        val text = when {
            day.blocks.isNotEmpty() -> "${day.blocks.first().start.format(CLOCK)} – ${day.blocks.last().end.format(CLOCK)}"
            else -> day.holiday ?: "Ders yok"
        }
        Text(text, Modifier.semantics { heading() }, style = MaterialTheme.typography.displaySmall.tabular())
    }
}

@Composable
private fun Due(items: List<Homework>, onOpen: (String) -> Unit) {
    if (items.isEmpty()) {
        Text(
            "Bu güne teslim edilecek ödev yok.",
            Modifier.padding(horizontal = 16.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        return
    }
    SectionTitle(if (items.size == 1) "Teslim edilecek ödev" else "Teslim edilecek ${items.size} ödev")
    items.forEach { item ->
        ListItem(
            headlineContent = { Text(item.title) },
            supportingContent = { Text("${courseName(item.course)} · ${item.state.label}") },
            trailingContent = { Icon(painterResource(R.drawable.ic_chevron), null) },
            modifier = Modifier.clickable(onClickLabel = "Ayrıntıları aç") { onOpen(item.id) },
        )
    }
}

@Composable
private fun Timeline(
    day: SchoolDay,
    state: TomorrowState,
    homeworkOf: (String) -> List<Homework>,
    onHomework: (String) -> Unit,
    onCourse: (String) -> Unit,
    onAddMenu: () -> Unit,
) {
    if (day.blocks.isEmpty()) return
    SectionTitle("Dersler")
    day.blocks.forEachIndexed { i, block ->
        val items = homeworkOf(block.course)
        LessonRow(block, items.size) { if (items.size == 1) onHomework(items.single().id) else onCourse(block.course) }
        if (day.lunch?.after == i) LunchCard(day, day.lunch.start, state, onAddMenu)
    }
    // Öğle arası bulunamayan günde de yemek görünsün.
    if (day.lunch == null && day.dishes.isNotEmpty()) LunchCard(day, null, state, onAddMenu)
}

@Composable
private fun LessonRow(block: Block, homework: Int, onOpen: () -> Unit) {
    val click = if (homework > 0) Modifier.clickable(onClickLabel = "Ödevleri aç", onClick = onOpen) else Modifier
    Row(
        click.fillMaxWidth().semantics(mergeDescendants = true) {}.padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            block.start.format(CLOCK),
            Modifier.widthIn(min = TIME_WIDTH),
            style = MaterialTheme.typography.titleMedium.tabular(),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Column(Modifier.weight(1f)) {
            Text(courseName(block.course), style = MaterialTheme.typography.titleMedium)
            val details = listOfNotNull(
                "${block.count} ders".takeIf { block.count > 1 },
                block.teachers.joinToString(", ", transform = ::teacherName).ifEmpty { null },
            )
            if (details.isNotEmpty()) {
                Text(
                    details.joinToString(" · "),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (homework > 0) {
            Text(
                "$homework ödev",
                Modifier.padding(start = 8.dp),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.End,
            )
        }
    }
}

/** Ekranın tek renkli yüzeyi: günün içinde, öğle arasında durur. */
@Composable
private fun LunchCard(day: SchoolDay, time: LocalTime?, state: TomorrowState, onAddMenu: () -> Unit) {
    val month = YearMonth.from(day.date)
    val hasMonth = state.menu.days.keys.any { YearMonth.from(it) == month }
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
    ) {
        Row(Modifier.semantics(mergeDescendants = hasMonth) {}.padding(horizontal = 8.dp, vertical = 14.dp)) {
            Text(
                time?.format(CLOCK).orEmpty(),
                Modifier.widthIn(min = TIME_WIDTH),
                style = MaterialTheme.typography.titleMedium.tabular(),
            )
            Column(Modifier.weight(1f)) {
                Text("Öğle yemeği", style = MaterialTheme.typography.labelLarge)
                val main = mainDish(day.dishes)
                when {
                    main != null -> {
                        Text(dishName(main), style = MaterialTheme.typography.titleLarge)
                        val rest = day.dishes - main
                        if (rest.isNotEmpty()) {
                            Text(rest.joinToString(", ", transform = ::dishName), style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    hasMonth -> Text("Bu gün için menüde yemek yazmıyor.", style = MaterialTheme.typography.bodyMedium)
                    else -> {
                        Text("${monthName(month)} menüsü henüz eklenmedi.", style = MaterialTheme.typography.bodyMedium)
                        TextButton(onAddMenu, contentPadding = PaddingValues(vertical = 8.dp)) { Text("Menüyü ekle") }
                    }
                }
            }
            Icon(painterResource(R.drawable.ic_restaurant), null, Modifier.padding(start = 8.dp))
        }
    }
}

@Composable
private fun Footer(state: TomorrowState, day: SchoolDay, onMark: (LocalDate, Boolean) -> Unit) {
    val open = day.holiday == null
    TextButton({ onMark(day.date, !open) }, Modifier.padding(horizontal = 4.dp, vertical = 8.dp)) {
        Text(if (open) "Bu gün ders yok" else "Bu gün ders var")
    }
    if (state.fetchedAt > 0) {
        Text(
            "Program ${Instant.ofEpochMilli(state.fetchedAt).atZone(SITE_ZONE).format(STAMP)} tarihinde alındı.",
            Modifier.padding(horizontal = 16.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
