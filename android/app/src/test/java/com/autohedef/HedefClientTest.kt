package com.autohedef

import com.autohedef.domain.Subject
import com.autohedef.site.HedefClient
import com.autohedef.site.Inspection
import com.autohedef.site.LoginException
import com.autohedef.site.SiteChangedException
import com.autohedef.site.SiteException
import com.autohedef.site.SubmitResult
import com.autohedef.site.inspect
import com.autohedef.site.nextInspection
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.net.URLDecoder
import java.time.LocalDate
import java.time.ZonedDateTime

class HedefClientTest {
    private val today = LocalDate.of(2026, 12, 17)
    private val server = MockWebServer()
    private val stored = Subject.entries.associate { it.key to "0" }.toMutableMap()
    private var note = ""
    private var posts = 0
    private var ignorePosts = false
    private var broken = false
    private var down = false
    private lateinit var client: HedefClient

    private fun html(body: String) = MockResponse().setHeader("Content-Type", "text/html; charset=utf-8").setBody(body)
    private fun redirect(path: String) = MockResponse().setResponseCode(302).setHeader("Location", path)

    private fun page() = if (broken) html("yeni tasarım") else html(
        """<form method="post" action="/ogrenciler/A1B2C3/gunluk"><input type="hidden" name="_token" value="T">
        <input name="entry_date" type="hidden" value="$today">
        <input name="version" type="hidden" value="yok">
        ${stored.entries.joinToString("") { """<input name="${it.key}" type="number" value="${it.value}">""" }}
        <textarea name="note">$note</textarea></form>
        <details class="list-item daily-item"><summary><div><strong>16.12.2026 <span>Sonradan girildi</span></strong></div></summary>
        <table><tr><td>Paragraf</td><td>20</td></tr><tr class="subtotal"><td>TYT Fen toplam</td><td>9</td></tr>
        <tr><td>Fizik</td><td>9</td></tr><tr><td>AYT Fizik</td><td>34</td></tr></table></details>""",
    )

    @Before
    fun start() {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.path!!
                val form = request.body.readUtf8().split("&").filter { "=" in it }.associate {
                    val (k, v) = it.split("=", limit = 2)
                    k to URLDecoder.decode(v, "UTF-8")
                }
                return when {
                    down -> MockResponse().setResponseCode(503)
                    path == "/giris" && request.method == "GET" -> html("""<input name="_token" value="T">""")
                    path == "/giris" -> redirect(
                        when (form["password"]) {
                            "dogru" -> "/ogrenciler/A1B2C3"
                            "baska" -> "/duyuru"
                            else -> "/giris?hata"
                        },
                    )
                    path.startsWith("/giris") -> html("hata")
                    path == "/ogrenciler/A1B2C3/gunluk" -> {
                        posts++
                        assertEquals("yok", form["version"])
                        if (!ignorePosts) stored.keys.forEach { stored[it] = form.getValue(it) }
                        redirect("/ogrenciler/A1B2C3?tab=gunluk")
                    }
                    else -> page()
                }
            }
        }
        server.start()
        client = HedefClient(server.url("/").toString())
    }

    @After
    fun stop() = server.shutdown()

    @Test
    fun savesThenLeavesExistingRecordAlone() {
        val id = client.login("1", "dogru")
        assertEquals("A1B2C3", id)
        assertEquals(SubmitResult.Saved, client.submit(id, today, mapOf(Subject.PARAGRAF to 20)))
        assertEquals("20", stored["paragraph"])
        val second = client.submit(id, today, mapOf(Subject.PARAGRAF to 99))
        assertEquals(20, (second as SubmitResult.AlreadyExists).values[Subject.PARAGRAF])
        assertEquals(1, posts)
    }

    @Test
    fun noteCountsAsExistingRecord() {
        note = "bugün yorgundum"
        val result = client.submit("A1B2C3", today, mapOf(Subject.PARAGRAF to 20))
        assertEquals(SubmitResult.AlreadyExists::class.java, result.javaClass)
        assertEquals(0, posts)
    }

    @Test
    fun neverSendsForAnotherDay() {
        val result = client.submit("A1B2C3", today.minusDays(1), mapOf(Subject.PARAGRAF to 20))
        assertEquals(SubmitResult.WrongDate(today), result)
        assertEquals(0, posts)
    }

    @Test
    fun unverifiedSaveIsAnError() {
        ignorePosts = true
        assertThrows(SiteException::class.java) { client.submit("A1B2C3", today, mapOf(Subject.PARAGRAF to 20)) }
    }

    @Test
    fun wrongPasswordFails() {
        assertThrows(LoginException::class.java) { client.login("1", "yanlis") }
    }

    @Test
    fun unknownPageAfterLoginIsNotAWrongPassword() {
        assertThrows(SiteChangedException::class.java) { client.login("1", "baska") }
    }

    @Test
    fun inspectionReportsEveryCaseWithoutSending() {
        assertEquals(Inspection.Ready, client.inspect("1", "dogru", today))
        assertTrue(client.inspect("1", "dogru", today.plusDays(1)) is Inspection.Changed)
        assertTrue(client.inspect("1", "yanlis", today) is Inspection.BadLogin)
        broken = true
        assertTrue(client.inspect("1", "dogru", today) is Inspection.Changed)
        broken = false
        down = true
        assertTrue(client.inspect("1", "dogru", today) is Inspection.Unreachable)
        down = false
        stored["paragraph"] = "20"
        assertEquals(20, (client.inspect("1", "dogru", today) as Inspection.Recorded).values[Subject.PARAGRAF])
        assertEquals(0, posts)
    }

    @Test
    fun retriesUntilHalfAnHourBeforeEntry() {
        val now = ZonedDateTime.parse("2026-12-17T21:00:00+03:00")
        assertEquals(now.plusMinutes(15), nextInspection(now, now.plusMinutes(120)))
        assertEquals(now.plusMinutes(15), nextInspection(now, now.plusMinutes(45)))
        assertEquals(null, nextInspection(now, now.plusMinutes(44)))
    }

    @Test
    fun readsHistory() {
        val day = client.fetchDaily("A1B2C3").history.single()
        assertEquals(LocalDate.of(2026, 12, 16), day.date)
        assertEquals(mapOf(Subject.PARAGRAF to 20, Subject.TYT_FIZIK to 9, Subject.AYT_FIZIK to 34), day.values)
    }
}
