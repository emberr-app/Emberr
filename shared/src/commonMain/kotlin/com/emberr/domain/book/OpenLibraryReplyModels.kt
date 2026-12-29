// The parts of Open Library's replies that the app reads.
package com.emberr.domain.book

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

/** The reply to a book search. */
@Serializable
internal data class OpenLibrarySearchReply(val docs: List<OpenLibraryBook> = emptyList())

/** The reply that lists this week's popular books; its books miss their pages, genres and rating. */
@Serializable
internal data class OpenLibraryTrendingReply(val works: List<OpenLibraryBook> = emptyList())

/** One book in a search reply. */
@Serializable
internal data class OpenLibraryBook(
    val key: String = "",
    val title: String = "",
    val subtitle: String = "",
    @SerialName("author_name") val authorNames: List<String> = emptyList(),
    @SerialName("author_key") val authorIds: List<String> = emptyList(),
    @SerialName("first_publish_year") val firstPublishYear: Int? = null,
    @SerialName("number_of_pages_median") val pageCount: Int? = null,
    @SerialName("cover_i") val coverId: Long? = null,
    @SerialName("subject") val subjects: List<String> = emptyList(),
    @SerialName("ratings_average") val averageRating: Double? = null,
    @SerialName("ratings_count") val ratingCount: Int = 0,
    @SerialName("series_key") val seriesIds: List<String> = emptyList(),
    @SerialName("series_name") val seriesNames: List<String> = emptyList(),
    @SerialName("series_position") val seriesNumbers: List<String> = emptyList()
)

/** The page of one book; its description is either plain text or an object with the text in "value". */
@Serializable
internal data class OpenLibraryWork(val description: JsonElement? = null)

/** The page of one author; the biography comes in the same two shapes as a description. */
@Serializable
internal data class OpenLibraryAuthor(
    val name: String = "",
    val bio: JsonElement? = null,
    @SerialName("birth_date") val birthDate: String = "",
    @SerialName("death_date") val deathDate: String = "",
    val photos: List<Long> = emptyList()
)
