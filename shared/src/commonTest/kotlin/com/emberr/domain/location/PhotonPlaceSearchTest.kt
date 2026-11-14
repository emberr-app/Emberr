package com.emberr.domain.location

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandler
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.Url
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PhotonPlaceSearchTest {

    private val jsonHeaders = headersOf(HttpHeaders.ContentType, "application/json")

    private val cafeAndHouseReply = """
        {"type":"FeatureCollection","features":[
          {"type":"Feature","geometry":{"type":"Point","coordinates":[13.3889,52.5170]},
           "properties":{"name":"Café Einstein","street":"Unter den Linden","housenumber":"42","city":"Berlin","country":"Germany","countrycode":"DE","osm_value":"cafe"}},
          {"type":"Feature","geometry":{"type":"Point","coordinates":[-0.1276,51.5072]},
           "properties":{"street":"High Street","housenumber":"12","city":"London","country":"United Kingdom","countrycode":"GB"}},
          {"type":"Feature","geometry":{"type":"Point","coordinates":[13.3889,52.5170]},
           "properties":{"name":"Café Einstein","street":"Unter den Linden","housenumber":"42","city":"Berlin","country":"Germany","countrycode":"DE"}}
        ]}
    """.trimIndent()

    private fun searchAnswering(languageCode: String = "en", handler: MockRequestHandler) =
        PhotonPlaceSearch(httpClient = HttpClient(MockEngine(handler)), languageCode = { languageCode })

    @Test
    fun readsNamesAddressesAndCoordinatesAndOnlySendsALanguagePhotonSupports() = runTest {
        var urlSent: Url? = null
        val search = searchAnswering(languageCode = "hi") { request ->
            urlSent = request.url
            respond(cafeAndHouseReply, HttpStatusCode.OK, jsonHeaders)
        }

        val places = search.search("  cafe  ")

        assertEquals(
            listOf(
                PlaceSuggestion("Café Einstein", "Unter den Linden 42, Berlin, Germany", latitude = 52.5170, longitude = 13.3889),
                PlaceSuggestion("12 High Street", "London, United Kingdom", latitude = 51.5072, longitude = -0.1276)
            ),
            places
        )
        assertEquals("cafe", urlSent?.parameters?.get("q"))
        assertEquals("5", urlSent?.parameters?.get("limit"))
        assertNull(urlSent?.parameters?.get("lang"))
    }

    @Test
    fun remembersAnswersAndStopsAskingForAMinuteAfterTooManyRequests() = runTest {
        val queriesSent = mutableListOf<String?>()
        val search = searchAnswering { request ->
            val query = request.url.parameters["q"]
            queriesSent += query
            if (query == "paris") respond("", HttpStatusCode.TooManyRequests) else respond(cafeAndHouseReply, HttpStatusCode.OK, jsonHeaders)
        }

        val firstBerlin = search.search("Berlin")
        val secondBerlin = search.search("berlin")
        val paris = search.search("paris")
        val rome = search.search("rome")

        assertEquals(firstBerlin, secondBerlin)
        assertTrue(paris.isEmpty())
        assertTrue(rome.isEmpty())
        assertEquals(listOf<String?>("Berlin", "paris"), queriesSent)
    }
}
