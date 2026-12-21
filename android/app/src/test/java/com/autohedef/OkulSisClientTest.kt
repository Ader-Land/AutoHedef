package com.autohedef

import com.autohedef.site.LoginException
import com.autohedef.site.OkulSisClient
import com.autohedef.site.SessionExpiredException
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import java.time.LocalDate

class OkulSisClientTest {
    private val server = MockWebServer()
    private var loggedIn = false
    private var postedBody = ""
    private lateinit var client: OkulSisClient

    private fun html(body: String) = MockResponse().setHeader("Content-Type", "text/html; charset=utf-8").setBody(body)

    private val list = """<form><input type="hidden" name="__VIEWSTATE" value="V"><input type="hidden" name="__EVENTTARGET" value="">
        <a class="split-item" href="javascript:__doPostBack('ctl01${'$'}rpt${'$'}ctl00','')"><span class="split-item-main">
        <span class="split-item-title">Duyuru</span><span class="split-item-sub">FİZİK ETÜT · OGRETMEN · Teslim: 26.12.2026</span></span>
        <span class="badge">Görüldü</span></a><div class="split-detail"></div></form>"""

    private val detail = """<div id="ctl01_pnlDetay"><div><div class="k">Ödev Tipi</div><div class="v">Performans</div></div>
        <div><div class="k">Veriliş / Teslim</div><div class="v">19.12.2026 → <b>26.12.2026</b></div></div>
        <div class="spanel"><div class="spanel-b"><p>Birinci satır<br>ikinci satır</p>
        <div class="chips"><a href="/x">soru.pdf</a></div></div></div></div>"""

    @Before
    fun start() {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.path!!
                return when {
                    path == "/Login.aspx/CheckCrediantals" -> {
                        loggedIn = "\"passWord\":\"dogru\"" in request.body.readUtf8()
                        MockResponse().setHeader("Content-Type", "application/json")
                            .setBody("""{"d":"{ login: '$loggedIn', redirectPage: '_GNL/Container.aspx' }"}""")
                    }
                    path.startsWith("/_OGR/") && !loggedIn ->
                        MockResponse().setResponseCode(302).setHeader("Location", "/login.aspx")
                    path.startsWith("/_OGR/") && request.method == "POST" -> {
                        postedBody = request.body.readUtf8()
                        html(detail)
                    }
                    path.startsWith("/_OGR/") -> html(list)
                    else -> html("<input id=\"txtPass\">")
                }
            }
        }
        server.start()
        client = OkulSisClient(server.url("/").toString())
    }

    @After
    fun stop() = server.shutdown()

    @Test
    fun readsListAfterLogin() {
        client.login("x", "dogru")
        val item = client.list().single()
        assertEquals("Duyuru", item.title)
        assertEquals("FİZİK ETÜT", item.course)
        assertEquals("OGRETMEN", item.teacher)
        assertEquals(LocalDate.of(2026, 12, 26), item.due)
        assertEquals("Görüldü", item.school)
    }

    @Test
    fun readsDetailWithOnlyAPostBack() {
        client.login("x", "dogru")
        val result = client.detail("Duyuru", "FİZİK ETÜT", "OGRETMEN", LocalDate.of(2026, 12, 26))
        assertEquals("Performans", result.type)
        assertEquals("19.12.2026", result.given)
        assertEquals("Birinci satır\nikinci satır", result.body)
        assertEquals(listOf("soru.pdf"), result.attachments)
        assertEquals("__VIEWSTATE=V&__EVENTTARGET=ctl01%24rpt%24ctl00", postedBody)
    }

    @Test
    fun wrongPasswordAndExpiredSessionAreDistinct() {
        assertThrows(LoginException::class.java) { client.login("x", "yanlis") }
        assertThrows(SessionExpiredException::class.java) { client.list() }
    }
}
