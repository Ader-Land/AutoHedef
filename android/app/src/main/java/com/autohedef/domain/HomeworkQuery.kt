package com.autohedef.domain

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

enum class DueScope(val label: String) { ALL("Tümü"), UPCOMING("Tarihi geçmeyen"), PAST("Tarihi geçen") }

enum class Attachment(val label: String) { ALL("Tümü"), YES("Dosyalı"), NO("Dosyasız") }

enum class Removed(val label: String) { INCLUDE("Dahil"), EXCLUDE("Hariç"), ONLY("Yalnız kaldırılanlar") }

enum class SortKey(val label: String) {
    DUE("Teslim tarihi"), GIVEN("Veriliş tarihi"), COURSE("Ders"), TEACHER("Öğretmen"),
    TITLE("Başlık"), STATE("Benim durumum"), SCHOOL("Okul sonucu"),
}

private val DATE = DateTimeFormatter.ofPattern("dd.MM.yyyy")

val Homework.givenDate: LocalDate?
    get() = detail?.given?.let { runCatching { LocalDate.parse(it, DATE) }.getOrNull() }

/** Büyük/küçük harf ve Türkçe karakter farkı gözetmeden karşılaştırmak için. */
fun fold(text: String): String = text.lowercase(Locale.forLanguageTag("tr")).map {
    when (it) {
        'ç' -> 'c'; 'ğ' -> 'g'; 'ı' -> 'i'; 'ö' -> 'o'; 'ş' -> 's'; 'ü' -> 'u'
        'â' -> 'a'; 'î' -> 'i'; 'û' -> 'u'
        else -> it
    }
}.joinToString("")

/** Her kelime metnin bir yerinde geçmeli. */
private fun contains(haystack: String, query: String): Boolean {
    val folded = fold(haystack)
    return fold(query).split(' ').filter { it.isNotEmpty() }.all { it in folded }
}

data class HomeworkQuery(
    val text: String = "",
    val title: String = "",
    val body: String = "",
    val file: String = "",
    val courses: Set<String> = emptySet(),
    val teachers: Set<String> = emptySet(),
    val types: Set<String> = emptySet(),
    val states: Set<HwState> = emptySet(),
    val schools: Set<String> = emptySet(),
    val dueFrom: LocalDate? = null,
    val dueTo: LocalDate? = null,
    val givenFrom: LocalDate? = null,
    val givenTo: LocalDate? = null,
    val scope: DueScope = DueScope.ALL,
    val attachment: Attachment = Attachment.ALL,
    val removed: Removed = Removed.INCLUDE,
    val sort: SortKey = SortKey.DUE,
    val ascending: Boolean = false,
    val then: SortKey = SortKey.COURSE,
    val thenAscending: Boolean = true,
) {
    /** Sıralama dışında varsayılandan farklı olan ölçüt sayısı. */
    val activeFilters: Int
        get() = listOf(
            text.isNotBlank(), title.isNotBlank(), body.isNotBlank(), file.isNotBlank(),
            courses.isNotEmpty(), teachers.isNotEmpty(), types.isNotEmpty(), states.isNotEmpty(), schools.isNotEmpty(),
            dueFrom != null || dueTo != null, givenFrom != null || givenTo != null,
            scope != DueScope.ALL, attachment != Attachment.ALL, removed != Removed.INCLUDE,
        ).count { it }

    fun cleared() = HomeworkQuery(sort = sort, ascending = ascending, then = then, thenAscending = thenAscending)

    private fun matches(item: Homework, today: LocalDate): Boolean {
        val detail = item.detail
        val given = item.givenDate
        val files = detail?.attachments.orEmpty().joinToString(" ")
        if (text.isNotBlank()) {
            val everything = listOf(
                item.title, item.course, item.teacher, item.school, item.state.label, item.due.format(DATE),
                detail?.type.orEmpty(), detail?.given.orEmpty(), detail?.body.orEmpty(), files,
            ).joinToString(" ")
            if (!contains(everything, text)) return false
        }
        return (title.isBlank() || contains(item.title, title)) &&
            (body.isBlank() || contains(detail?.body.orEmpty(), body)) &&
            (file.isBlank() || contains(files, file)) &&
            (courses.isEmpty() || item.course in courses) &&
            (teachers.isEmpty() || item.teacher in teachers) &&
            (types.isEmpty() || detail?.type in types) &&
            (states.isEmpty() || item.state in states) &&
            (schools.isEmpty() || item.school in schools) &&
            (dueFrom == null || item.due >= dueFrom) &&
            (dueTo == null || item.due <= dueTo) &&
            (givenFrom == null || (given != null && given >= givenFrom)) &&
            (givenTo == null || (given != null && given <= givenTo)) &&
            when (scope) {
                DueScope.ALL -> true
                DueScope.UPCOMING -> Tracker.upcoming(item, today)
                DueScope.PAST -> !Tracker.upcoming(item, today)
            } &&
            // Detayı henüz alınmamış ödevin dosyası olup olmadığı bilinmez.
            when (attachment) {
                Attachment.ALL -> true
                Attachment.YES -> detail != null && detail.attachments.isNotEmpty()
                Attachment.NO -> detail != null && detail.attachments.isEmpty()
            } &&
            when (removed) {
                Removed.INCLUDE -> true
                Removed.EXCLUDE -> !item.removed
                Removed.ONLY -> item.removed
            }
    }

    private fun comparator(key: SortKey, up: Boolean): Comparator<Homework> {
        fun <T : Comparable<T>> by(value: (Homework) -> T?): Comparator<Homework> {
            val order: Comparator<T> = if (up) naturalOrder() else reverseOrder()
            // Değeri bilinmeyenler yönden bağımsız olarak sonda kalır.
            return compareBy(nullsLast(order), value)
        }
        return when (key) {
            SortKey.DUE -> by { it.due }
            SortKey.GIVEN -> by { it.givenDate }
            SortKey.COURSE -> by { fold(it.course) }
            SortKey.TEACHER -> by { fold(it.teacher) }
            SortKey.TITLE -> by { fold(it.title) }
            SortKey.STATE -> by { it.state.ordinal }
            SortKey.SCHOOL -> by { fold(it.school) }
        }
    }

    fun apply(list: List<Homework>, today: LocalDate): List<Homework> =
        list.filter { matches(it, today) }
            .sortedWith(comparator(sort, ascending).then(comparator(then, thenAscending)))
}
