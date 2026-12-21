package com.autohedef.ui.homework

import com.autohedef.domain.DueScope
import com.autohedef.domain.Homework
import com.autohedef.domain.HomeworkQuery
import com.autohedef.domain.SortKey
import java.time.LocalDate
import java.time.temporal.ChronoUnit

enum class HomeworkView(val label: String) { UPCOMING("Yaklaşan"), PAST("Geçmiş"), ALL("Tümü") }

fun daysLeft(due: LocalDate, today: LocalDate): String {
    val days = ChronoUnit.DAYS.between(today, due)
    return when {
        days < -1 -> "${-days} gün geçti"
        days == -1L -> "dün"
        days == 0L -> "bugün"
        days == 1L -> "yarın"
        else -> "$days gün kaldı"
    }
}

private fun groupTitle(due: LocalDate, today: LocalDate): String {
    val days = ChronoUnit.DAYS.between(today, due)
    return when {
        days < -7 -> "Daha eski"
        days < 0 -> "Son 7 gün"
        days == 0L -> "Bugün"
        days == 1L -> "Yarın"
        days <= 7 -> "Bu hafta"
        else -> "Sonra"
    }
}

/**
 * Görünüme göre kapsamı ve (kullanıcı sıralama seçmediyse) sırayı belirler.
 */
fun effectiveQuery(query: HomeworkQuery, view: HomeworkView, customSort: Boolean): HomeworkQuery {
    val scoped = when (view) {
        HomeworkView.UPCOMING -> query.copy(scope = DueScope.UPCOMING)
        HomeworkView.PAST -> query.copy(scope = DueScope.PAST)
        HomeworkView.ALL -> query
    }
    if (customSort) return scoped
    return scoped.copy(sort = SortKey.DUE, ascending = view == HomeworkView.UPCOMING)
}

/** Teslim tarihine göre sıralıysa başlıklı gruplar; değilse başlıksız tek grup. */
fun grouped(list: List<Homework>, sort: SortKey, today: LocalDate): List<Pair<String?, List<Homework>>> {
    if (list.isEmpty()) return emptyList()
    if (sort != SortKey.DUE) return listOf(null to list)
    val groups = mutableListOf<Pair<String?, MutableList<Homework>>>()
    for (item in list) {
        val title = groupTitle(item.due, today)
        if (groups.lastOrNull()?.first != title) groups += title to mutableListOf()
        groups.last().second += item
    }
    return groups
}
