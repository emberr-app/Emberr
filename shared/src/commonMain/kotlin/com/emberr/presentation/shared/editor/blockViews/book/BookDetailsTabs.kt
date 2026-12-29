// The row of tabs in a book's details, and the content of the chosen tab.
package com.emberr.presentation.shared.editor.blockViews.book

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
import com.emberr.domain.book.BookTitleSource
import com.emberr.domain.book.otherBooksByAuthorOf
import com.emberr.domain.book.otherBooksInSeriesOf
import com.emberr.domain.model.BookDetails
import com.emberr.domain.model.BookSearchResult
import com.emberr.presentation.shared.editor.blockViews.titleList.DetailsTabRow
import com.emberr.presentation.shared.editor.blockViews.movie.LiveLoadState
import com.emberr.presentation.shared.editor.blockViews.movie.rememberLiveLoad
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.book_author
import emberr.shared.generated.resources.book_in_this_series
import emberr.shared.generated.resources.book_more_by_author
import emberr.shared.generated.resources.movie_tab_overview
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

private val TabContentGap = 20.dp

/** The parts of a book's details that each have their own tab. */
private enum class BookDetailsTab(val labelResource: StringResource) {
    OVERVIEW(Res.string.movie_tab_overview),
    SERIES(Res.string.book_in_this_series),
    AUTHOR(Res.string.book_author),
    MORE_BY_AUTHOR(Res.string.book_more_by_author)
}

/** Shows the tabs and the chosen one's content; suggestions load when their tab is first opened and stay loaded. */
@Composable
internal fun BookDetailsTabs(details: BookDetails, isLoading: Boolean, onOpenBook: (BookSearchResult) -> Unit) {
    var openedTabs by remember { mutableStateOf(setOf(BookDetailsTab.OVERVIEW)) }
    var chosenTab by remember { mutableStateOf(BookDetailsTab.OVERVIEW) }
    val shownTabs = shownTabsOf(details)
    val shownTab = if (chosenTab in shownTabs) chosenTab else BookDetailsTab.OVERVIEW
    val seriesBooks = if (BookDetailsTab.SERIES in openedTabs) rememberSeriesBooks(details) else null
    val authorBooks = if (BookDetailsTab.MORE_BY_AUTHOR in openedTabs) rememberAuthorBooks(details) else null

    Column(verticalArrangement = Arrangement.spacedBy(TabContentGap)) {
        DetailsTabRow(
            tabs = shownTabs,
            selectedTab = shownTab,
            labelOf = { tab -> stringResource(tab.labelResource) },
            onSelectTab = { tab ->
                chosenTab = tab
                openedTabs = openedTabs + tab
            }
        )
        when (shownTab) {
            BookDetailsTab.OVERVIEW -> BookOverviewTab(details = details, isLoading = isLoading)
            BookDetailsTab.SERIES -> seriesBooks?.let { books -> BookSuggestionsTab(liveBooks = books, onOpenBook = onOpenBook) }
            BookDetailsTab.AUTHOR -> details.mainAuthor?.let { author -> BookAuthorSection(author) }
            BookDetailsTab.MORE_BY_AUTHOR -> authorBooks?.let { books -> BookSuggestionsTab(liveBooks = books, onOpenBook = onOpenBook) }
        }
    }
}

/** Lists the tabs that have something to show for this book. */
private fun shownTabsOf(details: BookDetails): List<BookDetailsTab> = BookDetailsTab.entries.filter { tab ->
    when (tab) {
        BookDetailsTab.OVERVIEW -> true
        BookDetailsTab.SERIES -> details.seriesName != null
        BookDetailsTab.AUTHOR -> details.mainAuthor?.hasMoreThanName() == true
        BookDetailsTab.MORE_BY_AUTHOR -> details.mainAuthorId != null
    }
}

/** Loads the other books of the series. */
@Composable
private fun rememberSeriesBooks(details: BookDetails): LiveLoadState<List<BookSearchResult>> {
    val titleSource = koinInject<BookTitleSource>()
    return rememberLiveLoad(key = "series ${details.openLibraryId} ${details.seriesName}") {
        titleSource.loadSeriesBooks(details.seriesName.orEmpty(), details.openLibraryId).otherBooksInSeriesOf(details)
    }
}

/** Loads the author's other well-known books. */
@Composable
private fun rememberAuthorBooks(details: BookDetails): LiveLoadState<List<BookSearchResult>> {
    val titleSource = koinInject<BookTitleSource>()
    return rememberLiveLoad(key = "author ${details.openLibraryId} ${details.mainAuthorId}") {
        titleSource.loadBooksByAuthor(details.mainAuthorId.orEmpty()).otherBooksByAuthorOf(details)
    }
}
