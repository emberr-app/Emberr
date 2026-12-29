// Checks that Open Library's replies are read into the right book details.
package com.emberr.domain.book

import com.emberr.domain.model.BookAuthor
import com.emberr.domain.model.BookDetails
import com.emberr.domain.model.BookSearchResult
import kotlin.test.Test
import kotlin.test.assertEquals

/** Reads shortened copies of real replies. */
class OpenLibraryReplyReaderTest {

    /** A full book keeps all its details, and one with almost nothing known still shows. */
    @Test
    fun aSearchReplyBecomesBookSearchResults() {
        val reply = """
            {"numFound":2,"docs":[
              {"author_name":["Susanna Clarke"],"cover_i":10226290,"first_publish_year":2020,"key":"/works/OL20893680W",
               "number_of_pages_median":272,"title":"Piranesi","subject":["form:novel","genre:fantasy","Labyrinths","Fiction"],
               "ratings_average":4.338028,"ratings_count":71,"author_key":["OL1387961A"],"subtitle":"A novel",
               "series_name":["The House"],"series_position":["1"]},
              {"cover_i":-1,"key":"/works/OL12523946W","title":"Piranesi"}
            ]}
        """.trimIndent()

        assertEquals(
            listOf(
                BookSearchResult(
                    details = BookDetails(
                        openLibraryId = "OL20893680W",
                        title = "Piranesi",
                        authors = listOf("Susanna Clarke"),
                        firstPublishYear = 2020,
                        pageCount = 272,
                        genres = listOf("Fantasy"),
                        openLibraryRating = 4.338028,
                        coverUrl = "https://covers.openlibrary.org/b/id/10226290-L.jpg?default=false",
                        subtitle = "A novel",
                        seriesName = "The House",
                        seriesNumber = "1",
                        openLibraryRatingCount = 71,
                        mainAuthorId = "OL1387961A"
                    ),
                    smallCoverUrl = "https://covers.openlibrary.org/b/id/10226290-M.jpg?default=false"
                ),
                BookSearchResult(details = BookDetails(openLibraryId = "OL12523946W", title = "Piranesi"))
            ),
            OpenLibraryReplyReader.searchResultsFrom(reply)
        )
    }

    /** Both shapes of a description give plain text without Markdown, links or the list of editions. */
    @Test
    fun aDescriptionIsReadAsPlainTextInBothShapes() {
        val textReply = """{"description":"The **One Ring** by [Tolkien](https://example.com).\r\n\r\n---\r\n\r\n**Contains**\r\n- [The Two Towers](https://example.com)"}"""
        val objectReply = """{"description":{"type":"/type/text","value":"A fox outwits *three* farmers. ([source][1])\r\n\r\n[1]: https://example.com"}}"""

        assertEquals("The One Ring by Tolkien.", OpenLibraryReplyReader.descriptionFrom(textReply))
        assertEquals("A fox outwits three farmers.", OpenLibraryReplyReader.descriptionFrom(objectReply))
        assertEquals("", OpenLibraryReplyReader.descriptionFrom("""{"title":"Piranesi"}"""))
    }

    /** Life years are found in differently written dates, and a missing photo is skipped. */
    @Test
    fun anAuthorPageBecomesABookAuthor() {
        val fullReply = """{"name":"Frank Herbert","birth_date":"8 October 1920","death_date":"February 11, 1986","photos":[-1,14852808],"bio":{"type":"/type/text","value":"Wrote *Dune*."}}"""

        assertEquals(
            BookAuthor(
                name = "Frank Herbert",
                biography = "Wrote Dune.",
                birthYear = 1920,
                deathYear = 1986,
                photoUrl = "https://covers.openlibrary.org/a/id/14852808-M.jpg?default=false"
            ),
            OpenLibraryReplyReader.authorFrom(fullReply)
        )
        assertEquals(BookAuthor(name = "James Clear"), OpenLibraryReplyReader.authorFrom("""{"name":"James Clear"}"""))
    }
}
