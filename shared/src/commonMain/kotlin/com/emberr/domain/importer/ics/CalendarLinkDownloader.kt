package com.emberr.domain.importer.ics

import com.emberr.domain.importer.TextFileDecoder
import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsChannel
import io.ktor.http.Url
import io.ktor.http.decodeURLPart
import io.ktor.http.isSuccess
import io.ktor.utils.io.readRemaining
import kotlinx.io.readByteArray

private const val CONNECT_TIMEOUT_MILLIS = 10_000L
private const val REQUEST_TIMEOUT_MILLIS = 60_000L
private const val SECURE_ADDRESS_START = "https://"
private val webcalPrefixes = listOf("webcals://", "webcal://")
private val webAddressPrefixes = listOf("https://", "http://")

class CalendarLinkNotUsableException : Exception("This is not a link to a calendar")

class CalendarDownloadFailedException(statusCode: Int) : Exception("The calendar link answered $statusCode")

class CalendarLinkDownloader(
    private val httpClient: HttpClient = HttpClient {
        expectSuccess = false
        install(HttpTimeout) {
            connectTimeoutMillis = CONNECT_TIMEOUT_MILLIS
            requestTimeoutMillis = REQUEST_TIMEOUT_MILLIS
        }
    }
) {

    suspend fun download(link: String): PickedCalendarFile {
        val address = webAddressOf(link) ?: throw CalendarLinkNotUsableException()
        val response = httpClient.get(address)
        if (!response.status.isSuccess()) throw CalendarDownloadFailedException(response.status.value)
        val bytes = response.bodyAsChannel().readRemaining(LARGEST_CALENDAR_FILE_BYTES + 1).readByteArray()
        if (bytes.size > LARGEST_CALENDAR_FILE_BYTES) throw CalendarFileTooLargeException()
        return PickedCalendarFile(name = fileNameOf(Url(address)), text = TextFileDecoder.decode(bytes))
    }

    private fun webAddressOf(link: String): String? {
        val trimmedLink = link.trim()
        if (trimmedLink.isEmpty() || trimmedLink.any { it.isWhitespace() }) return null
        val webcalPrefix = webcalPrefixes.firstOrNull { trimmedLink.startsWith(it, ignoreCase = true) }
        val address = when {
            webcalPrefix != null -> SECURE_ADDRESS_START + trimmedLink.substring(webcalPrefix.length)
            webAddressPrefixes.any { trimmedLink.startsWith(it, ignoreCase = true) } -> trimmedLink
            "://" in trimmedLink -> return null
            else -> SECURE_ADDRESS_START + trimmedLink
        }
        val url = runCatching { Url(address) }.getOrNull() ?: return null
        return address.takeIf { url.host.contains('.') }
    }

    private fun fileNameOf(url: Url): String {
        val lastPathPart = url.encodedPath.substringAfterLast('/').decodeURLPart()
        return lastPathPart.takeIf { it.endsWith(".ics", ignoreCase = true) } ?: url.host
    }
}
