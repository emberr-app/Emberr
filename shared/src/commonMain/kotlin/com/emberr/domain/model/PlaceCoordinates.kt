package com.emberr.domain.model

import kotlinx.serialization.Serializable

@Serializable
data class PlaceCoordinates(
    val latitude: Double,
    val longitude: Double
)

fun placeCoordinatesOrNull(latitude: Double?, longitude: Double?): PlaceCoordinates? =
    if (latitude != null && longitude != null) PlaceCoordinates(latitude, longitude) else null
