// The book and reading list blocks and how they are saved.
package com.emberr.domain.model

import androidx.compose.runtime.Immutable
import kotlinx.datetime.LocalDate
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** How far the user is with a book; the label is the English name used in exports and the AI index. */
@Serializable
enum class ReadingStatus(val label: String) {
    WANT_TO_READ("Want to read"),
    READING("Reading"),
    FINISHED("Finished")
}

/** What a reading list view can be sorted by, and which direction it starts in. */
@Serializable
enum class ReadingListSortKey(val sortsDescendingFirst: Boolean) {
    STATUS(false),
    YOUR_RATING(true),
    YEAR(true),
    PAGES(false),
    DATE_ADDED(true),
    AUTHOR(false),
    TITLE(false)
}

/** What a reading list view can be filtered by. */
@Serializable
enum class ReadingListFilterField {
    STATUS,
    GENRE,
    AUTHOR,
    YEAR,
    PAGES,
    YOUR_RATING,
    DATE_ADDED
}

/** One filter of a reading list view; only the values its condition needs are filled in. */
@Immutable
@Serializable
data class ReadingListFilter(
    val id: String,
    val field: ReadingListFilterField,
    val condition: WatchlistFilterCondition,
    val picks: List<String> = emptyList(),
    val date: LocalDate? = null,
    val endDate: LocalDate? = null,
    val number: Double? = null
)

/** One saved view of a reading list, with its own layout, sorting and filters. */
@Immutable
@Serializable
data class ReadingListViewSettings(
    val id: String,
    val name: String,
    val layout: WatchlistView,
    val sortKey: ReadingListSortKey = ReadingListSortKey.STATUS,
    val sortsDescending: Boolean = false,
    val filters: List<ReadingListFilter> = emptyList(),
    val loadLimit: Int = DEFAULT_WATCHLIST_LOAD_LIMIT
)

/** What Open Library knows about a book, saved so it shows offline; an empty description counts as final once isDescriptionLoaded is true. */
@Immutable
@Serializable
data class BookDetails(
    val openLibraryId: String,
    val title: String,
    val authors: List<String> = emptyList(),
    val firstPublishYear: Int? = null,
    val pageCount: Int? = null,
    val genres: List<String> = emptyList(),
    val description: String = "",
    val isDescriptionLoaded: Boolean = false,
    val openLibraryRating: Double? = null,
    val coverUrl: String? = null,
    val coverFilePath: String? = null,
    val subtitle: String = "",
    val seriesName: String? = null,
    val seriesNumber: String? = null,
    val openLibraryRatingCount: Int = 0,
    val mainAuthorId: String? = null,
    val mainAuthor: BookAuthor? = null
)

/** What Open Library knows about the first author of a book. */
@Immutable
@Serializable
data class BookAuthor(
    val name: String,
    val biography: String = "",
    val birthYear: Int? = null,
    val deathYear: Int? = null,
    val photoUrl: String? = null,
    val photoFilePath: String? = null
)

/** A book found by a search, with a small cover for the results list; it is never saved. */
@Immutable
data class BookSearchResult(
    val details: BookDetails,
    val smallCoverUrl: String? = null
)

/** One book with the user's reading status and rating; details stay empty until a book is chosen. */
@Immutable
@Serializable
@SerialName("book")
data class BookBlock(
    override val id: String,
    val details: BookDetails? = null,
    val readingStatus: ReadingStatus = ReadingStatus.WANT_TO_READ,
    val ratingHalfStars: Int? = null,
    val readingStateChangedAt: Long = 0L,
    val addedAt: Long = 0L,
    override val indentationLevel: Int = 0,
    override val isBold: Boolean = false,
    override val isItalic: Boolean = false,
    override val isStrikeThrough: Boolean = false,
    override val isUnderlined: Boolean = false,
    override val isHighlighted: Boolean = false,
    override val isDeleted: Boolean = false,
    override val isPinned: Boolean = false,
    override val updatedAt: Long = 0L
) : NoteBlock()

/** A list of books, kept as book blocks in the hidden note that readingListNoteId points to. */
@Immutable
@Serializable
@SerialName("reading_list")
data class ReadingListBlock(
    override val id: String,
    val readingListNoteId: String,
    val title: String = "Reading list",
    val views: List<ReadingListViewSettings> = emptyList(),
    override val indentationLevel: Int = 0,
    override val isBold: Boolean = false,
    override val isItalic: Boolean = false,
    override val isStrikeThrough: Boolean = false,
    override val isUnderlined: Boolean = false,
    override val isHighlighted: Boolean = false,
    override val isDeleted: Boolean = false,
    override val isPinned: Boolean = false,
    override val updatedAt: Long = 0L
) : NoteBlock()

/** The user's status and rating for a book, and when they last changed. */
data class ReadingState(
    val status: ReadingStatus,
    val ratingHalfStars: Int?,
    val changedAt: Long
)

/** Returns the status and rating saved in this block. */
fun BookBlock.readingState(): ReadingState = ReadingState(readingStatus, ratingHalfStars, readingStateChangedAt)

/** Puts another status and rating into this block. */
fun BookBlock.withReadingState(state: ReadingState, now: Long): BookBlock =
    copy(
        readingStatus = state.status,
        ratingHalfStars = state.ratingHalfStars,
        readingStateChangedAt = state.changedAt,
        updatedAt = now
    )

/** The book's page on the Open Library website. */
val BookDetails.openLibraryLink: String get() = "https://openlibrary.org/works/$openLibraryId"

/** Joins the title and the authors into one text. */
fun BookDetails.titleAndAuthors(separator: String): String = (listOf(title) + authors).joinToString(separator)

/** Returns the saved cover and author photo of the book in this block. */
fun BookBlock.mediaFilePaths(): List<String> =
    listOfNotNull(details?.coverFilePath, details?.mainAuthor?.photoFilePath)

/** Returns the book on one line, such as "Piranesi (2020) · Susanna Clarke · Finished · ★ 4", or null before a book is chosen. */
fun BookBlock.summaryLine(readingStatusLabel: String = readingStatus.label): String? {
    val details = details ?: return null
    val titleWithYear = if (details.firstPublishYear == null) details.title else "${details.title} (${details.firstPublishYear})"
    val authors = details.authors.joinToString(", ").ifBlank { null }
    val rating = ratingHalfStars?.let { halfStars -> withStarInFront(starsTextOf(halfStars)) }
    return listOfNotNull(titleWithYear, authors, readingStatusLabel, rating).joinToString(" · ")
}
