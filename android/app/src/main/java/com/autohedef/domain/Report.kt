package com.autohedef.domain

import java.time.LocalDate
import java.time.YearMonth

const val ACCEPTED = "Kabul Edildi"

/** Okulun olumsuz sonuçları. */
val MISSED = setOf("Yapmadı", "Eksik Yaptı", "Kabul Edilmedi")

data class CourseReport(val course: String, val accepted: Int, val notDone: Int, val incomplete: Int, val rejected: Int) {
    val missed: Int get() = notDone + incomplete + rejected
}

data class MonthReport(val month: YearMonth, val accepted: Int, val total: Int)

/** Okulun sonuçlandırdığı ödevlerin özeti; bekleyen ve siteden kaldırılanlar sayılmaz. */
data class Report(val accepted: Int, val total: Int, val courses: List<CourseReport>, val months: List<MonthReport>) {
    companion object {
        fun of(list: List<Homework>, today: LocalDate): Report {
            val settled = list.filter { !it.removed && (it.school == ACCEPTED || it.school in MISSED) }
            val courses = settled.groupBy { it.course }.map { (course, items) ->
                fun count(school: String) = items.count { it.school == school }
                CourseReport(course, count(ACCEPTED), count("Yapmadı"), count("Eksik Yaptı"), count("Kabul Edilmedi"))
            }.sortedWith(compareByDescending<CourseReport> { it.missed }.thenBy { fold(it.course) })
            val current = YearMonth.from(today)
            val months = (3L downTo 0L).map { current.minusMonths(it) }.mapNotNull { month ->
                val items = settled.filter { YearMonth.from(it.due) == month }
                if (items.isEmpty()) null else MonthReport(month, items.count { it.school == ACCEPTED }, items.size)
            }
            return Report(settled.count { it.school == ACCEPTED }, settled.size, courses, months)
        }
    }
}
