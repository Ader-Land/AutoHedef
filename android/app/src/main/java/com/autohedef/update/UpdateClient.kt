package com.autohedef.update

import com.autohedef.site.SiteException
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

/** GitHub'daki bir sürüm. [sha256] dosyanın onaltılık özeti, [notes] düz metne çevrilmiş sürüm notu. */
data class Release(val version: String, val url: String, val sha256: String, val notes: String = "")

/** Sürüm notundaki Markdown işaretlerini ayıklar. */
fun plainNotes(markdown: String): String = markdown.lines().joinToString("\n") { line ->
    line.trim().replace(Regex("^#+\\s*"), "").replace(Regex("^[-*]\\s+"), "• ")
        .replace("**", "").replace("`", "").replace(Regex("\\[([^\\]]+)]\\([^)]+\\)"), "$1")
}.replace(Regex("\\n{3,}"), "\n\n").trim()

/** "Sonra" denen sürüm bir gün boyunca yeniden sorulmaz; daha yeni sürüm hemen sorulur. */
fun shouldPrompt(version: String, snoozedVersion: String?, snoozedAt: Long, now: Long): Boolean =
    version != snoozedVersion || now - snoozedAt !in 0 until 24 * 60 * 60 * 1000L

private fun parts(version: String): List<Int>? =
    version.trim().removePrefix("v").split(".").map { it.toIntOrNull() ?: return null }

/** "v2.1.0" gibi sürümleri sayı sayı karşılaştırır; okunamayan sürüm yeni sayılmaz. */
fun isNewer(candidate: String, current: String): Boolean {
    val new = parts(candidate) ?: return false
    val old = parts(current) ?: return false
    for (i in 0 until maxOf(new.size, old.size)) {
        val difference = new.getOrElse(i) { 0 } - old.getOrElse(i) { 0 }
        if (difference != 0) return difference > 0
    }
    return false
}

class UpdateClient(baseUrl: String = "https://api.github.com/repos/Ader-Land/AutoHedef/") {
    private val base = baseUrl.toHttpUrl()
    private val http = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        // HTTPS'ten düz HTTP'ye yönlendirme izlenmez.
        .followSslRedirects(false)
        .build()

    private fun allowed(url: HttpUrl) = url.isHttps || (!base.isHttps && url.host == base.host)

    fun latest(): Release {
        val request = Request.Builder().url(base.resolve("releases/latest")!!)
            .header("Accept", "application/vnd.github+json").build()
        val body = http.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw SiteException("Sürüm bilgisi alınamadı (HTTP ${response.code}).")
            response.body!!.string()
        }
        val json = JSONObject(body)
        val assets = json.getJSONArray("assets")
        val apk = (0 until assets.length()).map { assets.getJSONObject(it) }
            .firstOrNull { it.getString("name").endsWith(".apk") }
            ?: throw SiteException("Yayınlanan sürümde APK dosyası yok.")
        val digest = apk.optString("digest")
        if (!digest.startsWith("sha256:")) throw SiteException("Yayınlanan dosyanın özeti yok; güncellenemiyor.")
        return Release(
            version = json.getString("tag_name").removePrefix("v"),
            url = apk.getString("browser_download_url"),
            sha256 = digest.removePrefix("sha256:"),
            notes = plainNotes(json.optString("body")),
        )
    }

    /** Dosyayı indirir ve özetini doğrular; uymazsa siler. */
    fun download(release: Release, target: File, progress: (Float) -> Unit) {
        val url = release.url.toHttpUrlOrNull()?.takeIf(::allowed)
            ?: throw SiteException("İndirme adresi güvenli değil.")
        val hash = MessageDigest.getInstance("SHA-256")
        http.newCall(Request.Builder().url(url).build()).execute().use { response ->
            if (!response.isSuccessful) throw SiteException("İndirilemedi (HTTP ${response.code}).")
            val body = response.body!!
            val total = body.contentLength()
            var done = 0L
            var shown = 0
            body.byteStream().use { input ->
                target.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        output.write(buffer, 0, count)
                        hash.update(buffer, 0, count)
                        done += count
                        val percent = if (total > 0) (done * 100 / total).toInt() else 0
                        if (percent != shown) {
                            shown = percent
                            progress(percent / 100f)
                        }
                    }
                }
            }
        }
        val actual = hash.digest().joinToString("") { "%02x".format(it) }
        if (!actual.equals(release.sha256, ignoreCase = true)) {
            target.delete()
            throw SiteException("İndirilen dosya bozuk. Tekrar dene.")
        }
    }
}
