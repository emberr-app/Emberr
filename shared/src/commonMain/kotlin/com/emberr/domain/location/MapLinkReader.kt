package com.emberr.domain.location

import com.emberr.domain.model.PlaceCoordinates
import io.ktor.http.Url
import io.ktor.http.decodeURLQueryComponent

sealed interface MapLink {
    data class Place(val name: String?, val coordinates: PlaceCoordinates?) : MapLink
    data class ShortLink(val address: String) : MapLink
}

object MapLinkReader {

    private val coordinatePairPattern = Regex("""^\s*(-?\d{1,3}(?:\.\d+)?)\s*,\s*(-?\d{1,3}(?:\.\d+)?)\s*$""")
    private val googleExactPlacePattern = Regex("""!3d(-?\d{1,3}\.\d+)!4d(-?\d{1,3}\.\d+)""")
    private val googleMapCenterPattern = Regex("""@(-?\d{1,3}\.\d+),(-?\d{1,3}\.\d+)""")
    private val geoLabelPattern = Regex("""^(-?\d{1,3}(?:\.\d+)?)\s*,\s*(-?\d{1,3}(?:\.\d+)?)\s*\((.*)\)\s*$""")
    private val googleHostPattern = Regex("""^(www\.|maps\.)?google\.[a-z.]+$""")

    fun read(text: String): MapLink? {
        val trimmed = text.trim()
        if (trimmed.isEmpty() || trimmed.any { it.isWhitespace() }) return null
        if (trimmed.startsWith("geo:", ignoreCase = true)) return readGeoLink(trimmed.substring(4))
        if (!trimmed.startsWith("https://", ignoreCase = true) && !trimmed.startsWith("http://", ignoreCase = true)) return null

        val url = runCatching { Url(trimmed) }.getOrNull() ?: return null
        val host = url.host.lowercase()
        return when {
            host == "maps.app.goo.gl" || (host == "goo.gl" && url.encodedPath.startsWith("/maps")) -> MapLink.ShortLink(trimmed)
            googleHostPattern.matches(host) && (host.startsWith("maps.") || url.encodedPath.startsWith("/maps")) -> readGoogleLink(url)
            host == "maps.apple.com" -> readAppleLink(url)
            host == "openstreetmap.org" || host == "www.openstreetmap.org" -> readOpenStreetMapLink(url)
            else -> null
        }
    }

    fun coordinatesFrom(text: String): PlaceCoordinates? {
        val match = coordinatePairPattern.matchEntire(text) ?: return null
        return validCoordinates(match.groupValues[1], match.groupValues[2])
    }

    private fun readGoogleLink(url: Url): MapLink? {
        val pathSegments = url.encodedPath.split("/").filter { it.isNotEmpty() }
        val keywordIndex = pathSegments.indexOfFirst { it == "place" || it == "search" }
        val namedSegment = pathSegments.getOrNull(keywordIndex + 1)
            ?.takeIf { keywordIndex >= 0 && !it.startsWith("@") }
            ?.decodeURLQueryComponent(plusIsSpace = true)
        val queryText = url.parameters["q"] ?: url.parameters["query"]

        val coordinates = googleExactPlacePattern.find(url.encodedPath)?.let { validCoordinates(it.groupValues[1], it.groupValues[2]) }
            ?: namedSegment?.let(::coordinatesFrom)
            ?: queryText?.let(::coordinatesFrom)
            ?: googleMapCenterPattern.find(url.encodedPath)?.let { validCoordinates(it.groupValues[1], it.groupValues[2]) }
        val name = listOfNotNull(namedSegment, queryText).firstOrNull { it.isNotBlank() && coordinatesFrom(it) == null }
        return placeOrNull(name, coordinates)
    }

    private fun readAppleLink(url: Url): MapLink? {
        val name = listOf("name", "q", "address").firstNotNullOfOrNull { key ->
            url.parameters[key]?.takeIf { it.isNotBlank() && coordinatesFrom(it) == null }
        }
        val coordinates = listOf("coordinate", "ll", "sll").firstNotNullOfOrNull { key -> url.parameters[key]?.let(::coordinatesFrom) }
        return placeOrNull(name, coordinates)
    }

    private fun readOpenStreetMapLink(url: Url): MapLink? {
        val markerLatitude = url.parameters["mlat"]
        val markerLongitude = url.parameters["mlon"]
        val coordinates = if (markerLatitude != null && markerLongitude != null) {
            validCoordinates(markerLatitude, markerLongitude)
        } else {
            url.fragment.removePrefix("map=").split("/").takeIf { it.size == 3 }?.let { validCoordinates(it[1], it[2]) }
        }
        return placeOrNull(name = null, coordinates = coordinates)
    }

    private fun readGeoLink(rest: String): MapLink? {
        val pointPart = rest.substringBefore("?").substringBefore(";")
        val queryText = rest.substringAfter("?", "").split("&")
            .firstOrNull { it.startsWith("q=") }
            ?.removePrefix("q=")
            ?.decodeURLQueryComponent(plusIsSpace = true)

        val labelMatch = queryText?.let { geoLabelPattern.matchEntire(it) }
        val pointCoordinates = coordinatesFrom(pointPart)?.takeUnless { it.latitude == 0.0 && it.longitude == 0.0 }
        val coordinates = labelMatch?.let { validCoordinates(it.groupValues[1], it.groupValues[2]) }
            ?: queryText?.let(::coordinatesFrom)
            ?: pointCoordinates
        val name = labelMatch?.groupValues?.get(3)?.trim()?.takeIf { it.isNotEmpty() }
            ?: queryText?.takeIf { it.isNotBlank() && coordinatesFrom(it) == null }
        return placeOrNull(name, coordinates)
    }

    private fun placeOrNull(name: String?, coordinates: PlaceCoordinates?): MapLink.Place? =
        if (name == null && coordinates == null) null else MapLink.Place(name?.trim(), coordinates)

    private fun validCoordinates(latitudeText: String, longitudeText: String): PlaceCoordinates? {
        val latitude = latitudeText.toDoubleOrNull() ?: return null
        val longitude = longitudeText.toDoubleOrNull() ?: return null
        if (latitude !in -90.0..90.0 || longitude !in -180.0..180.0) return null
        return PlaceCoordinates(latitude, longitude)
    }
}
