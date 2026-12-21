package com.autohedef.ui

import com.autohedef.site.SiteException
import java.io.IOException
import java.io.InterruptedIOException
import java.net.ConnectException
import java.net.UnknownHostException
import javax.net.ssl.SSLException

private const val OFFLINE = "İnternet bağlantısı yok. Bağlantını kontrol edip tekrar dene."
private const val TIMEOUT = "Site yanıt vermedi. Biraz sonra tekrar dene."
private const val SECURITY = "Siteyle güvenli bağlantı kurulamadı. Telefonun tarih ve saatini kontrol et."
private const val CONNECTION = "Siteye bağlanılamadı. İnternetini kontrol edip tekrar dene."
private const val UNKNOWN = "Beklenmeyen bir sorun oldu. Tekrar dene."

fun errorText(error: Throwable): String = when (error) {
    is SiteException -> error.message ?: UNKNOWN
    is UnknownHostException -> OFFLINE
    is InterruptedIOException -> TIMEOUT
    is SSLException -> SECURITY
    is ConnectException, is IOException -> CONNECTION
    else -> UNKNOWN
}

/** Arka planda saklanan metinler ağ kütüphanesinin İngilizce mesajını içerebilir. */
fun readableMessage(message: String): String {
    val technical = listOf(
        "Unable to resolve host" to OFFLINE,
        "timeout" to TIMEOUT,
        "timed out" to TIMEOUT,
        "Failed to connect" to CONNECTION,
        "Connection reset" to CONNECTION,
        "Software caused connection abort" to CONNECTION,
        "unexpected end of stream" to CONNECTION,
        "SSL" to SECURITY,
        "Chain validation" to SECURITY,
    )
    val match = technical.firstOrNull { message.contains(it.first, ignoreCase = true) } ?: return message
    // "22.12.2026: <hata>" biçimindeki tarihi koru.
    val date = Regex("^\\d{2}\\.\\d{2}\\.\\d{4}: ").find(message)?.value ?: ""
    return date + match.second
}
