package com.emberr.domain.model

import kotlinx.serialization.Serializable
import kotlin.math.abs
import kotlin.math.round

private const val COORDINATE_DECIMAL_PLACES = 5
private const val COORDINATE_SCALE = 100_000L

@Serializable
data class PlaceCoordinates(
    val latitude: Double,
    val longitude: Double
)

fun placeCoordinatesOrNull(latitude: Double?, longitude: Double?): PlaceCoordinates? =
    if (latitude != null && longitude != null) PlaceCoordinates(latitude, longitude) else null

fun coordinateText(value: Double): String {
    val scaledValue = round(abs(value) * COORDINATE_SCALE).toLong()
    val sign = if (value < 0 && scaledValue != 0L) "-" else ""
    val wholePart = scaledValue / COORDINATE_SCALE
    val decimalPart = (scaledValue % COORDINATE_SCALE).toString().padStart(COORDINATE_DECIMAL_PLACES, '0').trimEnd('0')
    return if (decimalPart.isEmpty()) "$sign$wholePart" else "$sign$wholePart.$decimalPart"
}
