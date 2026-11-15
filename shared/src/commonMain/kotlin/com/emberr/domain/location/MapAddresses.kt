package com.emberr.domain.location

import com.emberr.domain.model.PlaceCoordinates
import com.emberr.domain.model.coordinateText
import io.ktor.http.encodeURLQueryComponent

private const val OPEN_STREET_MAP_ADDRESS = "https://www.openstreetmap.org"
private const val OPEN_STREET_MAP_ZOOM = 17

object MapAddresses {

    fun addressesToTry(location: String, coordinates: PlaceCoordinates?, isDesktop: Boolean): List<String> {
        val text = location.trim()
        if (text.startsWith("https://", ignoreCase = true) || text.startsWith("http://", ignoreCase = true)) return listOf(text)
        val openStreetMap = openStreetMapAddress(text, coordinates)
        return if (isDesktop) listOf(openStreetMap) else listOf(geoAddress(text, coordinates), openStreetMap)
    }

    private fun geoAddress(text: String, coordinates: PlaceCoordinates?): String =
        if (coordinates == null) {
            "geo:0,0?q=${text.encodeURLQueryComponent(encodeFull = true)}"
        } else {
            val point = "${coordinateText(coordinates.latitude)},${coordinateText(coordinates.longitude)}"
            "geo:$point?q=$point(${text.encodeURLQueryComponent(encodeFull = true)})"
        }

    private fun openStreetMapAddress(text: String, coordinates: PlaceCoordinates?): String =
        if (coordinates == null) {
            "$OPEN_STREET_MAP_ADDRESS/search?query=${text.encodeURLQueryComponent(encodeFull = true)}"
        } else {
            val latitude = coordinateText(coordinates.latitude)
            val longitude = coordinateText(coordinates.longitude)
            "$OPEN_STREET_MAP_ADDRESS/?mlat=$latitude&mlon=$longitude#map=$OPEN_STREET_MAP_ZOOM/$latitude/$longitude"
        }
}
