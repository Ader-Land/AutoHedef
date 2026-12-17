package com.autohedef

import com.autohedef.domain.DaySchedule
import com.autohedef.domain.HistoryDay
import com.autohedef.domain.Planner
import com.autohedef.domain.Settings
import com.autohedef.domain.Subject
import com.autohedef.domain.SubjectConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import kotlin.random.Random

class PlannerTest {
    private val start = LocalDate.of(2026, 12, 18)

    private fun simulate(settings: Settings, seed: Int, days: Int): List<Map<Subject, Int>> {
        val random = Random(seed)
        val lastDone = Subject.entries.associateWith { start.minusDays(1) }.toMutableMap()
        return (0 until days).map { i ->
            val date = start.plusDays(i.toLong())
            Planner.values(date, settings, lastDone, random).also { values ->
                values.filterValues { it > 0 }.keys.forEach { lastDone[it] = date }
            }
        }
    }

    @Test
    fun everySubjectAppearsInEveryTwoWeekWindow() {
        // Çok dengesiz ağırlıklar: düşük ağırlıklı dersler yine de çıkmalı.
        val settings = Settings().let { s ->
            s.copy(subjects = s.subjects.mapValues { (subject, c) ->
                if (subject == Subject.AYT_FIZIK || subject == Subject.AYT_KIMYA) c.copy(weight = 10) else c
            })
        }
        repeat(50) { seed ->
            val days = simulate(settings, seed, 200)
            for (window in days.windowed(Planner.CYCLE_DAYS)) {
                for (subject in Subject.entries) {
                    assertTrue("$subject seed=$seed", window.any { it.getValue(subject) > 0 })
                }
            }
            for (day in days) {
                val picked = day.count { it.key != Subject.PARAGRAF && it.value > 0 }
                assertTrue("seçilen=$picked", picked in 1..2)
                assertEquals(20, day.getValue(Subject.PARAGRAF))
            }
        }
    }

    @Test
    fun zeroWeightIsNeverPickedAndRangeIsRespected() {
        val settings = Settings().let { s ->
            s.copy(subjects = s.subjects + (Subject.DIN to SubjectConfig(weight = 0)) +
                (Subject.TARIH to SubjectConfig(min = 12, max = 14)))
        }
        val days = simulate(settings, 1, 100)
        assertTrue(days.all { it.getValue(Subject.DIN) == 0 })
        assertTrue(days.all { it.getValue(Subject.TARIH) == 0 || it.getValue(Subject.TARIH) in 12..14 })
    }

    @Test
    fun timeStaysInsideWindow() {
        val random = Random(3)
        val times = (1..2000).map { Planner.pickTime(DaySchedule(), random) }
        assertEquals(LocalTime.of(23, 0), times.min())
        assertEquals(LocalTime.of(23, 30), times.max())
    }

    @Test
    fun weekendHasItsOwnSchedule() {
        val settings = Settings(weekend = DaySchedule(start = LocalTime.of(22, 0)))
        assertEquals(LocalTime.of(23, 0), settings.scheduleFor(LocalDate.of(2026, 12, 18)).start)
        assertEquals(LocalTime.of(22, 0), settings.scheduleFor(LocalDate.of(2026, 12, 19)).start)
    }

    @Test
    fun invalidSchedulesAreRejected() {
        assertNull(DaySchedule().error())
        assertNotNull(DaySchedule(end = LocalTime.of(23, 55)).error())
        assertNotNull(DaySchedule(notify = LocalTime.of(23, 10)).error())
        assertNotNull(DaySchedule(end = LocalTime.of(22, 0)).error())
    }

    @Test
    fun defaultsComeFromHistory() {
        val history = listOf(
            HistoryDay(start, mapOf(Subject.AYT_FIZIK to 34)),
            HistoryDay(start.minusDays(1), mapOf(Subject.AYT_FIZIK to 64)),
        )
        val subjects = Planner.subjectsFromHistory(history)
        assertEquals(SubjectConfig(weight = 10, min = 34, max = 64), subjects[Subject.AYT_FIZIK])
        assertEquals(SubjectConfig(), subjects[Subject.DIN])
        assertEquals(20, subjects.getValue(Subject.PARAGRAF).fixed)
    }
}
