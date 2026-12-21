package com.autohedef

import com.autohedef.domain.Attachment
import com.autohedef.domain.DueScope
import com.autohedef.domain.Homework
import com.autohedef.domain.HomeworkQuery
import com.autohedef.domain.HwDetail
import com.autohedef.domain.HwState
import com.autohedef.domain.Removed
import com.autohedef.domain.SortKey
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class HomeworkQueryTest {
    private val today = LocalDate.of(2026, 12, 22)

    private val a = Homework(
        "a", "Işık ödevi", "FİZİK", "Ali", today.plusDays(3), "Bekliyor",
        detail = HwDetail("Performans", "20.12.2026", "Sayfa 10 çözülecek", listOf("soru.pdf")),
    )
    private val b = Homework(
        "b", "Deneme", "KİMYA", "Veli", today.minusDays(2), "Yapmadı", state = HwState.STARTED,
        detail = HwDetail("Proje", "01.12.2026", "Rapor yaz", emptyList()),
    )
    private val c = Homework("c", "Okuma", "FİZİK", "Ali", today, "Görüldü", removed = true)
    private val all = listOf(a, b, c)

    private fun ids(query: HomeworkQuery) = query.apply(all, today).map { it.id }.joinToString("")

    @Test
    fun searchIgnoresCaseAndTurkishLetters() {
        assertEquals("a", ids(HomeworkQuery(text = "ISIK ODEVI")))
        assertEquals("a", ids(HomeworkQuery(text = "fizik cozulecek")))
        assertEquals("b", ids(HomeworkQuery(body = "rapor")))
        assertEquals("a", ids(HomeworkQuery(file = "SORU")))
        assertEquals("", ids(HomeworkQuery(title = "kimya")))
    }

    @Test
    fun eachFilterAndTheirCombination() {
        assertEquals("ac", ids(HomeworkQuery(courses = setOf("FİZİK"))))
        assertEquals("b", ids(HomeworkQuery(teachers = setOf("Veli"))))
        assertEquals("a", ids(HomeworkQuery(types = setOf("Performans"))))
        assertEquals("b", ids(HomeworkQuery(states = setOf(HwState.STARTED))))
        assertEquals("cb", ids(HomeworkQuery(schools = setOf("Görüldü", "Yapmadı"))))
        assertEquals("ac", ids(HomeworkQuery(dueFrom = today)))
        assertEquals("b", ids(HomeworkQuery(givenTo = today.minusDays(10))))
        assertEquals("ac", ids(HomeworkQuery(scope = DueScope.UPCOMING)))
        assertEquals("b", ids(HomeworkQuery(scope = DueScope.PAST)))
        assertEquals("a", ids(HomeworkQuery(attachment = Attachment.YES)))
        assertEquals("b", ids(HomeworkQuery(attachment = Attachment.NO)))
        assertEquals("c", ids(HomeworkQuery(removed = Removed.ONLY)))
        assertEquals("a", ids(HomeworkQuery(courses = setOf("FİZİK"), removed = Removed.EXCLUDE)))
    }

    @Test
    fun sortsWithTieBreakerAndUnknownsLast() {
        assertEquals("acb", ids(HomeworkQuery()))
        assertEquals("bca", ids(HomeworkQuery(ascending = true)))
        assertEquals("bac", ids(HomeworkQuery(sort = SortKey.GIVEN, ascending = true)))
        assertEquals("abc", ids(HomeworkQuery(sort = SortKey.GIVEN, ascending = false)))
        assertEquals("cab", ids(HomeworkQuery(sort = SortKey.COURSE, ascending = true, then = SortKey.DUE)))
    }

    @Test
    fun countsAndClearsFiltersButKeepsSort() {
        val query = HomeworkQuery(text = "x", dueFrom = today, dueTo = today, sort = SortKey.TITLE)
        assertEquals(2, query.activeFilters)
        assertEquals(HomeworkQuery(sort = SortKey.TITLE), query.cleared())
    }
}
