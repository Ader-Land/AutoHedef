package com.autohedef

import com.autohedef.domain.Homework
import com.autohedef.domain.HomeworkQuery
import com.autohedef.domain.SortKey
import com.autohedef.site.SiteException
import com.autohedef.ui.errorText
import com.autohedef.ui.homework.HomeworkView
import com.autohedef.ui.homework.daysLeft
import com.autohedef.ui.homework.effectiveQuery
import com.autohedef.ui.homework.grouped
import com.autohedef.ui.readableMessage
import com.autohedef.ui.theme.DarkPalette
import com.autohedef.ui.theme.LightPalette
import com.autohedef.ui.theme.Palette
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.UnknownHostException
import java.time.LocalDate
import kotlin.math.pow

class UiLogicTest {
    private val today = LocalDate.of(2026, 12, 22)
    private fun item(days: Long) = Homework("$days", "t", "c", "o", today.plusDays(days), "Bekliyor")

    @Test
    fun groupsByDueDate() {
        val groups = grouped(listOf(0L, 1L, 3L, 4L, 20L).map(::item), SortKey.DUE, today)
        assertEquals(listOf("Bugün", "Yarın", "Bu hafta", "Sonra"), groups.map { it.first })
        assertEquals(2, groups[2].second.size)
        val past = grouped(listOf(-1L, -30L).map(::item), SortKey.DUE, today)
        assertEquals(listOf("Son 7 gün", "Daha eski"), past.map { it.first })
        assertEquals(null, grouped(listOf(item(1)), SortKey.TITLE, today).single().first)
        assertTrue(grouped(emptyList(), SortKey.DUE, today).isEmpty())
    }

    @Test
    fun viewSetsScopeAndDefaultOrder() {
        val list = listOf(5L, -3L, 1L).map(::item)
        fun ids(view: HomeworkView, query: HomeworkQuery = HomeworkQuery(), custom: Boolean = false) =
            effectiveQuery(query, view, custom).apply(list, today).map { it.id }
        assertEquals(listOf("1", "5"), ids(HomeworkView.UPCOMING))
        assertEquals(listOf("-3"), ids(HomeworkView.PAST))
        assertEquals(listOf("5", "1", "-3"), ids(HomeworkView.ALL))
        assertEquals(listOf("5", "1"), ids(HomeworkView.UPCOMING, HomeworkQuery(ascending = false), custom = true))
    }

    @Test
    fun daysAreWordedForPeople() {
        assertEquals(
            listOf("3 gün geçti", "dün", "bugün", "yarın", "5 gün kaldı"),
            listOf(-3L, -1L, 0L, 1L, 5L).map { daysLeft(today.plusDays(it), today) },
        )
    }

    @Test
    fun errorsAreTurkishAndActionable() {
        assertTrue(errorText(UnknownHostException("Unable to resolve host x")).startsWith("İnternet"))
        assertEquals("Özel mesaj", errorText(SiteException("Özel mesaj")))
        assertTrue(readableMessage("22.12.2026: timeout").startsWith("22.12.2026: Site yanıt"))
        assertEquals("Kaydedildi.", readableMessage("Kaydedildi."))
    }

    private fun luminance(color: Long): Double {
        fun channel(shift: Int): Double {
            val value = ((color shr shift) and 0xFF) / 255.0
            return if (value <= 0.04045) value / 12.92 else ((value + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * channel(16) + 0.7152 * channel(8) + 0.0722 * channel(0)
    }

    private fun contrast(a: Long, b: Long): Double {
        val (high, low) = listOf(luminance(a), luminance(b)).sortedDescending()
        return (high + 0.05) / (low + 0.05)
    }

    @Test
    fun fallbackThemeTextIsReadable() {
        fun Palette.pairs() = listOf(
            onPrimary to primary, onPrimaryContainer to primaryContainer,
            onSecondaryContainer to secondaryContainer, onTertiaryContainer to tertiaryContainer,
            onError to error, onErrorContainer to errorContainer,
            onSurface to surface, onSurface to containerHighest,
            onSurfaceVariant to surface, onSurfaceVariant to containerHighest,
            primary to surface, primary to containerHigh, error to surface,
        )
        for (palette in listOf(LightPalette, DarkPalette)) {
            palette.pairs().forEachIndexed { i, (text, back) ->
                assertTrue("çift $i: ${contrast(text, back)}", contrast(text, back) >= 4.5)
            }
        }
    }
}
