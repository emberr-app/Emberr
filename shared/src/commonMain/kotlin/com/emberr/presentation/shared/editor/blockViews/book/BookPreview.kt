// The preview of a suggested book, with a button that adds it to the reading list it was opened from.
package com.emberr.presentation.shared.editor.blockViews.book

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import com.emberr.domain.book.BookTitleSource
import com.emberr.domain.model.BookBlock
import com.emberr.domain.model.BookSearchResult
import com.emberr.presentation.shared.editor.blockViews.titleList.AddToListChip
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.book_add_to_reading_list
import emberr.shared.generated.resources.book_in_reading_list
import kotlinx.coroutines.CancellationException
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

/** Lets a preview add its book to the reading list around it. */
internal class ReadingListAdder(val bookIdsInList: Set<String>, val add: (BookSearchResult) -> Unit)

/** The reading list around the shown book, or null when the book stands on its own in a note. */
internal val LocalReadingListAdder = compositionLocalOf<ReadingListAdder?> { null }

/** Shows a suggested book without saving it; only its description still has to load. */
@Composable
internal fun BookPreviewDialog(book: BookSearchResult, onDismiss: () -> Unit) {
    val titleSource = koinInject<BookTitleSource>()
    val openLibraryId = book.details.openLibraryId
    // Loads the description while the preview is open; it stays empty when that fails.
    val description by produceState<String?>(initialValue = null, openLibraryId) {
        value = try {
            titleSource.loadDescription(openLibraryId)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Exception) {
            ""
        }
    }
    val details = book.details.copy(description = description.orEmpty())
    val previewBlock = remember(openLibraryId) { BookBlock(id = "preview-$openLibraryId") }
    BookDetailsDialog(
        block = previewBlock,
        details = details,
        editor = null,
        onDismiss = onDismiss,
        previewedBook = book,
        isDescriptionLoading = description == null
    )
}

/** Adds the previewed book to the reading list, or says that it is already there. */
@Composable
internal fun AddToReadingListButton(book: BookSearchResult, adder: ReadingListAdder) {
    val isInList = book.details.openLibraryId in adder.bookIdsInList
    AddToListChip(
        label = stringResource(if (isInList) Res.string.book_in_reading_list else Res.string.book_add_to_reading_list),
        isInList = isInList,
        onAdd = if (isInList) null else ({ adder.add(book) })
    )
}
