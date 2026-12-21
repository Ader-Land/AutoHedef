package com.autohedef

import com.autohedef.domain.HwChange
import com.autohedef.domain.HwState
import com.autohedef.domain.SiteHomework
import com.autohedef.domain.Tracker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class HomeworkTest {
    private val today = LocalDate.of(2026, 12, 21)

    private fun site(title: String = "ev", due: LocalDate = today.plusDays(5), school: String = "Bekliyor") =
        SiteHomework(title, "KİMYA", "Öğretmen", due, school)

    @Test
    fun newHomeworkIsReportedOnceAndStateSurvives() {
        val first = Tracker.merge(emptyList(), listOf(site()))
        assertTrue(first.changes.single() is HwChange.Added)
        val mine = first.list.map { it.copy(state = HwState.STARTED) }
        val second = Tracker.merge(mine, listOf(site()))
        assertTrue(second.changes.isEmpty())
        assertEquals(HwState.STARTED, second.list.single().state)
    }

    @Test
    fun identicalRowsStaySeparate() {
        val merged = Tracker.merge(emptyList(), listOf(site(), site()))
        assertEquals(2, merged.list.map { it.id }.toSet().size)
        assertTrue(Tracker.merge(merged.list, listOf(site(), site())).changes.isEmpty())
    }

    @Test
    fun dueDateChangeKeepsState() {
        val mine = Tracker.merge(emptyList(), listOf(site())).list.map { it.copy(state = HwState.PAUSED) }
        val merged = Tracker.merge(mine, listOf(site(due = today.plusDays(9))))
        assertTrue(merged.changes.single() is HwChange.DueChanged)
        assertEquals(HwState.PAUSED, merged.list.single().state)
    }

    @Test
    fun removedHomeworkIsKeptAndComesBack() {
        val mine = Tracker.merge(emptyList(), listOf(site())).list
        val gone = Tracker.merge(mine, emptyList())
        assertTrue(gone.list.single().removed)
        val back = Tracker.merge(gone.list, listOf(site()))
        assertTrue(back.changes.isEmpty())
        assertEquals(false, back.list.single().removed)
    }

    @Test
    fun schoolResultMovesState() {
        val mine = Tracker.merge(emptyList(), listOf(site())).list.map { it.copy(state = HwState.SUBMITTED) }
        assertEquals(HwState.DONE, Tracker.merge(mine, listOf(site(school = "Kabul Edildi"))).list.single().state)
        assertEquals(HwState.FIX, Tracker.merge(mine, listOf(site(school = "Eksik Yaptı"))).list.single().state)
        val seen = Tracker.merge(mine, listOf(site(school = "Görüldü")))
        assertTrue(seen.changes.isEmpty())
        assertEquals(HwState.SUBMITTED, seen.list.single().state)
    }

    @Test
    fun remindersFireOncePerStepAndSkipClosed() {
        val item = Tracker.merge(emptyList(), listOf(site(due = today.plusDays(2)))).list.single()
        val reminder = Tracker.reminders(listOf(item), today).single()
        assertEquals("Teslime 2 gün", reminder.text)
        val done = item.copy(reminded = setOf(reminder.tag))
        assertTrue(Tracker.reminders(listOf(done), today).isEmpty())
        assertEquals("Yarın teslim", Tracker.reminders(listOf(done), today.plusDays(1)).single().text)
        assertTrue(Tracker.reminders(listOf(item.copy(state = HwState.SUBMITTED)), today).isEmpty())
        assertTrue(Tracker.reminders(listOf(item), today.plusDays(3)).isEmpty())
    }

    @Test
    fun plannedDayReminds() {
        val item = Tracker.merge(emptyList(), listOf(site(due = today.plusDays(8)))).list.single()
            .copy(state = HwState.PLANNED, planned = today)
        assertEquals("Bugün yapmayı planlamıştın", Tracker.reminders(listOf(item), today).single().text)
    }

    @Test
    fun dueTodayCountsAsUpcoming() {
        val list = Tracker.merge(emptyList(), listOf(site(due = today), site("b", today.minusDays(1)))).list
        assertEquals(listOf(true, false), list.map { Tracker.upcoming(it, today) })
    }

    @Test
    fun checkDelayBacksOffAndSlowsAtNight() {
        val noon = LocalDateTime.of(2026, 12, 21, 12, 0)
        val night = LocalDateTime.of(2026, 12, 21, 3, 0)
        assertEquals(2, Tracker.delayMinutes(noon, 2, true, 0))
        assertEquals(30, Tracker.delayMinutes(night, 2, true, 0))
        assertEquals(2, Tracker.delayMinutes(night, 2, false, 0))
        assertEquals(5, Tracker.delayMinutes(noon, 2, true, 1))
        assertEquals(15, Tracker.delayMinutes(noon, 2, true, 4))
    }
}
