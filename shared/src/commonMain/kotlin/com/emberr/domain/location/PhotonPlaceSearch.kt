// Looks up places and addresses with the free Photon service.
package com.emberr.domain.location

import androidx.compose.ui.text.intl.Locale
import com.emberr.domain.util.network.RequestSpacing
import com.emberr.domain.util.system.appVersionName
import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeMark
import kotlin.time.TimeSource

private const val PHOTON_ADDRESS = "https://photon.komoot.io"
private const val CONNECT_TIMEOUT_MILLIS = 5_000L
private const val REQUEST_TIMEOUT_MILLIS = 8_000L
private const val MOST_SUGGESTIONS = 5
private const val MOST_REMEMBERED_ANSWERS = 30
private const val FAILURES_BEFORE_PAUSE = 3
private val shortestTimeBetweenRequests = 1.seconds
private val pauseAfterTrouble = 1.minutes
private val languagesPhotonSupports = setOf("en", "de", "fr", "it")

data class PlaceSuggestion(
    val name: String,
    val address: String,
    val latitude: Double,
    val longitude: Double
)

/** Asks Photon for places, spacing out requests and pausing after repeated trouble. */
class PhotonPlaceSearch(
    private val httpClient: HttpClient = HttpClient {
        expectSuccess = false
        install(HttpTimeout) {
            connectTimeoutMillis = CONNECT_TIMEOUT_MILLIS
            requestTimeoutMillis = REQUEST_TIMEOUT_MILLIS
        }
    },
    private val languageCode: () -> String = { Locale.current.language.lowercase() },
    private val appVersion: () -> String? = { appVersionName },
    private val timeSource: TimeSource = TimeSource.Monotonic
) {
    private val requestMutex = Mutex()
    private val requestSpacing = RequestSpacing(shortestTimeBetweenRequests, timeSource)
    private var pausedUntil: TimeMark? = null
    private var failuresInARow = 0
    private val rememberedAnswers = LinkedHashMap<String, List<PlaceSuggestion>>()

    suspend fun search(text: String): List<PlaceSuggestion>? {
        val query = text.trim()
        if (query.isEmpty()) return emptyList()
        val language = photonLanguage()
        return askPhoton("search:$language:${query.lowercase()}") {
            httpClient.get("$PHOTON_ADDRESS/api/") {
                parameter("q", query)
                parameter("limit", MOST_SUGGESTIONS)
                language?.let { parameter("lang", it) }
                header(HttpHeaders.UserAgent, userAgent())
            }
        }
    }

    suspend fun placeAt(latitude: Double, longitude: Double): PlaceSuggestion? {
        val language = photonLanguage()
        return askPhoton("place:$language:$latitude,$longitude") {
            httpClient.get("$PHOTON_ADDRESS/reverse") {
                parameter("lat", latitude)
                parameter("lon", longitude)
                parameter("limit", 1)
                language?.let { parameter("lang", it) }
                header(HttpHeaders.UserAgent, userAgent())
            }
        }?.firstOrNull()
    }

    /** Returns the remembered answer or sends the request; null means Photon could not answer. */
    private suspend fun askPhoton(answerKey: String, request: suspend () -> HttpResponse): List<PlaceSuggestion>? =
        requestMutex.withLock {
            rememberedAnswers.remove(answerKey)?.let { answer ->
                rememberedAnswers[answerKey] = answer
                return@withLock answer
            }
            if (pausedUntil?.hasNotPassedNow() == true) return@withLock null
            requestSpacing.waitForTurn()

            try {
                val response = request()
                if (response.status == HttpStatusCode.TooManyRequests) {
                    pauseFor(pauseAfterTrouble)
                    return@withLock null
                }
                if (!response.status.isSuccess()) {
                    countFailure()
                    return@withLock null
                }
                val replyText = response.bodyAsText()
                val places = withContext(Dispatchers.Default) { PhotonReplyReader.placesFrom(replyText) }
                failuresInARow = 0
                saveAnswer(answerKey, places)
                places
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Exception) {
                countFailure()
                null
            }
        }

    private fun countFailure() {
        failuresInARow += 1
        if (failuresInARow >= FAILURES_BEFORE_PAUSE) pauseFor(pauseAfterTrouble)
    }

    private fun pauseFor(duration: Duration) {
        pausedUntil = timeSource.markNow() + duration
        failuresInARow = 0
    }

    private fun saveAnswer(answerKey: String, places: List<PlaceSuggestion>) {
        rememberedAnswers[answerKey] = places
        while (rememberedAnswers.size > MOST_REMEMBERED_ANSWERS) rememberedAnswers.remove(rememberedAnswers.keys.first())
    }

    private fun photonLanguage(): String? = languageCode().takeIf { it in languagesPhotonSupports }

    private fun userAgent(): String {
        val appName = appVersion()?.let { version -> "Emberr/$version" } ?: "Emberr"
        return "$appName (+https://emberr.app)"
    }
}
