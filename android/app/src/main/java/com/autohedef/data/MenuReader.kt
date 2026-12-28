package com.autohedef.data

import android.content.Context
import android.net.Uri
import com.autohedef.domain.Menu
import com.autohedef.domain.MenuParser
import com.autohedef.domain.TextCell
import com.autohedef.site.SiteException
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import com.tom_roush.pdfbox.text.TextPosition
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.defaultPort
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okio.buffer
import okio.source
import java.util.concurrent.TimeUnit

/** Paylaşılan menü: bir bağlantı ya da PDF dosyası. */
sealed interface MenuSource {
    data class Link(val text: String) : MenuSource
    data class File(val uri: Uri) : MenuSource
}

/**
 * Yalnız OkulSis'in yemek listesi dosyaları indirilir; başka adres null döner. OkulSis bağlantıyı http ile
 * açar, indirme her zaman https ile yapılır.
 */
fun menuUrl(text: String): HttpUrl? = Regex("https?://\\S+").find(text)?.value?.toHttpUrlOrNull()?.takeIf {
    it.host == "mobilapi.okulsis.net" && it.port == defaultPort(it.scheme) &&
        it.encodedPath.startsWith("/dosyalar/yemekListeleri/") && it.encodedPath.endsWith(".pdf", ignoreCase = true)
}?.newBuilder()?.scheme("https")?.port(443)?.build()

/** Ağ ve dosya işlemi yapar; ana iş parçacığında çağrılmamalı. */
object MenuReader {
    private const val LIMIT = 5L * 1024 * 1024

    private val http = OkHttpClient.Builder().followRedirects(false).callTimeout(60, TimeUnit.SECONDS).build()

    fun read(context: Context, source: MenuSource): Menu {
        val bytes = when (source) {
            is MenuSource.Link -> download(source.text)
            is MenuSource.File -> open(context, source.uri)
        }
        PDFBoxResourceLoader.init(context.applicationContext)
        // Bozuk dosyada kütüphane Error da fırlatabilir.
        val cells = try {
            cells(bytes)
        } catch (e: Throwable) {
            throw SiteException("Bu dosya PDF olarak açılamadı.")
        }
        return MenuParser.parse(cells)
            ?: throw SiteException("Menü okunamadı. Dosya yemek listesi olmayabilir ya da düzeni değişmiş olabilir.")
    }

    private fun download(text: String): ByteArray {
        val url = menuUrl(text) ?: throw SiteException("Bu bağlantı OkulSis yemek listesi değil.")
        return http.newCall(Request.Builder().url(url).build()).execute().use { response ->
            if (!response.isSuccessful) throw SiteException("Menü indirilemedi (HTTP ${response.code}).")
            limited(response.body!!.source())
        }
    }

    private fun open(context: Context, uri: Uri): ByteArray =
        (context.contentResolver.openInputStream(uri) ?: throw SiteException("Dosya açılamadı."))
            .use { limited(it.source().buffer()) }

    private fun limited(source: okio.BufferedSource): ByteArray {
        if (source.request(LIMIT + 1)) throw SiteException("Dosya çok büyük; yemek listesi olmayabilir.")
        return source.readByteArray()
    }

    private fun cells(bytes: ByteArray): List<TextCell> = PDDocument.load(bytes).use { document ->
        val cells = mutableListOf<TextCell>()
        val stripper = object : PDFTextStripper() {
            override fun writeString(text: String, positions: List<TextPosition>) {
                val first = positions.firstOrNull() ?: return
                val last = positions.last()
                cells += TextCell(first.xDirAdj, last.xDirAdj + last.widthDirAdj, first.yDirAdj, text)
            }
        }
        stripper.sortByPosition = true
        stripper.startPage = 1
        stripper.endPage = 1
        stripper.getText(document)
        cells
    }
}
