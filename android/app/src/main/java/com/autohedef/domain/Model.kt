package com.autohedef.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/** Site "Türkiye tarihi" kullanıyor. */
val SITE_ZONE: ZoneId = ZoneId.of("Europe/Istanbul")

/** [key] formdaki alan adı, [historyLabel] geçmiş tablosundaki satır adı. */
enum class Subject(val key: String, val label: String, val historyLabel: String) {
    TYT_TURKCE("tyt_turkce", "TYT Türkçe", "TYT Türkçe"),
    PARAGRAF("paragraph", "Paragraf", "Paragraf"),
    TYT_MATEMATIK("tyt_matematik", "TYT Matematik", "TYT Matematik"),
    GEOMETRI("geometry", "Geometri", "Geometri"),
    TARIH("tyt_tarih", "Tarih", "Tarih"),
    COGRAFYA("tyt_cografya", "Coğrafya", "Coğrafya"),
    FELSEFE("tyt_felsefe", "Felsefe", "Felsefe"),
    DIN("tyt_din", "Din Kültürü", "Din Kültürü"),
    TYT_FIZIK("tyt_fizik", "TYT Fizik", "Fizik"),
    TYT_KIMYA("tyt_kimya", "TYT Kimya", "Kimya"),
    TYT_BIYOLOJI("tyt_biyoloji", "TYT Biyoloji", "Biyoloji"),
    AYT_MATEMATIK("ayt_matematik", "AYT Matematik", "AYT Matematik"),
    AYT_FIZIK("ayt_fizik", "AYT Fizik", "AYT Fizik"),
    AYT_KIMYA("ayt_kimya", "AYT Kimya", "AYT Kimya"),
    AYT_BIYOLOJI("ayt_biyoloji", "AYT Biyoloji", "AYT Biyoloji"),
}

const val MAX_WEIGHT = 10

/** [fixed] doluysa ders her gün bu sayıyla girilir; değilse ağırlığa göre seçilir. */
data class SubjectConfig(val fixed: Int? = null, val weight: Int = 1, val min: Int = 10, val max: Int = 25)

data class DaySchedule(
    val notify: LocalTime = LocalTime.of(21, 0),
    val start: LocalTime = LocalTime.of(23, 0),
    val end: LocalTime = LocalTime.of(23, 30),
) {
    /** Sorun yoksa null. */
    fun error(): String? = when {
        !notify.isBefore(start) -> "Bildirim saati giriş aralığından önce olmalı."
        end.isBefore(start) -> "Aralığın bitişi başlangıcından önce olamaz."
        end.isAfter(LATEST_END) -> "Aralık en geç 23:50'de bitmeli."
        else -> null
    }

    companion object {
        val LATEST_END: LocalTime = LocalTime.of(23, 50)
    }
}

data class Settings(
    val weekday: DaySchedule = DaySchedule(),
    val weekend: DaySchedule = DaySchedule(),
    val subjects: Map<Subject, SubjectConfig> = defaultSubjects(),
) {
    fun scheduleFor(date: LocalDate): DaySchedule =
        if (date.dayOfWeek == DayOfWeek.SATURDAY || date.dayOfWeek == DayOfWeek.SUNDAY) weekend else weekday

    fun config(subject: Subject): SubjectConfig = subjects[subject] ?: SubjectConfig()
}

fun defaultSubjects(): Map<Subject, SubjectConfig> =
    Subject.entries.associateWith { if (it == Subject.PARAGRAF) SubjectConfig(fixed = 20) else SubjectConfig() }

/** Geçmiş listesindeki bir gün. */
data class HistoryDay(val date: LocalDate, val values: Map<Subject, Int>)
