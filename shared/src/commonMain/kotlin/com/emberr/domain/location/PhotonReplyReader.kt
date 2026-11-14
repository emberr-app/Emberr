package com.emberr.domain.location

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

private val countriesWithHouseNumberFirst = setOf("US", "GB", "IE", "FR", "CA", "AU", "NZ")

@Serializable
internal data class PhotonReply(val features: List<PhotonFeature> = emptyList())

@Serializable
internal data class PhotonFeature(
    val geometry: PhotonGeometry? = null,
    val properties: PhotonProperties = PhotonProperties()
)

@Serializable
internal data class PhotonGeometry(val coordinates: List<Double> = emptyList())

@Serializable
internal data class PhotonProperties(
    val name: String? = null,
    val housenumber: String? = null,
    val street: String? = null,
    val city: String? = null,
    val country: String? = null,
    val countrycode: String? = null
)

internal object PhotonReplyReader {

    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
    }

    fun placesFrom(replyText: String): List<PlaceSuggestion> =
        json.decodeFromString<PhotonReply>(replyText).features
            .mapNotNull { feature -> feature.toPlaceSuggestion() }
            .distinctBy { place -> place.name to place.address }

    private fun PhotonFeature.toPlaceSuggestion(): PlaceSuggestion? {
        val longitude = geometry?.coordinates?.getOrNull(0) ?: return null
        val latitude = geometry.coordinates.getOrNull(1) ?: return null
        val streetLine = properties.streetLine()
        val name = properties.name?.trim()?.takeIf { it.isNotEmpty() } ?: streetLine ?: return null
        val address = listOfNotNull(streetLine, properties.city, properties.country)
            .map { it.trim() }
            .filter { it.isNotEmpty() && it != name }
            .distinct()
            .joinToString(", ")
        return PlaceSuggestion(name = name, address = address, latitude = latitude, longitude = longitude)
    }

    private fun PhotonProperties.streetLine(): String? {
        val street = street?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val houseNumber = housenumber?.trim()?.takeIf { it.isNotEmpty() } ?: return street
        return if (countrycode?.uppercase() in countriesWithHouseNumberFirst) "$houseNumber $street" else "$street $houseNumber"
    }
}
