// Searches books and loads descriptions and authors from Open Library, which needs no key.
package com.emberr.domain.book

import com.emberr.domain.model.BookAuthor
import com.emberr.domain.model.BookDetails
import com.emberr.domain.model.BookSearchResult
import com.emberr.domain.util.network.RequestSpacing
import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.time.Duration.Companion.seconds

private const val OPEN_LIBRARY_ADDRESS = "https://openlibrary.org"
private const val CONNECT_TIMEOUT_MILLIS = 5_000L
private const val REQUEST_TIMEOUT_MILLIS = 15_000L
private const val MOST_SEARCH_RESULTS = 10
private const val MOST_TRENDING_BOOKS = 12
private const val TRENDING_KEEP_MILLIS = 24 * 60 * 60 * 1000L
private const val MOST_SERIES_BOOKS = 60
private const val MOST_AUTHOR_BOOKS = 40
private const val SORT_BY_POPULARITY = "readinglog"
private const val SEARCH_FIELDS =
    "key,title,subtitle,author_name,author_key,first_publish_year,number_of_pages_median,cover_i,subject," +
        "ratings_average,ratings_count,series_key,series_name,series_position"
private val charactersThatEndQuotes = Regex("[\"\\\\]")
private val shortestTimeBetweenRequests = 1.seconds

/** Thrown when Open Library answers with an error. */
class OpenLibraryRequestFailedException(status: HttpStatusCode) : Exception("Open Library answered ${status.value}")

/** Thrown when Open Library asks the app to slow down. */
class OpenLibraryTooManyRequestsException : Exception("Too many Open Library requests")

/** This week's popular books and when they were loaded. */
private class SavedTrendingBooks(val books: List<BookSearchResult>, val savedAtMillis: Long)

/** Asks Open Library directly, at most once per second. */
class OpenLibraryBookTitleSource(
    private val httpClient: HttpClient = HttpClient {
        expectSuccess = false
        install(HttpTimeout) {
            connectTimeoutMillis = CONNECT_TIMEOUT_MILLIS
            requestTimeoutMillis = REQUEST_TIMEOUT_MILLIS
        }
    }
) : BookTitleSource {

    private val requestSpacing = RequestSpacing(shortestTimeBetweenRequests)
    private val trendingMutex = Mutex()
    private var savedTrendingBooks: SavedTrendingBooks? = null

    /** Returns up to ten books, best match first, or this week's popular books for an empty query; a query of only punctuation finds nothing. */
    override suspend fun search(query: String): List<BookSearchResult> {
        if (query.isBlank()) return trendingBooksOrNone()
        val searchText = openLibrarySearchTextOrNull(query) ?: return emptyList()
        return booksMatching(searchText)
    }

    /** Returns this week's popular books, or none when they can't be loaded, so the search box still works without them. */
    private suspend fun trendingBooksOrNone(): List<BookSearchResult> =
        try {
            trendingBooks()
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Exception) {
            emptyList()
        }

    /** Returns this week's popular books, asking Open Library at most once a day while the app is open. */
    private suspend fun trendingBooks(): List<BookSearchResult> = trendingMutex.withLock {
        val now = System.currentTimeMillis()
        val saved = savedTrendingBooks
        if (saved != null && now - saved.savedAtMillis < TRENDING_KEEP_MILLIS) return@withLock saved.books
        val books = requestTrendingBooks()
        if (books.isNotEmpty()) savedTrendingBooks = SavedTrendingBooks(books, now)
        books
    }

    /** Loads the ids of the popular books, then searches for those ids, because only a search tells their pages, genres and rating. */
    private suspend fun requestTrendingBooks(): List<BookSearchResult> {
        requestSpacing.waitForTurn()
        val response = httpClient.get("$OPEN_LIBRARY_ADDRESS/trending/weekly.json") { parameter("limit", MOST_TRENDING_BOOKS) }
        val trendingReplyText = successfulReplyText(response)
        val bookIds = withContext(Dispatchers.Default) { OpenLibraryReplyReader.trendingBookIdsFrom(trendingReplyText) }
        if (bookIds.isEmpty()) return emptyList()

        val bookKeys = bookIds.joinToString(" OR ") { bookId -> "\"/works/$bookId\"" }
        return booksMatching("key:($bookKeys)", mostResults = MOST_TRENDING_BOOKS)
            .filter { it.details.coverUrl != null }
            .sortedBy { bookIds.indexOf(it.details.openLibraryId) }
    }

    /** Searches for the book's own key, because the book's page leaves out its series name and rating. */
    override suspend fun findBook(openLibraryId: String): BookDetails? =
        booksMatching("key:/works/$openLibraryId").firstOrNull { it.details.openLibraryId == openLibraryId }?.details

    /** Asks for the author's page. */
    override suspend fun loadAuthor(authorId: String): BookAuthor {
        requestSpacing.waitForTurn()
        val replyText = successfulReplyText(httpClient.get("$OPEN_LIBRARY_ADDRESS/authors/$authorId.json"))
        return withContext(Dispatchers.Default) { OpenLibraryReplyReader.authorFrom(replyText) }
    }

    /** Searches by series name, because a saved book knows only the name. */
    override suspend fun loadSeriesBooks(seriesName: String, openLibraryId: String): List<BookSearchResult> {
        val nameWithoutQuotes = seriesName.replace(charactersThatEndQuotes, " ")
        val replyText = searchReplyText("series_name:\"$nameWithoutQuotes\"", MOST_SERIES_BOOKS)
        return withContext(Dispatchers.Default) { OpenLibraryReplyReader.seriesBooksFrom(replyText, openLibraryId) }
    }

    /** Searches for everything by the author, most popular first. */
    override suspend fun loadBooksByAuthor(authorId: String): List<BookSearchResult> {
        val replyText = searchReplyText("author_key:$authorId", MOST_AUTHOR_BOOKS, sortedBy = SORT_BY_POPULARITY)
        return withContext(Dispatchers.Default) { OpenLibraryReplyReader.searchResultsFrom(replyText) }
    }

    /** Returns the best matches for a search in Open Library's own search language. */
    private suspend fun booksMatching(searchText: String, mostResults: Int = MOST_SEARCH_RESULTS): List<BookSearchResult> {
        val replyText = searchReplyText(searchText, mostResults)
        return withContext(Dispatchers.Default) { OpenLibraryReplyReader.searchResultsFrom(replyText) }
    }

    /** Sends one search and returns the reply as text. */
    private suspend fun searchReplyText(searchText: String, mostResults: Int, sortedBy: String? = null): String {
        requestSpacing.waitForTurn()
        val response = httpClient.get("$OPEN_LIBRARY_ADDRESS/search.json") {
            parameter("q", searchText)
            parameter("limit", mostResults)
            parameter("fields", SEARCH_FIELDS)
            if (sortedBy != null) parameter("sort", sortedBy)
        }
        return successfulReplyText(response)
    }

    /** Asks for the description on its own, because search replies leave it out. */
    override suspend fun loadDescription(openLibraryId: String): String {
        requestSpacing.waitForTurn()
        val response = httpClient.get("$OPEN_LIBRARY_ADDRESS/works/$openLibraryId.json")
        if (response.status == HttpStatusCode.NotFound) return ""

        val replyText = successfulReplyText(response)
        return withContext(Dispatchers.Default) { OpenLibraryReplyReader.descriptionFrom(replyText) }
    }

    /** Reads the reply, or throws when Open Library refused the request. */
    private suspend fun successfulReplyText(response: HttpResponse): String {
        if (response.status == HttpStatusCode.TooManyRequests) throw OpenLibraryTooManyRequestsException()
        if (!response.status.isSuccess()) throw OpenLibraryRequestFailedException(response.status)
        return response.bodyAsText()
    }
}
