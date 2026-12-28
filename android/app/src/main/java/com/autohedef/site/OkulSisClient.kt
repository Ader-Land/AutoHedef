package com.autohedef.site

import com.autohedef.domain.HwDetail
import com.autohedef.domain.Lesson
import com.autohedef.domain.SiteHomework
import com.autohedef.domain.Timetable
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.FormBody
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.concurrent.TimeUnit

class SessionExpiredException : SiteException("OkulSis oturumu kapanmış.")

/** OkulSis'i yalnızca okur: cevap ya da dosya göndermez. */
class OkulSisClient(baseUrl: String = "https://asoteknikkoleji.bilsa.com.tr") {
    private val base = baseUrl.toHttpUrl()
    private val cookies = mutableMapOf<String, Cookie>()

    private val http = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .callTimeout(60, TimeUnit.SECONDS)
        .cookieJar(object : CookieJar {
            override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
                cookies.forEach { this@OkulSisClient.cookies[it.name] = it }
            }

            override fun loadForRequest(url: HttpUrl): List<Cookie> =
                this@OkulSisClient.cookies.values.filter { it.matches(url) }
        })
        .build()

    private class Page(val url: HttpUrl, val text: String) {
        val doc: Document by lazy { Jsoup.parse(text, url.toString()) }
    }

    private fun execute(request: Request): Page = http.newCall(request).execute().use { response ->
        if (!response.isSuccessful) throw SiteException("OkulSis hata verdi (HTTP ${response.code}).")
        Page(response.request.url, response.body!!.string())
    }

    private fun url(path: String) = base.resolve(path)!!
    private fun get(path: String) = execute(Request.Builder().url(url(path)).build())

    fun login(username: String, password: String) {
        cookies.clear()
        get("/login.aspx")
        val json = JSONObject()
            .put("tcKimlik", username).put("passWord", password).put("isChecked", "true").put("language", "tr")
        val response = execute(
            Request.Builder().url(url("/Login.aspx/CheckCrediantals"))
                .post(json.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build(),
        )
        val result = runCatching {
            val d = JSONObject(response.text).get("d")
            d as? JSONObject ?: JSONObject(d.toString())
        }.getOrElse { throw SiteException("OkulSis giriş yanıtı beklenenden farklı.") }
        if (result.optString("login") != "true") {
            throw LoginException("OkulSis girişi başarısız. Kullanıcı adı ve şifreyi kontrol et.")
        }
        // Rol, okul ve ders yılı ana sayfada yüklenir; doğrudan açılan liste boş gelir.
        val next = result.optString("redirectPage").ifBlank { "_GNL/Container.aspx" }
        val target = url("/${next.trimStart('/')}")
        if (target.host == base.host) execute(Request.Builder().url(target).build())
    }

    /** Oturum gerektiren sayfa; oturum kapanmışsa site giriş sayfasını gösterir. */
    private fun member(path: String): Page {
        val page = get(path)
        if (page.url.encodedPath.contains("login", ignoreCase = true) || page.doc.selectFirst("#txtPass") != null) {
            throw SessionExpiredException()
        }
        return page
    }

    private fun listPage(): Page {
        val page = member(LIST_PATH)
        if (page.doc.selectFirst("a.split-item, .split-detail") == null) {
            throw SiteException("Ödev listesi bulunamadı. OkulSis'te giriş adımı bekliyor olabilir.")
        }
        return page
    }

    private fun parse(item: Element): SiteHomework? {
        val title = item.selectFirst(".split-item-title")?.text()?.trim() ?: return null
        val parts = item.selectFirst(".split-item-sub")?.text()?.split(" · ")?.map { it.trim() } ?: return null
        val due = parts.lastOrNull()?.substringAfter("Teslim:", "")?.trim()
            ?.let { runCatching { LocalDate.parse(it, DATE) }.getOrNull() } ?: return null
        return SiteHomework(
            title = title,
            course = parts.getOrElse(0) { "" },
            teacher = if (parts.size > 2) parts[1] else "",
            due = due,
            school = item.selectFirst(".badge")?.text()?.trim() ?: "",
        )
    }

    fun list(): List<SiteHomework> {
        val items = listPage().doc.select("a.split-item")
        val parsed = items.mapNotNull(::parse)
        if (parsed.size != items.size) throw SiteException("Ödev listesi beklenenden farklı.")
        return parsed
    }

    /** Haftalık ders programı. Program boşsa boş döner. */
    fun schedule(): Timetable {
        val table = member(SCHEDULE_PATH).doc.select("table").firstOrNull { table ->
            table.selectFirst("table table") == null && table.select("th").any { it.text().trim() == "Ders Saati" }
        } ?: throw SiteException("Ders programı bulunamadı.")
        val headers = table.select("th").map { it.text().trim() }
        val timeColumn = headers.indexOf("Ders Saati")
        val lessons = table.select("tr").flatMap { row ->
            val cells = row.select("> td")
            val times = cells.getOrNull(timeColumn)?.text()?.split("-")?.map { part ->
                runCatching { LocalTime.parse(part.trim()) }.getOrNull()
            } ?: return@flatMap emptyList()
            val start = times.getOrNull(0)
            val end = times.getOrNull(1)
            if (start == null || end == null) throw SiteException("Ders programı beklenenden farklı.")
            cells.mapIndexedNotNull { i, cell ->
                val day = DAYS[headers.getOrNull(i)] ?: return@mapIndexedNotNull null
                val course = cell.select("strong").map { it.text().trim() }.filter { it.isNotEmpty() }.joinToString(" / ")
                val teachers = cell.select("span").map { it.text().trim() }.filter { it.isNotEmpty() }
                if (course.isEmpty()) null else day to Lesson(start, end, course, teachers)
            }
        }
        return lessons.groupBy({ it.first }, { it.second })
    }

    /** Ödevi sitede açar; bu, öğretmene "Görüldü" olarak yansır. */
    fun detail(title: String, course: String, teacher: String, due: LocalDate): HwDetail {
        val page = listPage()
        val item = page.doc.select("a.split-item").firstOrNull { element ->
            parse(element)?.let { it.title == title && it.course == course && it.teacher == teacher && it.due == due } == true
        } ?: throw SiteException("Ödev sitedeki listede artık yok.")
        val target = Regex("__doPostBack\\('([^']+)'").find(item.attr("href"))?.groupValues?.get(1)
            ?: throw SiteException("Ödev açılamadı.")

        val body = FormBody.Builder()
        page.doc.select("form input[type=hidden][name]").filter { it.attr("name") != "__EVENTTARGET" }
            .forEach { body.add(it.attr("name"), it.attr("value")) }
        body.add("__EVENTTARGET", target)
        val result = execute(Request.Builder().url(url(LIST_PATH)).post(body.build()).build())

        val panel = result.doc.selectFirst("[id$=pnlDetay]") ?: throw SiteException("Ödev detayı okunamadı.")
        val info = panel.select(".k").associate { it.text().trim() to (it.nextElementSibling()?.text()?.trim() ?: "") }
        val content = panel.selectFirst(".spanel-b")
        val attachments = content?.select(".chips a")?.map { it.text().trim() }?.filter { it.isNotEmpty() } ?: emptyList()
        content?.select(".chips")?.remove()
        content?.select("br")?.forEach { it.after("\\n") }
        content?.select("p, div, li")?.forEach { it.after("\\n") }
        return HwDetail(
            type = info["Ödev Tipi"] ?: "",
            given = info["Veriliş / Teslim"]?.substringBefore("→")?.trim() ?: "",
            body = content?.text()?.split("\\n")?.map { it.trim() }?.filter { it.isNotEmpty() }?.joinToString("\n") ?: "",
            attachments = attachments,
        )
    }

    private companion object {
        const val LIST_PATH = "/_OGR/OGROdevlerim.aspx"
        const val SCHEDULE_PATH = "/_OGR/OGRHaftalikDersProgrami.aspx"
        val DAYS = mapOf(
            "Pazartesi" to DayOfWeek.MONDAY, "Salı" to DayOfWeek.TUESDAY, "Çarşamba" to DayOfWeek.WEDNESDAY,
            "Perşembe" to DayOfWeek.THURSDAY, "Cuma" to DayOfWeek.FRIDAY, "Cumartesi" to DayOfWeek.SATURDAY,
            "Pazar" to DayOfWeek.SUNDAY,
        )
        val DATE: DateTimeFormatter = DateTimeFormatter.ofPattern("dd.MM.yyyy")
    }
}
