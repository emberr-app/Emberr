// The What's New preview where "/reading list" becomes a reading list, books are added, one gets finished, and its details open.
package com.emberr.presentation.whatsnew

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.emberr.domain.model.BookAuthor
import com.emberr.domain.model.BookBlock
import com.emberr.domain.model.BookDetails
import com.emberr.domain.model.ReadingListBlock
import com.emberr.domain.model.ReadingStatus
import com.emberr.presentation.shared.editor.text.blockContentModifier
import com.emberr.presentation.whatsnew.shared.UpdatePreviewBlockPlace
import com.emberr.presentation.whatsnew.shared.UpdatePreviewFrame
import com.emberr.presentation.whatsnew.shared.UpdatePreviewLongPause
import com.emberr.presentation.whatsnew.shared.UpdatePreviewNote
import com.emberr.presentation.whatsnew.shared.UpdatePreviewPointerPosition
import com.emberr.presentation.whatsnew.shared.UpdatePreviewScene
import com.emberr.presentation.whatsnew.shared.UpdatePreviewShortPause
import com.emberr.presentation.whatsnew.shared.UpdatePreviewStepPause
import com.emberr.presentation.whatsnew.shared.UpdatePreviewTapPoint
import com.emberr.presentation.whatsnew.shared.UpdatePreviewTargets
import com.emberr.presentation.whatsnew.shared.UpdatePreviewTextLine
import com.emberr.presentation.whatsnew.shared.loopUpdatePreview
import com.emberr.presentation.whatsnew.shared.moveTo
import com.emberr.presentation.whatsnew.shared.pauseUpdatePreview
import com.emberr.presentation.whatsnew.shared.typeUpdatePreviewText
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.whatsnew_preview_books_title
import org.jetbrains.compose.resources.stringResource

private const val STATUS_X_SHARE = 0.8f
private const val STATUS_Y_SHARE = 0.92f
private const val COVER_Y_SHARE = 0.35f
private val PointerRestX = 300.dp
private val PointerRestY = 460.dp

/** The sample books in the order they are added; the first one is the one that gets finished. */
private val SampleBooks = listOf(
    sampleBook("walden", "Walden", "Henry David Thoreau", year = 1854, rating = 3.8, ReadingStatus.READING).withMoreDetails(),
    sampleBook("emma", "Emma", "Jane Austen", year = 1815, rating = 4.0, ReadingStatus.FINISHED),
    sampleBook("dracula", "Dracula", "Bram Stoker", year = 1897, rating = 4.1, ReadingStatus.WANT_TO_READ),
    sampleBook("ulysses", "Ulysses", "James Joyce", year = 1922, rating = 3.7, ReadingStatus.WANT_TO_READ)
)

/** Makes one sample book, whose cover is saved with the app under its id. */
private fun sampleBook(id: String, title: String, author: String, year: Int, rating: Double, status: ReadingStatus): BookBlock =
    BookBlock(
        id = id,
        details = BookDetails(
            openLibraryId = id,
            title = title,
            authors = listOf(author),
            firstPublishYear = year,
            openLibraryRating = rating,
            coverUrl = Res.getUri("drawable/whatsnew_cover_$id.jpg")
        ),
        readingStatus = status
    )

/** Adds the facts that only the opened details show. */
private fun BookBlock.withMoreDetails(): BookBlock = copy(
    details = details?.copy(
        subtitle = "or, Life in the Woods",
        pageCount = 352,
        genres = listOf("Philosophy", "Classics"),
        mainAuthor = BookAuthor(name = "Henry David Thoreau", birthYear = 1817, deathYear = 1862)
    )
)

/** Loops the reading list: the command is typed, books come in one by one, a tap on a status finishes a book, and a tap on its cover opens its details. */
@Composable
internal fun ReadingListPreview() {
    val slashCommand = readingListSlashCommand()
    val contentAlpha = remember { Animatable(0f) }
    val pointer = remember { UpdatePreviewPointerPosition() }
    val targets = remember { UpdatePreviewTargets() }
    var isPointerShown by remember { mutableStateOf(false) }
    var typedText by remember { mutableStateOf("") }
    var isListShown by remember { mutableStateOf(false) }
    var shownBookCount by remember { mutableIntStateOf(0) }
    var isFirstBookFinished by remember { mutableStateOf(false) }
    var areDetailsShown by remember { mutableStateOf(false) }

    // Replays the preview steps while the page is on screen.
    LaunchedEffect(slashCommand) {
        loopUpdatePreview(
            contentAlpha = contentAlpha,
            reset = {
                typedText = ""
                isListShown = false
                shownBookCount = 0
                isFirstBookFinished = false
                areDetailsShown = false
                pointer.snapTo(PointerRestX, PointerRestY)
            },
            steps = {
                pauseUpdatePreview(UpdatePreviewStepPause)
                typeUpdatePreviewText(slashCommand) { textSoFar -> typedText = textSoFar }
                pauseUpdatePreview(UpdatePreviewStepPause)
                isListShown = true
                SampleBooks.forEach { _ ->
                    pauseUpdatePreview(UpdatePreviewStepPause)
                    shownBookCount += 1
                }
                pauseUpdatePreview(UpdatePreviewLongPause)
                isPointerShown = true
                pointer.moveTo(targets.pointIn(SampleBooks.first().id, STATUS_X_SHARE, STATUS_Y_SHARE))
                pauseUpdatePreview(UpdatePreviewShortPause)
                isFirstBookFinished = true
                pauseUpdatePreview(UpdatePreviewLongPause)
                pointer.moveTo(targets.pointIn(SampleBooks.first().id, yShare = COVER_Y_SHARE))
                pauseUpdatePreview(UpdatePreviewShortPause)
                areDetailsShown = true
                isPointerShown = false
                pauseUpdatePreview(UpdatePreviewLongPause)
            }
        )
    }

    UpdatePreviewFrame {
        UpdatePreviewScene(contentAlpha = contentAlpha, targets = targets) {
            UpdatePreviewNote(title = stringResource(Res.string.whatsnew_preview_books_title)) {
                if (isListShown) {
                    ReadingListInNote(books = booksOnScreen(shownBookCount, isFirstBookFinished), targets = targets)
                } else {
                    UpdatePreviewTextLine(text = AnnotatedString(typedText), cursorOffset = typedText.length)
                }
            }
            SampleBookDetails(isShown = areDetailsShown, book = SampleBooks.first().copy(readingStatus = ReadingStatus.FINISHED))
            UpdatePreviewTapPoint(position = pointer, isShown = isPointerShown)
        }
    }
}

/** The books added so far, with the first one finished once its status was tapped. */
private fun booksOnScreen(count: Int, isFirstBookFinished: Boolean): List<BookBlock> {
    val addedBooks = SampleBooks.take(count)
    if (!isFirstBookFinished) return addedBooks
    return addedBooks.mapIndexed { index, book -> if (index == 0) book.copy(readingStatus = ReadingStatus.FINISHED) else book }
}

/** The app's own reading list block with the sample books, where a note puts it. */
@Composable
private fun ReadingListInNote(books: List<BookBlock>, targets: UpdatePreviewTargets) {
    val block = ReadingListBlock(id = "reading_list", readingListNoteId = "")
    UpdatePreviewBlockPlace(block) {
        Box(modifier = blockContentModifier(block)) {
            SampleReadingList(books = books, cardModifierOf = remember(targets) { { bookId -> targets.targetModifier(bookId) } })
        }
    }
}
