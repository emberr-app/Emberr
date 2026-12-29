// Describes the filters of a reading list for the shared Filter menu.
package com.emberr.presentation.shared.editor.blockViews.book

import androidx.compose.runtime.Composable
import com.emberr.domain.book.authorChoices
import com.emberr.domain.book.conditions
import com.emberr.domain.book.genreChoices
import com.emberr.domain.book.values
import com.emberr.domain.model.BookBlock
import com.emberr.domain.model.ReadingListFilter
import com.emberr.domain.model.ReadingListFilterField
import com.emberr.domain.model.ReadingStatus
import com.emberr.presentation.shared.editor.blockViews.titleList.FilterNumberField
import com.emberr.presentation.shared.editor.blockViews.titleList.ShownFilter
import com.emberr.presentation.shared.editor.blockViews.titleList.chipText
import com.emberr.presentation.shared.editor.blockViews.titleList.filterPicksOf
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.book_list_nothing_to_pick_yet
import emberr.shared.generated.resources.book_number_of_pages
import emberr.shared.generated.resources.book_page_count
import emberr.shared.generated.resources.book_unit_pages
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** Prepares one reading list filter for the Filter menu and its chip. */
@Composable
internal fun ReadingListFilter.shown(books: List<BookBlock>): ShownFilter {
    val fieldName = field.displayName()
    val picks = filterPicksOf(choices = pickChoices(books), values = values) { pick -> pickNameOf(field, pick) }
    return ShownFilter(
        id = id,
        fieldName = fieldName,
        conditions = field.conditions,
        values = values,
        picks = picks,
        noPicksMessage = stringResource(Res.string.book_list_nothing_to_pick_yet),
        chipText = values.chipText(
            fieldName = fieldName,
            picks = picks,
            isDateAdded = field == ReadingListFilterField.DATE_ADDED,
            isYourRating = field == ReadingListFilterField.YOUR_RATING,
            lengthText = { pages -> pluralStringResource(Res.plurals.book_page_count, pages, pages) }
        ),
        numberField = if (field == ReadingListFilterField.PAGES) {
            FilterNumberField(placeholder = stringResource(Res.string.book_number_of_pages), unit = stringResource(Res.string.book_unit_pages))
        } else {
            null
        },
        picksYears = field == ReadingListFilterField.YEAR
    )
}

/** Returns the values a picks filter can choose from. */
private fun ReadingListFilter.pickChoices(books: List<BookBlock>): List<String> = when (field) {
    ReadingListFilterField.STATUS -> ReadingStatus.entries.map { it.name }
    ReadingListFilterField.GENRE -> books.genreChoices()
    ReadingListFilterField.AUTHOR -> books.authorChoices()
    else -> emptyList()
}

/** Returns the shown name of a pick: the translated status or genre, or the author as saved. */
@Composable
private fun pickNameOf(field: ReadingListFilterField, pick: String): String = when (field) {
    ReadingListFilterField.STATUS -> ReadingStatus.entries.firstOrNull { it.name == pick }?.displayName() ?: pick
    ReadingListFilterField.GENRE -> bookGenreDisplayName(pick)
    else -> pick
}
