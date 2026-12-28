package com.autohedef.domain

import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.MonthDay
import java.util.Locale

private val TR = Locale.forLanguageTag("tr")

/** Haftalık programdaki tek ders saati. */
data class Lesson(val start: LocalTime, val end: LocalTime, val course: String, val teachers: List<String>)

typealias Timetable = Map<DayOfWeek, List<Lesson>>

/** Art arda gelen aynı dersler. */
data class Block(
    val start: LocalTime,
    val end: LocalTime,
    val course: String,
    val teachers: List<String>,
    val count: Int = 1,
)

/** [after] numaralı bloktan sonra gelen öğle arası. */
data class Lunch(val after: Int, val start: LocalTime, val end: LocalTime)

/** Uzun arada (öğle gibi) aynı ders de bölünür. */
fun blocks(lessons: List<Lesson>): List<Block> {
    val result = mutableListOf<Block>()
    for (lesson in lessons.sortedBy { it.start }) {
        val last = result.lastOrNull()
        if (last != null && last.course == lesson.course && last.teachers == lesson.teachers &&
            Duration.between(last.end, lesson.start).toMinutes() <= 20
        ) {
            result[result.lastIndex] = last.copy(end = lesson.end, count = last.count + 1)
        } else {
            result += Block(lesson.start, lesson.end, lesson.course, lesson.teachers)
        }
    }
    return result
}

/** 11.30–14.00 içindeki en uzun boşluk; ders arası kadar kısaysa öğle arası sayılmaz. */
fun lunch(blocks: List<Block>): Lunch? = blocks.zipWithNext()
    .mapIndexed { i, (before, after) -> Lunch(i, before.end, after.start) }
    .filter { it.start >= LocalTime.of(11, 30) && it.end <= LocalTime.of(14, 0) }
    .maxByOrNull { Duration.between(it.start, it.end) }
    ?.takeIf { Duration.between(it.start, it.end).toMinutes() > 20 }

object Holidays {
    private val yearly = mapOf(
        MonthDay.of(1, 1) to "Yılbaşı",
        MonthDay.of(4, 23) to "23 Nisan",
        MonthDay.of(5, 1) to "1 Mayıs",
        MonthDay.of(5, 19) to "19 Mayıs",
        MonthDay.of(7, 15) to "15 Temmuz",
        MonthDay.of(8, 30) to "30 Ağustos",
        MonthDay.of(10, 29) to "29 Ekim",
    )

    /** MEB 2026-2027 çalışma takvimi ve Diyanet 2027 takvimi; her yıl yenilenmeli. */
    private val ranges = listOf(
        Triple(LocalDate.of(2027, 1, 23), LocalDate.of(2027, 2, 7), "Yarıyıl tatili"),
        Triple(LocalDate.of(2027, 3, 8), LocalDate.of(2027, 3, 14), "Ara tatil ve Ramazan Bayramı"),
        Triple(LocalDate.of(2027, 5, 16), LocalDate.of(2027, 5, 19), "Kurban Bayramı"),
        Triple(LocalDate.of(2027, 6, 26), LocalDate.of(2027, 8, 31), "Yaz tatili"),
    )

    fun name(date: LocalDate): String? =
        ranges.firstOrNull { date in it.first..it.second }?.third ?: yearly[MonthDay.from(date)]
}

/** Bir günün ekranda ve bildirimde gösterilen hali. */
data class SchoolDay(
    val date: LocalDate,
    val blocks: List<Block>,
    /** Ders olmamasının nedeni; ders varsa boş. */
    val holiday: String?,
    val lunch: Lunch?,
    val dishes: List<String>,
)

/**
 * Program, menü ve kullanıcının işaretlerinden günleri çıkarır. [marks] içindeki günler tatil listesinden
 * önce gelir: true ders var, false ders yok demektir.
 */
class SchoolCalendar(
    private val timetable: Timetable,
    private val menu: Menu = Menu(),
    private val marks: Map<LocalDate, Boolean> = emptyMap(),
) {
    fun day(date: LocalDate): SchoolDay {
        val lessons = blocks(timetable[date.dayOfWeek].orEmpty())
        val holiday = when (marks[date]) {
            true -> null
            false -> "Ders yok"
            null -> Holidays.name(date) ?: "Tatil".takeIf { date in menu.holidays }
        }
        if (holiday != null) return SchoolDay(date, emptyList(), holiday, null, emptyList())
        return SchoolDay(date, lessons, null, lunch(lessons), menu.days[date].orEmpty())
    }

    /** [today] sonrasındaki ilk ders günü. */
    fun next(today: LocalDate): SchoolDay? =
        (1L..120L).asSequence().map { day(today.plusDays(it)) }.firstOrNull { it.blocks.isNotEmpty() }
}

private fun capitalize(word: String): String {
    val lower = word.lowercase(TR)
    return buildString {
        lower.forEachIndexed { i, c ->
            val first = i == 0 || lower[i - 1] in ".(/-"
            append(if (first) c.toString().uppercase(TR) else c)
        }
    }
}

/** OkulSis adları büyük harfle verir: "TÜRK DİLİ VE EDEBİYATI" → "Türk Dili ve Edebiyatı". */
fun courseName(raw: String): String = raw.trim().split(Regex("\\s+")).mapIndexed { i, word ->
    when {
        word == "TYT" || word == "AYT" -> word
        i > 0 && word.lowercase(TR) in setOf("ve", "ile") -> word.lowercase(TR)
        else -> capitalize(word)
    }
}.joinToString(" ")

/** "A.YILMAZ" → "A. Yılmaz" */
fun teacherName(raw: String): String = capitalize(raw.trim()).replace(Regex("\\.(?=\\S)"), ". ")
    .split(" ").joinToString(" ", transform = ::capitalize)

/** "TARHANA ÇORBA" → "Tarhana çorba" */
fun dishName(raw: String): String = raw.trim().lowercase(TR).replaceFirstChar { it.toString().uppercase(TR) }
