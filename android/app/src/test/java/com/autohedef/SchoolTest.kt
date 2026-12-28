package com.autohedef

import com.autohedef.data.menuUrl
import com.autohedef.domain.Holidays
import com.autohedef.domain.Homework
import com.autohedef.domain.HwState
import com.autohedef.domain.Lesson
import com.autohedef.domain.Menu
import com.autohedef.domain.MenuParser
import com.autohedef.domain.Report
import com.autohedef.domain.SchoolCalendar
import com.autohedef.domain.TextCell
import com.autohedef.domain.Tracker
import com.autohedef.domain.blocks
import com.autohedef.domain.courseName
import com.autohedef.domain.dishName
import com.autohedef.domain.eveningSummary
import com.autohedef.domain.lunch
import com.autohedef.domain.mainDish
import com.autohedef.domain.teacherName
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth

class SchoolTest {
    private fun lesson(start: String, end: String, course: String, teacher: String = "A.YILMAZ") =
        Lesson(LocalTime.parse(start), LocalTime.parse(end), course, listOf(teacher))

    private val day = listOf(
        lesson("09:00", "09:35", "FİZİK"), lesson("09:45", "10:20", "FİZİK"),
        lesson("10:30", "11:05", "MATEMATİK"), lesson("11:50", "12:25", "FELSEFE"),
        lesson("13:05", "13:40", "FELSEFE"), lesson("13:45", "14:20", "İNGİLİZCE"),
    )
    private val week = DayOfWeek.entries.filter { it != DayOfWeek.SUNDAY }.associateWith { day }

    private fun cells(name: String) = javaClass.getResource("/$name")!!.readText().lines().filter { it.isNotBlank() }.map {
        val (left, right, y, text) = it.split("|", limit = 4)
        TextCell(left.toFloat(), right.toFloat(), y.toFloat(), text)
    }

    @Test
    fun mergesRepeatedLessonsButNotAcrossLunch() {
        val blocks = blocks(day)
        assertEquals(listOf("FİZİK", "MATEMATİK", "FELSEFE", "FELSEFE", "İNGİLİZCE"), blocks.map { it.course })
        assertEquals(2, blocks.first().count)
        val lunch = lunch(blocks)!!
        assertEquals(2, lunch.after)
        assertEquals(LocalTime.of(12, 25), lunch.start)
        assertNull(lunch(blocks(day.take(3))))
    }

    @Test
    fun findsNextSchoolDay() {
        val calendar = SchoolCalendar(week)
        // Cumartesi → pazartesi; perşembe → 1 Ocak atlanır, cumartesi gelir.
        assertEquals(LocalDate.of(2026, 12, 28), calendar.next(LocalDate.of(2026, 12, 26))?.date)
        assertEquals(LocalDate.of(2027, 1, 2), calendar.next(LocalDate.of(2026, 12, 31))?.date)
        assertEquals(LocalDate.of(2027, 2, 8), calendar.next(LocalDate.of(2027, 1, 22))?.date)
        assertNull(SchoolCalendar(emptyMap()).next(LocalDate.of(2026, 12, 26)))
    }

    @Test
    fun ownMarksBeatHolidayList() {
        val newYear = LocalDate.of(2027, 1, 1)
        val tuesday = LocalDate.of(2026, 12, 29)
        assertEquals("Yılbaşı", Holidays.name(newYear))
        val calendar = SchoolCalendar(week, Menu(), mapOf(newYear to true, tuesday to false))
        assertNull(calendar.day(newYear).holiday)
        assertEquals(emptyList<Any>(), calendar.day(tuesday).blocks)
        assertNotNull(SchoolCalendar(week, Menu(holidays = setOf(tuesday))).day(tuesday).holiday)
    }

    @Test
    fun namesBecomeReadable() {
        assertEquals("Türk Dili ve Edebiyatı", courseName("TÜRK DİLİ VE EDEBİYATI"))
        assertEquals("Din K. ve Ah. Bil.", courseName("DİN K. VE AH. BİL."))
        assertEquals("Sağlık Bilgisi", courseName("SAĞLIK BİLGİSİ"))
        assertEquals("İ. Işık", teacherName("İ.IŞIK"))
        assertEquals("Lavaşlı tavuk tantuni", dishName("LAVAŞLI TAVUK TANTUNİ"))
    }

    @Test
    fun readsMenuWithHolidays() {
        val may = MenuParser.parse(cells("menu-mayis-2026.txt"))!!
        assertEquals(YearMonth.of(2026, 5), may.month)
        val wide = may.days.getValue(LocalDate.of(2026, 5, 21))
        assertEquals("TAVUK KALÇALI BUT (GARN. BEZELYE)", mainDish(wide))
        assertEquals(4, wide.size)
        assertEquals("ETLİ MEVSİM TÜRLÜ", may.days.getValue(LocalDate.of(2026, 5, 22))[1])
        assertEquals(setOf(19, 25, 26, 27, 28, 29, 30), may.holidays.map { it.dayOfMonth }.toSet() - setOf(1, 2))
        assertNull(may.days[LocalDate.of(2026, 5, 19)])
    }

    @Test
    fun readsMenuStartingMidWeek() {
        val january = MenuParser.parse(cells("menu-ocak-2026.txt"))!!
        assertEquals(true, LocalDate.of(2026, 1, 1) in january.holidays)
        assertEquals(
            listOf("YAYLA ÇORBA", "MANTARLI ET SOTE", "BULGUR PİLAVI", "ARJANTİN SALATA"),
            january.days[LocalDate.of(2026, 1, 2)],
        )
        assertEquals("ATLAS KÖFTE", mainDish(january.days.getValue(LocalDate.of(2026, 1, 5))))
    }

    @Test
    fun refusesWhatIsNotAMenu() {
        assertNull(MenuParser.parse(emptyList()))
        assertNull(MenuParser.parse(listOf(TextCell(0f, 10f, 5f, "5 Ocak 2026"), TextCell(0f, 10f, 20f, "Karne"))))
        // Tarihler duruyor ama yemekler okunamıyorsa yarım menü kaydedilmez.
        val may = cells("menu-mayis-2026.txt")
        assertNull(MenuParser.parse(may.filter { it.text.contains("2026") || it.left < 200 }))
    }

    @Test
    fun acceptsOnlyOkulSisMenuLinks() {
        val good = "https://mobilapi.okulsis.net/dosyalar/yemekListeleri/abc_.pdf"
        assertEquals(good, menuUrl("Yemek $good").toString())
        assertEquals(good, menuUrl(good.replace("https", "http")).toString())
        assertNull(menuUrl("http://mobilapi.okulsis.net:8080/dosyalar/yemekListeleri/abc_.pdf"))
        assertNull(menuUrl("https://mobilapi.okulsis.net.example.com/dosyalar/yemekListeleri/abc_.pdf"))
        assertNull(menuUrl("https://mobilapi.okulsis.net/dosyalar/yemekListeleri/../../api/x.pdf"))
        assertNull(menuUrl("https://mobilapi.okulsis.net/api/abc.pdf"))
    }

    private fun homework(course: String, school: String, due: String, removed: Boolean = false) =
        Homework("$course$school$due", "Test 5", course, "X", LocalDate.parse(due), school, removed = removed)

    @Test
    fun reportCountsOnlySettledHomework() {
        val report = Report.of(
            listOf(
                homework("FİZİK", "Yapmadı", "2026-12-10"), homework("FİZİK", "Eksik Yaptı", "2026-11-10"),
                homework("KİMYA", "Kabul Edildi", "2026-12-11"), homework("KİMYA", "Kabul Edilmedi", "2026-08-01"),
                homework("KİMYA", "Görüldü", "2026-12-12"), homework("KİMYA", "Yapmadı", "2026-12-13", removed = true),
            ),
            LocalDate.of(2026, 12, 28),
        )
        assertEquals(1 to 4, report.accepted to report.total)
        assertEquals(listOf("FİZİK" to 2, "KİMYA" to 1), report.courses.map { it.course to it.missed })
        assertEquals(listOf(11 to 1, 12 to 2), report.months.map { it.month.monthValue to it.total })
    }

    @Test
    fun eveningSummaryJoinsEverything() {
        val today = LocalDate.of(2026, 12, 28)
        val menu = Menu(mapOf(today.plusDays(1) to listOf("TARHANA ÇORBA", "AYRAN")))
        val item = homework("FİZİK", "Bekliyor", "2026-12-29").copy(state = HwState.SEEN)
        val summary = eveningSummary(
            today, SchoolCalendar(week, menu).next(today), Tracker.reminders(listOf(item), today),
        )!!
        assertEquals("Yarın Salı, 09:00–14:20", summary.title)
        assertEquals(
            "Fizik, Matematik, Felsefe, İngilizce\nYemek: Tarhana çorba, Ayran\nYarın teslim: Fizik, Test 5",
            summary.text,
        )
        // Cumartesi akşamı yarın ders yok, hatırlatılacak ödev de yok.
        val saturday = LocalDate.of(2026, 12, 26)
        assertNull(eveningSummary(saturday, SchoolCalendar(week).next(saturday), emptyList()))
    }
}
