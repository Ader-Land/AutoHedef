package com.autohedef.domain

import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.ChronoUnit
import kotlin.math.roundToInt
import kotlin.random.Random

object Planner {
    /** Her ders bu kadar günde en az bir kez çıkar. */
    const val CYCLE_DAYS = 14

    fun pickTime(schedule: DaySchedule, random: Random): LocalTime {
        val from = schedule.start.toSecondOfDay() / 60
        val to = maxOf(from, schedule.end.toSecondOfDay() / 60)
        return LocalTime.ofSecondOfDay(random.nextInt(from, to + 1) * 60L)
    }

    /**
     * Günün sayıları. [lastDone] dersin son girildiği gün; kaydı olmayan ders dün girilmiş sayılır.
     */
    fun values(
        date: LocalDate,
        settings: Settings,
        lastDone: Map<Subject, LocalDate>,
        random: Random,
    ): Map<Subject, Int> {
        val result = Subject.entries.associateWith { settings.config(it).fixed ?: 0 }.toMutableMap()
        val pool = Subject.entries.filter { settings.config(it).let { c -> c.fixed == null && c.weight > 0 } }
        for (subject in pick(date, pool, settings, lastDone, random)) {
            val config = settings.config(subject)
            val low = maxOf(1, config.min)
            result[subject] = random.nextInt(low, maxOf(low, config.max) + 1)
        }
        return result
    }

    private fun pick(
        date: LocalDate,
        pool: List<Subject>,
        settings: Settings,
        lastDone: Map<Subject, LocalDate>,
        random: Random,
    ): List<Subject> {
        if (pool.isEmpty()) return emptyList()
        // Bugün dahil kaç gün kaldı (1 = bugün son gün).
        val daysLeft = pool.associateWith {
            val deadline = (lastDone[it] ?: date.minusDays(1)).plusDays(CYCLE_DAYS.toLong())
            (ChronoUnit.DAYS.between(date, deadline).toInt() + 1).coerceAtLeast(1)
        }
        // Günde en çok 2 ders seçilebildiği için hiçbir son gün kaçmayacak şekilde bugün gereken sayı.
        val needed = (1..CYCLE_DAYS).maxOf { d -> daysLeft.values.count { it <= d } - 2 * (d - 1) }.coerceIn(0, 2)
        val count = minOf(maxOf(random.nextInt(1, 3), needed), pool.size)

        val chosen = pool.shuffled(random).sortedBy { daysLeft.getValue(it) }.take(needed).toMutableList()
        while (chosen.size < count) chosen += weighted(pool - chosen.toSet(), settings, random)
        return chosen
    }

    private fun weighted(candidates: List<Subject>, settings: Settings, random: Random): Subject {
        var ticket = random.nextInt(candidates.sumOf { settings.config(it).weight })
        return candidates.first { ticket -= settings.config(it).weight; ticket < 0 }
    }

    /** Başlangıç ağırlık ve aralıklarını geçmiş kayıtlardan çıkarır. */
    fun subjectsFromHistory(history: List<HistoryDay>): Map<Subject, SubjectConfig> =
        Subject.entries.associateWith { subject ->
            val used = history.mapNotNull { day -> day.values[subject]?.takeIf { it > 0 } }
            when {
                subject == Subject.PARAGRAF -> SubjectConfig(fixed = 20)
                used.isEmpty() -> SubjectConfig()
                else -> SubjectConfig(
                    weight = (1 + 9.0 * used.size / history.size).roundToInt().coerceIn(2, MAX_WEIGHT),
                    min = used.min(),
                    max = used.max(),
                )
            }
        }
}
