package com.autohedef.ui.today

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.autohedef.R
import com.autohedef.data.CheckState
import com.autohedef.domain.Homework
import com.autohedef.domain.Subject
import com.autohedef.ui.components.ErrorBanner
import com.autohedef.ui.components.Group
import com.autohedef.ui.components.Message
import com.autohedef.ui.components.ScreenScaffold
import com.autohedef.ui.components.ScrollColumn
import com.autohedef.ui.components.SectionTitle
import com.autohedef.ui.components.SwitchRow
import com.autohedef.ui.components.UpdateCard
import com.autohedef.ui.components.clearListItemColors
import com.autohedef.ui.homework.daysLeft
import com.autohedef.ui.theme.tabular
import java.time.format.DateTimeFormatter
import java.util.Locale

private val CLOCK = DateTimeFormatter.ofPattern("HH:mm")
private val LONG_DAY = DateTimeFormatter.ofPattern("d MMMM EEEE", Locale.forLanguageTag("tr"))

@Composable
fun TodayScreen(
    model: TodayViewModel,
    upcoming: List<Homework>,
    permissionMissing: Boolean,
    onPermissions: () -> Unit,
    onHomework: (String) -> Unit,
) {
    val state by model.state.collectAsStateWithLifecycle()
    var editing by rememberSaveable { mutableStateOf(false) }
    // Arka plandaki giriş ya da bildirimden onay, ekrana dönünce görünsün.
    LifecycleResumeEffect(model) {
        model.reload()
        onPauseOrDispose {}
    }
    val plan = state.plan

    ScreenScaffold("Bugün") { modifier ->
        ScrollColumn(modifier) {
            UpdateCard()
            Group {
                SwitchRow(
                    "Otomatik giriş",
                    state.enabled,
                    model::setEnabled,
                    if (state.enabled) "Açık" else "Kapalıyken giriş de bildirim de olmaz.",
                )
            }
            if (permissionMissing) {
                Message("Bazı izinler eksik; giriş gecikebilir.", action = "İzinleri aç", onAction = onPermissions)
            }

            if (state.enabled && plan != null) {
                SectionTitle(if (plan.date == state.today) "Bu akşam" else "Sıradaki giriş")
                val check = state.check
                if (check?.state == CheckState.PROBLEM) ErrorBanner(check.text)
                Group {
                    ListItem(
                        headlineContent = {
                            Text(plan.time.format(CLOCK), style = MaterialTheme.typography.displaySmall.tabular())
                        },
                        supportingContent = {
                            val status = when (check?.state) {
                                CheckState.READY -> "\nSite ${check.time.format(CLOCK)} denetiminde girişe hazırdı."
                                CheckState.RETRYING -> "\nSiteye ulaşılamadı, yeniden denenecek."
                                else -> ""
                            }
                            Text("${plan.date.format(LONG_DAY)} · siteye giriş saati$status")
                        },
                        colors = clearListItemColors(),
                    )
                    Subject.entries.filter { (plan.values[it] ?: 0) > 0 }.forEach { subject ->
                        ListItem(
                            headlineContent = { Text(subject.label) },
                            trailingContent = {
                                Text("${plan.values[subject]}", style = MaterialTheme.typography.titleLarge.tabular())
                            },
                            colors = clearListItemColors(),
                            modifier = Modifier.clickable(onClickLabel = "Düzenle") { editing = true },
                        )
                    }
                    if (plan.approved) {
                        Row(
                            Modifier.fillMaxWidth().padding(16.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(painterResource(R.drawable.ic_check_circle), null, tint = MaterialTheme.colorScheme.primary)
                            Text("Onaylandı", Modifier.weight(1f))
                            OutlinedButton({ editing = true }) { Text("Düzenle") }
                        }
                    } else {
                        Text(
                            "Onay vermezsen bu sayılar girilir.",
                            Modifier.padding(horizontal = 16.dp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(
                            Modifier.fillMaxWidth().padding(16.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedButton({ editing = true }, Modifier.weight(1f)) { Text("Düzenle") }
                            Button({ model.approve(plan.date, plan.values) }, Modifier.weight(1f)) { Text("Onayla") }
                        }
                    }
                }
            }

            if (state.message.isNotEmpty()) {
                SectionTitle("Son durum")
                Text(state.message, Modifier.padding(horizontal = 16.dp))
            }

            if (upcoming.isNotEmpty()) {
                SectionTitle("Yaklaşan ödevler")
                Group {
                    upcoming.forEach { item ->
                        ListItem(
                            headlineContent = { Text(item.title) },
                            supportingContent = { Text("${item.course} · ${daysLeft(item.due, state.today)}") },
                            trailingContent = { Icon(painterResource(R.drawable.ic_chevron), null) },
                            colors = clearListItemColors(),
                            modifier = Modifier.clickable { onHomework(item.id) },
                        )
                    }
                }
            }
        }
    }

    if (editing && plan != null) {
        PlanSheet(plan, { model.approve(plan.date, it) }, { editing = false })
    }
}
