package com.autohedef.domain

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

data class EveningSummary(val title: String, val text: String)

private val CLOCK = DateTimeFormatter.ofPattern("HH:mm")

/** Akşam bildirimi. Yarın ders yoksa ve hatırlatılacak ödev de yoksa null. */
fun eveningSummary(today: LocalDate, next: SchoolDay?, reminders: List<Reminder>): EveningSummary? {
    val tomorrow = next?.takeIf { it.date == today.plusDays(1) && it.blocks.isNotEmpty() }
    if (tomorrow == null && reminders.isEmpty()) return null
    val lines = buildList {
        if (tomorrow != null) {
            add(tomorrow.blocks.map { courseName(it.course) }.distinct().joinToString(", "))
            if (tomorrow.dishes.isNotEmpty()) add("Yemek: " + tomorrow.dishes.joinToString(", ", transform = ::dishName))
        }
        reminders.forEach { add("${it.text}: ${courseName(it.homework.course)}, ${it.homework.title}") }
    }
    val title = if (tomorrow == null) {
        "Ödev hatırlatma"
    } else {
        val day = tomorrow.date.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.forLanguageTag("tr"))
        "Yarın $day, ${tomorrow.blocks.first().start.format(CLOCK)}–${tomorrow.blocks.last().end.format(CLOCK)}"
    }
    return EveningSummary(title, lines.joinToString("\n"))
}
