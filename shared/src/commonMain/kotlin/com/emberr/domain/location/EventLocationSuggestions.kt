package com.emberr.domain.location

import com.emberr.data.local.prefs.SettingsManager
import com.emberr.data.local.room.entity.locationCoordinates
import com.emberr.domain.model.PlaceCoordinates
import com.emberr.domain.repository.NoteRepository
import com.emberr.domain.util.search.containsForSearch
import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.get
import io.ktor.http.HttpHeaders
import io.ktor.http.Url
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlin.math.round

private const val MOST_RECENT_CHOICES = 3
private const val SHORTEST_ONLINE_SEARCH = 3
private const val MOST_SHORT_LINK_HOPS = 3
private const val SHORT_LINK_TIMEOUT_MILLIS = 8_000L

data class LocationChoice(
    val text: String,
    val name: String,
    val address: String,
    val coordinates: PlaceCoordinates?,
    val isRecent: Boolean
)

class EventLocationSuggestions(
    private val noteRepository: NoteRepository,
    private val settingsManager: SettingsManager,
    private val placeSearch: PhotonPlaceSearch,
    private val shortLinkClient: HttpClient = HttpClient {
        followRedirects = false
        expectSuccess = false
        install(HttpTimeout) { requestTimeoutMillis = SHORT_LINK_TIMEOUT_MILLIS }
    }
) {

    val isOnlineSearchOnFlow: Flow<Boolean> = settingsManager.locationSuggestionsEnabledFlow

    fun isOnlineSearchOn(): Boolean = settingsManager.isLocationSuggestionsEnabled()

    suspend fun recentChoices(text: String): List<LocationChoice> {
        val query = text.trim()
        val tasks = try {
            noteRepository.getAllTasksFlow().first()
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Exception) {
            return emptyList()
        }
        return withContext(Dispatchers.Default) {
            tasks
                .filter { !it.location.isNullOrBlank() }
                .sortedByDescending { it.reminderTimestamp ?: 0L }
                .distinctBy { it.location.orEmpty().trim().lowercase() }
                .filter { task ->
                    val location = task.location.orEmpty().trim()
                    !location.equals(query, ignoreCase = true) && (query.isEmpty() || location.containsForSearch(query))
                }
                .take(MOST_RECENT_CHOICES)
                .map { task -> recentChoice(task.location.orEmpty().trim(), task.locationCoordinates()) }
        }
    }

    suspend fun onlineChoices(text: String): List<LocationChoice> {
        if (!settingsManager.isLocationSuggestionsEnabled() || text.trim().length < SHORTEST_ONLINE_SEARCH) return emptyList()
        return placeSearch.search(text).map { place -> place.toChoice() }
    }

    suspend fun choiceFromMapLink(text: String): LocationChoice? {
        val place = when (val link = MapLinkReader.read(text) ?: return null) {
            is MapLink.Place -> link
            is MapLink.ShortLink -> {
                if (!settingsManager.isLocationSuggestionsEnabled()) return null
                val fullAddress = fullAddressOfShortLink(link.address) ?: return null
                MapLinkReader.read(fullAddress) as? MapLink.Place ?: return null
            }
        }

        val coordinates = place.coordinates
        if (place.name != null) return LocationChoice(place.name, place.name, "", coordinates, isRecent = false)
        if (coordinates == null) return null

        val nearbyPlace = if (settingsManager.isLocationSuggestionsEnabled()) {
            placeSearch.placeAt(coordinates.latitude, coordinates.longitude)
        } else {
            null
        }
        if (nearbyPlace != null) return nearbyPlace.toChoice().copy(coordinates = coordinates)

        val coordinateText = "${roundedCoordinate(coordinates.latitude)}, ${roundedCoordinate(coordinates.longitude)}"
        return LocationChoice(coordinateText, coordinateText, "", coordinates, isRecent = false)
    }

    private suspend fun fullAddressOfShortLink(shortAddress: String): String? {
        var address = shortAddress
        repeat(MOST_SHORT_LINK_HOPS) {
            val response = try {
                shortLinkClient.get(address)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Exception) {
                return null
            }
            val nextAddress = response.headers[HttpHeaders.Location] ?: return null
            val nextUrl = runCatching { Url(nextAddress) }.getOrNull() ?: return null
            address = if (nextUrl.host == "consent.google.com") nextUrl.parameters["continue"] ?: return null else nextAddress
            if (MapLinkReader.read(address) is MapLink.Place) return address
        }
        return null
    }

    private fun recentChoice(text: String, coordinates: PlaceCoordinates?): LocationChoice =
        LocationChoice(
            text = text,
            name = text.substringBefore(", "),
            address = text.substringAfter(", ", ""),
            coordinates = coordinates,
            isRecent = true
        )

    private fun PlaceSuggestion.toChoice(): LocationChoice =
        LocationChoice(
            text = listOf(name, address).filter { it.isNotBlank() }.joinToString(", "),
            name = name,
            address = address,
            coordinates = PlaceCoordinates(latitude, longitude),
            isRecent = false
        )

    private fun roundedCoordinate(value: Double): String = (round(value * 100_000) / 100_000).toString()
}
