package com.autohedef.site

import com.autohedef.domain.Subject
import java.time.LocalDate
import java.time.ZonedDateTime

/** Girişten önceki denetimin sonucu. */
sealed interface Inspection {
    data object Ready : Inspection
    data class Recorded(val values: Map<Subject, Int>) : Inspection
    data class Changed(val reason: String) : Inspection
    data class BadLogin(val reason: String) : Inspection
    data class Unreachable(val reason: String) : Inspection
}

/** Giriş yapıp formu okur; siteye hiçbir kayıt göndermez. */
fun HedefClient.inspect(username: String, password: String, date: LocalDate): Inspection = try {
    val form = fetchDaily(login(username, password))
    when {
        form.entryDate != date -> Inspection.Changed("Sitedeki form başka bir güne ait.")
        form.hasRecord -> Inspection.Recorded(form.values)
        else -> Inspection.Ready
    }
} catch (e: LoginException) {
    Inspection.BadLogin(e.message ?: "Giriş başarısız.")
} catch (e: SiteChangedException) {
    Inspection.Changed(e.message ?: "Site değişmiş olabilir.")
} catch (e: Exception) {
    Inspection.Unreachable(e.message ?: "Bağlantı kurulamadı.")
}

/** Ulaşılamayan site için sıradaki deneme; girişe yarım saatten az kalacaksa null (uyarma zamanı). */
fun nextInspection(now: ZonedDateTime, submitAt: ZonedDateTime): ZonedDateTime? =
    now.plusMinutes(15).takeIf { it <= submitAt.minusMinutes(30) }
