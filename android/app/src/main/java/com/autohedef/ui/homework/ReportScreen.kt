package com.autohedef.ui.homework

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.autohedef.R
import com.autohedef.domain.CourseReport
import com.autohedef.domain.Report
import com.autohedef.domain.SITE_ZONE
import com.autohedef.domain.courseName
import com.autohedef.ui.components.Message
import com.autohedef.ui.components.ScreenScaffold
import com.autohedef.ui.components.ScrollColumn
import com.autohedef.ui.components.SectionTitle
import com.autohedef.ui.theme.tabular
import com.autohedef.ui.tomorrow.monthName
import java.time.LocalDate

@Composable
fun ReportScreen(model: HomeworkViewModel, onCourse: (String) -> Unit, onBack: () -> Unit) {
    val state by model.state.collectAsStateWithLifecycle()
    val today = LocalDate.now(SITE_ZONE)
    val report = remember(state.list, today) { Report.of(state.list, today) }

    ScreenScaffold("Ödev karnesi", onBack) { modifier ->
        if (report.total == 0) {
            Message(if (state.loaded) "Okul henüz hiçbir ödevini sonuçlandırmadı." else "Yükleniyor…", modifier)
            return@ScreenScaffold
        }
        ScrollColumn(modifier) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    "Sonuçlanan ${report.total} ödevden ${report.accepted} tanesi kabul edildi.",
                    Modifier.semantics { heading() },
                    style = MaterialTheme.typography.headlineSmall,
                )
                Bar(report.accepted.toFloat() / report.total, MaterialTheme.colorScheme.primary)
            }

            val (missed, clean) = report.courses.partition { it.missed > 0 }
            if (missed.isNotEmpty()) {
                SectionTitle("Aksayan dersler")
                val most = missed.first().missed
                missed.forEach { CourseRow(it, most) { onCourse(it.course) } }
            }
            if (clean.isNotEmpty()) {
                SectionTitle("Aksamayan dersler")
                Text(clean.joinToString(", ") { courseName(it.course) }, Modifier.padding(horizontal = 16.dp))
            }

            if (report.months.isNotEmpty()) {
                SectionTitle("Aylara göre kabul edilen")
                report.months.forEach { month ->
                    Column(
                        Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row {
                            Text(monthName(month.month), Modifier.weight(1f))
                            Text("${month.accepted} / ${month.total}", style = MaterialTheme.typography.bodyLarge.tabular())
                        }
                        Bar(month.accepted.toFloat() / month.total, MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
    }
}

private fun details(report: CourseReport): String = listOfNotNull(
    "${report.notDone} yapılmadı".takeIf { report.notDone > 0 },
    "${report.incomplete} eksik".takeIf { report.incomplete > 0 },
    "${report.rejected} kabul edilmedi".takeIf { report.rejected > 0 },
    "${report.accepted} kabul edildi".takeIf { report.accepted > 0 },
).joinToString(" · ")

/** Çubuk uzunluğu en çok aksayan derse göredir; sayı zaten yazılıdır. */
@Composable
private fun CourseRow(report: CourseReport, most: Int, onOpen: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClickLabel = "Aksayan ödevleri aç", onClick = onOpen)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(courseName(report.course), style = MaterialTheme.typography.titleMedium)
            Text(
                details(report),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Bar(report.missed.toFloat() / most, MaterialTheme.colorScheme.error, track = Color.Transparent)
        }
        Icon(painterResource(R.drawable.ic_chevron), null)
    }
}

/** Yanındaki sayının görsel karşılığı; ekran okuyucu sayıyı okur. */
@Composable
private fun Bar(fraction: Float, color: Color, track: Color = MaterialTheme.colorScheme.surfaceContainerHighest) {
    val shape = RoundedCornerShape(4.dp)
    Box(Modifier.fillMaxWidth().height(8.dp).background(track, shape)) {
        if (fraction > 0) Box(Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).fillMaxHeight().background(color, shape))
    }
}
