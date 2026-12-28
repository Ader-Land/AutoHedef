package com.autohedef.site

import com.autohedef.domain.HistoryDay
import com.autohedef.domain.Subject
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.FormBody
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import java.io.IOException
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.concurrent.TimeUnit

open class SiteException(message: String) : IOException(message)

class LoginException(message: String) : SiteException(message)

/** Sayfa geldi ama beklenen yapıda değil; yeniden denemek düzeltmez. */
class SiteChangedException(message: String) : SiteException(message)

data class DailyForm(
    val action: HttpUrl,
    val fields: Map<String, String>,
    val entryDate: LocalDate,
    val history: List<HistoryDay>,
) {
    val values: Map<Subject, Int> = Subject.entries.associateWith { fields[it.key]?.toIntOrNull() ?: 0 }
    val hasRecord: Boolean = values.values.any { it != 0 } || !fields["note"].isNullOrBlank()
}

sealed interface SubmitResult {
    data object Saved : SubmitResult
    data class AlreadyExists(val values: Map<Subject, Int>) : SubmitResult
    data class WrongDate(val formDate: LocalDate) : SubmitResult
}

class HedefClient(baseUrl: String = "https://mentor.asotek.k12.tr") {
    private val base = baseUrl.toHttpUrl()
    private val cookies = mutableMapOf<String, Cookie>()

    private val http = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .callTimeout(60, TimeUnit.SECONDS)
        .cookieJar(object : CookieJar {
            override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
                cookies.forEach { this@HedefClient.cookies[it.name] = it }
            }

            override fun loadForRequest(url: HttpUrl): List<Cookie> =
                this@HedefClient.cookies.values.filter { it.matches(url) }
        })
        .build()

    private companion object {
        val STUDENT_PATH = Regex("^/ogrenciler/([A-Za-z0-9]+)")
    }

    private class Page(val url: HttpUrl, val doc: Document)

    private fun execute(request: Request): Page = http.newCall(request).execute().use { response ->
        if (!response.isSuccessful) throw SiteException("Site hata verdi (HTTP ${response.code}).")
        val url = response.request.url
        Page(url, Jsoup.parse(response.body!!.string(), url.toString()))
    }

    private fun get(url: HttpUrl) = execute(Request.Builder().url(url).build())

    private fun url(path: String) = base.resolve(path)!!

    /** Giriş yapar ve öğrencinin adresteki kimliğini döndürür. */
    fun login(username: String, password: String): String {
        cookies.clear()
        val page = get(url("/giris"))
        val token = page.doc.selectFirst("input[name=_token]")?.attr("value")
            ?: throw SiteChangedException("Giriş sayfası beklenenden farklı.")
        val body = FormBody.Builder().add("_token", token).add("username", username).add("password", password).build()
        val result = execute(Request.Builder().url(url("/giris")).post(body).build())
        val path = result.url.encodedPath
        STUDENT_PATH.find(path)?.let { return it.groupValues[1] }
        // Giriş sayfasında kaldıysak bilgiler yanlıştır; başka bir sayfaysa site değişmiştir.
        if (path.startsWith("/giris")) throw LoginException("Giriş başarısız. Okul numarası ve şifreyi kontrol et.")
        throw SiteChangedException("Girişten sonra beklenmeyen sayfa açıldı. Site değişmiş olabilir.")
    }

    private fun dailyUrl(studentId: String) = url("/ogrenciler/$studentId?tab=gunluk")

    fun fetchDaily(studentId: String): DailyForm {
        val doc = get(dailyUrl(studentId)).doc
        val form = doc.selectFirst("form[action$=/gunluk]")
            ?: throw SiteChangedException("Günlük kayıt formu bulunamadı.")
        val action = form.absUrl("action").toHttpUrl()
        if (action.host != base.host || action.scheme != base.scheme) throw SiteChangedException("Form adresi beklenenden farklı.")
        val fields = linkedMapOf<String, String>()
        form.select("input[name]").forEach { fields[it.attr("name")] = it.attr("value") }
        form.select("textarea[name]").forEach { fields[it.attr("name")] = it.wholeText().trim() }
        val missing = Subject.entries.filter { it.key !in fields }
        if (missing.isNotEmpty()) throw SiteChangedException("Formda alan eksik: ${missing.joinToString { it.label }}")
        val date = fields["entry_date"]?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
            ?: throw SiteChangedException("Formda tarih yok.")
        return DailyForm(action, fields, date, parseHistory(doc))
    }

    private fun parseHistory(doc: Document): List<HistoryDay> {
        val format = DateTimeFormatter.ofPattern("dd.MM.yyyy")
        val byLabel = Subject.entries.associateBy { it.historyLabel }
        return doc.select("details.daily-item").mapNotNull { item ->
            val text = item.selectFirst("summary strong")?.ownText()?.trim() ?: return@mapNotNull null
            val date = runCatching { LocalDate.parse(text.take(10), format) }.getOrNull() ?: return@mapNotNull null
            val values = item.select("table tr").mapNotNull { row ->
                val cells = row.select("td")
                if (cells.size < 2) return@mapNotNull null
                val subject = byLabel[cells[0].text().trim()] ?: return@mapNotNull null
                subject to (cells[1].text().trim().toIntOrNull() ?: 0)
            }.toMap()
            HistoryDay(date, values)
        }
    }

    /**
     * [date] gününün sayılarını yazar. O güne kayıt varsa ya da sitedeki form başka güne aitse
     * hiçbir şey göndermez.
     */
    fun submit(studentId: String, date: LocalDate, values: Map<Subject, Int>): SubmitResult {
        val form = fetchDaily(studentId)
        if (form.entryDate != date) return SubmitResult.WrongDate(form.entryDate)
        if (form.hasRecord) return SubmitResult.AlreadyExists(form.values)

        val body = FormBody.Builder()
        val fields = form.fields + Subject.entries.associate { it.key to (values[it] ?: 0).toString() }
        fields.forEach { (name, value) -> body.add(name, value) }
        execute(Request.Builder().url(form.action).header("Referer", dailyUrl(studentId).toString()).post(body.build()).build())

        val saved = fetchDaily(studentId)
        if (saved.entryDate != date || Subject.entries.any { saved.values.getValue(it) != (values[it] ?: 0) }) {
            throw SiteException("Kayıt gönderildi ama sitede doğrulanamadı.")
        }
        return SubmitResult.Saved
    }
}
