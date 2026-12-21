package com.autohedef.domain

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

/** Öğrencinin kendi durumu; siteye gönderilmez. */
enum class HwState(val emoji: String, val label: String) {
    NEW("🆕", "Yeni"),
    SEEN("👀", "Gördüm"),
    PLANNED("🗓️", "Planladım"),
    STARTED("▶️", "Başladım"),
    PAUSED("⏸️", "Ara verdim"),
    STUCK("❓", "Takıldım"),
    FINISHED("✅", "Bitirdim"),
    SUBMITTED("📤", "Teslim ettim"),
    FIX("🔁", "Düzeltmem lazım"),
    DONE("🏁", "Tamamlandı"),
    SKIPPED("🚫", "Yapmayacağım");

    /** Kartta düğme olarak önerilen adımlar; her duruma menüden de geçilebilir. */
    val next: List<HwState>
        get() = when (this) {
            NEW -> listOf(SEEN, PLANNED)
            SEEN -> listOf(PLANNED, STARTED, SKIPPED)
            PLANNED -> listOf(STARTED, SEEN)
            STARTED -> listOf(PAUSED, STUCK, FINISHED)
            PAUSED, STUCK, FIX -> listOf(STARTED, PLANNED)
            FINISHED -> listOf(SUBMITTED, STARTED)
            SUBMITTED -> listOf(DONE, FIX)
            DONE, SKIPPED -> emptyList()
        }

    val closed: Boolean get() = this == SUBMITTED || this == DONE || this == SKIPPED
}

data class HwDetail(
    val type: String,
    val given: String,
    val body: String,
    val attachments: List<String>,
)

/** Sitedeki listede bir satır. */
data class SiteHomework(
    val title: String,
    val course: String,
    val teacher: String,
    val due: LocalDate,
    val school: String,
) {
    val key: String get() = "$title|$course|$teacher"
}

data class Homework(
    val id: String,
    val title: String,
    val course: String,
    val teacher: String,
    val due: LocalDate,
    val school: String,
    val state: HwState = HwState.NEW,
    val planned: LocalDate? = null,
    val removed: Boolean = false,
    val detail: HwDetail? = null,
    val reminded: Set<String> = emptySet(),
) {
    val key: String get() = "$title|$course|$teacher"
    fun matches(site: SiteHomework) = key == site.key && due == site.due
}

sealed interface HwChange {
    val homework: Homework

    data class Added(override val homework: Homework) : HwChange
    data class DueChanged(override val homework: Homework, val old: LocalDate) : HwChange
    data class SchoolChanged(override val homework: Homework) : HwChange
}

data class Merge(val list: List<Homework>, val changes: List<HwChange>)

data class Reminder(val homework: Homework, val tag: String, val text: String)

object Tracker {
    /** Okul sonucu kesinleşince kendi durumu da güncellenir. */
    private fun fromSchool(school: String, current: HwState): HwState = when (school) {
        "Kabul Edildi" -> HwState.DONE
        "Eksik Yaptı", "Kabul Edilmedi" -> HwState.FIX
        else -> current
    }

    /**
     * Sitede sabit ödev numarası yok: önce başlık, ders, öğretmen ve tarih aynı olanlar eşleşir,
     * kalanlarda yalnızca tarihi değişmiş olanlar.
     */
    fun merge(old: List<Homework>, site: List<SiteHomework>): Merge {
        val left = old.toMutableList()
        val matched = arrayOfNulls<Homework>(site.size)
        site.forEachIndexed { i, s ->
            left.firstOrNull { it.matches(s) }?.let { matched[i] = it; left.remove(it) }
        }
        site.forEachIndexed { i, s ->
            if (matched[i] != null) return@forEachIndexed
            left.firstOrNull { it.key == s.key && !it.removed }?.let { matched[i] = it; left.remove(it) }
        }

        val changes = mutableListOf<HwChange>()
        val used = old.map { it.id }.toMutableSet()
        val current = site.mapIndexed { i, s ->
            val previous = matched[i]
            if (previous == null) {
                var n = 0
                while (!used.add("${s.key}|${s.due}|$n")) n++
                Homework(
                    "${s.key}|${s.due}|$n", s.title, s.course, s.teacher, s.due, s.school,
                    state = fromSchool(s.school, HwState.NEW),
                ).also { changes += HwChange.Added(it) }
            } else {
                var item = previous.copy(due = s.due, school = s.school, removed = false)
                if (previous.due != s.due) {
                    item = item.copy(reminded = emptySet(), detail = null)
                    changes += HwChange.DueChanged(item, previous.due)
                }
                if (previous.school != s.school) {
                    item = item.copy(state = fromSchool(s.school, item.state))
                    // "Görüldü" kendi açışımızdan da gelir; bildirmeye değmez.
                    if (s.school != "Görüldü") changes += HwChange.SchoolChanged(item)
                }
                item
            }
        }
        return Merge(current + left.map { it.copy(removed = true) }, changes)
    }

    fun upcoming(item: Homework, today: LocalDate): Boolean = !item.due.isBefore(today)

    fun reminders(list: List<Homework>, today: LocalDate): List<Reminder> = list.mapNotNull { item ->
        if (item.removed || item.state.closed) return@mapNotNull null
        val days = ChronoUnit.DAYS.between(today, item.due).toInt()
        val reminder = when {
            days in 0..2 -> {
                val left = when (days) {
                    0 -> "Bugün teslim"
                    1 -> "Yarın teslim"
                    else -> "Teslime 2 gün"
                }
                val extra = if (item.state == HwState.FINISHED) ", teslim etmeyi unutma" else ""
                Reminder(item, "due:$days:${item.due}", "$left$extra")
            }
            item.state == HwState.PLANNED && item.planned == today ->
                Reminder(item, "plan:$today", "Bugün yapmayı planlamıştın")
            else -> null
        }
        reminder?.takeIf { it.tag !in item.reminded }
    }

    /** Sıradaki kontrole kaç dakika kaldığı. */
    fun delayMinutes(now: LocalDateTime, interval: Int, nightSlow: Boolean, failures: Int): Int = when {
        failures >= 2 -> 15
        nightSlow && isNight(now) -> 30
        failures == 1 -> 5
        else -> interval
    }

    fun isNight(now: LocalDateTime): Boolean = now.hour < 7
}
