package com.autohedef.domain

import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale
import kotlin.math.abs

/** Gün gün yemekler ve menüde "TATİL" yazan günler. */
data class Menu(
    val days: Map<LocalDate, List<String>> = emptyMap(),
    val holidays: Set<LocalDate> = emptySet(),
) {
    /** Menünün ait olduğu ay. */
    val month: YearMonth?
        get() = (days.keys + holidays).groupingBy { YearMonth.from(it) }.eachCount().maxByOrNull { it.value }?.key
}

/** Çorba ilk sıradaysa ana yemek ikincidir. */
fun mainDish(dishes: List<String>): String? =
    if (dishes.size > 1 && dishes[0].uppercase(Locale.forLanguageTag("tr")).contains("ÇORBA")) dishes[1] else dishes.firstOrNull()

/** Sayfadaki bir yazı parçası; [y] aşağı doğru artar. */
data class TextCell(val left: Float, val right: Float, val y: Float, val text: String) {
    val center: Float get() = (left + right) / 2
}

/**
 * Aylık menü tablosunu okur. Tarih satırları sütunları belirler; altındaki yazılar ortası en yakın tarihe
 * yazılır. Tablo güvenle çözülemezse yanlış yemek göstermemek için null döner.
 */
object MenuParser {
    private val months = listOf(
        "OCAK", "ŞUBAT", "MART", "NİSAN", "MAYIS", "HAZİRAN", "TEMMUZ", "AĞUSTOS", "EYLÜL", "EKİM", "KASIM", "ARALIK",
    )
    private val date = Regex("^(\\d{1,2})\\s+(\\p{L}+)\\s+(\\d{4})(\\s+\\p{L}+)?$")

    private class Column(val date: LocalDate, val center: Float)
    private class Week(val y: Float, val columns: List<Column>)

    private fun upper(text: String) = text.trim().uppercase(Locale.forLanguageTag("tr"))

    private fun parseDate(text: String): LocalDate? {
        val (day, month, year) = date.find(upper(text))?.destructured ?: return null
        val index = months.indexOf(month)
        if (index < 0) return null
        return runCatching { LocalDate.of(year.toInt(), index + 1, day.toInt()) }.getOrNull()
    }

    private fun weeks(cells: List<TextCell>): List<Week> {
        val rows = mutableListOf<MutableList<Pair<TextCell, LocalDate>>>()
        for (cell in cells.sortedBy { it.y }) {
            val found = parseDate(cell.text) ?: continue
            val row = rows.lastOrNull()?.takeIf { cell.y - it.first().first.y < 4 }
                ?: mutableListOf<Pair<TextCell, LocalDate>>().also { rows += it }
            row += cell to found
        }
        return rows.map { row ->
            Week(row.minOf { it.first.y }, row.map { Column(it.second, it.first.center) }.sortedBy { it.center })
        }
    }

    fun parse(cells: List<TextCell>): Menu? {
        val weeks = weeks(cells)
        val dates = weeks.flatMap { week -> week.columns.map { it.date } }
        if (dates.size < 5 || dates.toSet().size != dates.size) return null
        val width = weeks.flatMap { week -> week.columns.zipWithNext { a, b -> b.center - a.center } }.minOrNull() ?: return null

        val days = mutableMapOf<LocalDate, List<String>>()
        val holidays = mutableSetOf<LocalDate>()
        weeks.forEachIndexed { i, week ->
            val bottom = weeks.getOrNull(i + 1)?.y ?: Float.MAX_VALUE
            val body = cells.filter { it.y > week.y + 4 && it.y < bottom - 1 && it.text.isNotBlank() }
            val (off, dishes) = body.partition { upper(it.text).startsWith("TATİL") }
            // Tablonun altındaki notlar yemek sayılmasın: satır aralığı birden açılınca dur.
            val rowYs = dishes.map { it.y }.sorted()
            val step = rowYs.firstOrNull()?.let { it - week.y } ?: 0f
            var last = week.y
            for (y in rowYs) if (y - last <= step * 2.2f) last = y else break

            fun column(cell: TextCell) = week.columns.minBy { abs(it.center - cell.center) }
                .takeIf { abs(it.center - cell.center) < width * 0.6f }

            dishes.filter { it.y <= last }.groupBy { column(it) }.forEach { (column, list) ->
                if (column == null) return@forEach
                // Aynı satırda bölünmüş parçalar tek yemektir.
                val rows = mutableListOf<MutableList<TextCell>>()
                for (cell in list.sortedBy { it.y }) {
                    if (rows.isNotEmpty() && cell.y - rows.last().first().y < 4) rows.last() += cell else rows += mutableListOf(cell)
                }
                days[column.date] = rows.map { row -> row.sortedBy { it.left }.joinToString(" ") { it.text.trim() } }
            }
            off.forEach { cell ->
                if ("HAFTA" in upper(cell.text)) {
                    holidays += week.columns.map { it.date }.filter { it !in days }
                } else {
                    column(cell)?.let { holidays += it.date }
                }
            }
        }
        val valid = days.filter { (day, list) -> day !in holidays && list.size in 2..7 }
        if (valid.isEmpty() || (valid.size + holidays.size) < dates.size * 0.8) return null
        return Menu(valid, holidays)
    }
}
