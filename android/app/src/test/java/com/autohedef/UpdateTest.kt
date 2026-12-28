package com.autohedef

import com.autohedef.site.SiteException
import com.autohedef.ui.nav.Tab
import com.autohedef.ui.nav.tabsFor
import com.autohedef.update.Release
import com.autohedef.update.UpdateClient
import com.autohedef.update.isNewer
import com.autohedef.update.plainNotes
import com.autohedef.update.shouldPrompt
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okio.Buffer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.security.MessageDigest

class UpdateTest {
    private val server = MockWebServer()
    private lateinit var client: UpdateClient

    @Before
    fun start() {
        server.start()
        client = UpdateClient(server.url("/repo/").toString())
    }

    @After
    fun stop() = server.shutdown()

    private fun release(digest: String?, asset: String = "AutoHedef-9.0.apk") = MockResponse().setBody(
        """{"tag_name":"v9.0","assets":[{"name":"$asset","browser_download_url":"${server.url("/a.apk")}"
        ${digest?.let { ""","digest":"$it"""" }.orEmpty()}}]}""",
    )

    private fun sha256(text: String) =
        MessageDigest.getInstance("SHA-256").digest(text.toByteArray()).joinToString("") { "%02x".format(it) }

    @Test
    fun comparesVersionsByNumber() {
        assertTrue(isNewer("v2.10.0", "2.9"))
        assertTrue(isNewer("2.0.1", "2.0"))
        assertFalse(isNewer("v2.1", "2.1.0"))
        assertFalse(isNewer("2.0", "2.1.0"))
        assertFalse(isNewer("beta", "2.1.0"))
    }

    @Test
    fun asksAgainAfterADayOrForANewerVersion() {
        val day = 24 * 60 * 60 * 1000L
        assertTrue(shouldPrompt("2.3", null, 0, day))
        assertFalse(shouldPrompt("2.3", "2.3", day, day + 1000))
        assertTrue(shouldPrompt("2.3", "2.3", day, 2 * day))
        assertTrue(shouldPrompt("2.4", "2.3", day, day + 1000))
    }

    @Test
    fun releaseNotesBecomePlainText() {
        assertEquals(
            "Yeni\n• Yarın: dersler\n\nAyrıntı",
            plainNotes("**Yeni**\r\n- **Yarın:** dersler\r\n\r\n\r\n\r\n[Ayrıntı](https://example.invalid)"),
        )
    }

    @Test
    fun readsLatestRelease() {
        server.enqueue(release("sha256:abc"))
        val release = client.latest()
        assertEquals("9.0", release.version)
        assertEquals("abc", release.sha256)
        assertEquals("/repo/releases/latest", server.takeRequest().path)
    }

    @Test
    fun refusesReleaseWithoutApkOrDigest() {
        server.enqueue(release(null))
        assertThrows(SiteException::class.java) { client.latest() }
        server.enqueue(release("sha256:abc", asset = "notes.txt"))
        assertThrows(SiteException::class.java) { client.latest() }
    }

    @Test
    fun keepsDownloadOnlyWhenDigestMatches() {
        val file = File.createTempFile("update", ".apk").apply { deleteOnExit() }
        server.enqueue(MockResponse().setBody(Buffer().writeUtf8("apk")))
        client.download(Release("9.0", server.url("/a.apk").toString(), sha256("apk")), file) {}
        assertEquals("apk", file.readText())

        server.enqueue(MockResponse().setBody("bozuk"))
        assertThrows(SiteException::class.java) {
            client.download(Release("9.0", server.url("/a.apk").toString(), sha256("apk")), file) {}
        }
        assertFalse(file.exists())
    }

    @Test
    fun refusesPlainHttpFromAnotherHost() {
        val file = File.createTempFile("update", ".apk").apply { deleteOnExit() }
        assertThrows(SiteException::class.java) {
            client.download(Release("9.0", "http://example.invalid/a.apk", "00"), file) {}
        }
    }

    @Test
    fun showsOnlyConnectedSections() {
        assertEquals(listOf(Tab.TODAY, Tab.SETTINGS), tabsFor(hedef = true, school = false))
        assertEquals(listOf(Tab.TOMORROW, Tab.HOMEWORK, Tab.SETTINGS), tabsFor(hedef = false, school = true))
        assertEquals(listOf(Tab.TODAY, Tab.TOMORROW, Tab.HOMEWORK, Tab.SETTINGS), tabsFor(hedef = true, school = true))
    }
}
