// The actions of the book block: search, choose, refresh, and change the status or rating.
package com.emberr.presentation.shared.editor.blockViews.book

import com.emberr.domain.book.BookTitleSource
import com.emberr.domain.model.BookAuthor
import com.emberr.domain.model.BookBlock
import com.emberr.domain.model.BookDetails
import com.emberr.domain.model.BookSearchResult
import com.emberr.domain.model.ReadingState
import com.emberr.domain.model.ReadingStatus
import com.emberr.domain.util.media.WebImageFetcher
import com.emberr.domain.util.system.showNativeToast
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.book_couldnt_load_details_toast
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString

/** What the book block needs from the note it is in. */
interface BookBlockHost {
    /** Changes one book block and saves the note. */
    fun changeBookBlock(blockId: String, change: (BookBlock) -> BookBlock)

    /** Gives every copy of the block's book in this space the new status and rating. */
    fun applyReadingStateToBook(blockId: String, state: ReadingState)

    /** Finds the newest status and rating this book already has in this space. */
    suspend fun newestReadingStateInThisSpace(openLibraryId: String): ReadingState?
}

/** Carries out what the user does in a book block. */
class BookBlockEditor(
    private val titleSource: BookTitleSource,
    private val webImageFetcher: WebImageFetcher,
    private val scope: CoroutineScope,
    private val host: BookBlockHost
) {
    private val _loadingBlockIds = MutableStateFlow<Set<String>>(emptySet())

    /** The blocks whose details are being downloaded. */
    val loadingBlockIds: StateFlow<Set<String>> = _loadingBlockIds.asStateFlow()

    /** Searches books by title, author or ISBN; an empty query gives this week's popular books. */
    suspend fun search(query: String): List<BookSearchResult> = titleSource.search(query)

    /** Shows the chosen book at once, then fills in its description, author and saved images. */
    fun chooseBook(blockId: String, result: BookSearchResult) {
        // Looks up the book's status elsewhere in the space before the card appears, then downloads the rest.
        scope.launch {
            val linkedState = host.newestReadingStateInThisSpace(result.details.openLibraryId)
            val now = System.currentTimeMillis()
            host.changeBookBlock(blockId) { block -> block.withChosenBook(result.details, linkedState, now) }
            downloadDetails(blockId, result.details, isRefresh = false, tellsWhenItFails = true)
        }
    }

    /** Fills in the description, author and saved images of a book that was just found by a search. */
    fun finishAddedBook(blockId: String, details: BookDetails) {
        // Downloads in the background while the card is already shown.
        scope.launch { downloadDetails(blockId, details, isRefresh = false, tellsWhenItFails = true) }
    }

    /** Downloads everything about the book again. */
    fun refreshDetails(blockId: String, details: BookDetails) {
        // Downloads in the background while the card stays usable.
        scope.launch { downloadDetails(blockId, details, isRefresh = true, tellsWhenItFails = true) }
    }

    /** Downloads what an earlier try could not, for example because the note was closed too soon. */
    fun loadMissingDetails(blockId: String, details: BookDetails) {
        val isAuthorMissing = details.mainAuthorId != null && details.mainAuthor == null
        val isAuthorPhotoMissing = details.mainAuthor?.isPhotoMissing() == true
        if (!details.isDescriptionMissing() && !details.isCoverMissing() && !isAuthorMissing && !isAuthorPhotoMissing) return
        // Downloads quietly, because the user did not ask for it.
        scope.launch { downloadDetails(blockId, details, isRefresh = false, tellsWhenItFails = false) }
    }

    /** Empties the block so another book can be searched. */
    fun changeBook(blockId: String) {
        host.changeBookBlock(blockId) { block ->
            block.copy(
                details = null,
                readingStatus = ReadingStatus.WANT_TO_READ,
                ratingHalfStars = null,
                readingStateChangedAt = 0L,
                addedAt = 0L
            )
        }
    }

    /** Sets or clears the user's rating. */
    fun setRating(block: BookBlock, ratingHalfStars: Int?) {
        host.applyReadingStateToBook(block.id, ReadingState(block.readingStatus, ratingHalfStars, System.currentTimeMillis()))
    }

    /** Gives the book a status, keeping its rating. */
    fun setReadingStatus(block: BookBlock, status: ReadingStatus) {
        host.applyReadingStateToBook(block.id, ReadingState(status, block.ratingHalfStars, System.currentTimeMillis()))
    }

    /** Moves to the next status, going from the last one back to the first. */
    fun moveToNextReadingStatus(block: BookBlock) {
        val nextStatus = ReadingStatus.entries[(block.readingStatus.ordinal + 1) % ReadingStatus.entries.size]
        setReadingStatus(block, nextStatus)
    }

    /** Downloads the book's details once at a time, and says so when the user asked for it and a part failed. */
    private suspend fun downloadDetails(blockId: String, details: BookDetails, isRefresh: Boolean, tellsWhenItFails: Boolean) {
        if (blockId in _loadingBlockIds.value) return
        _loadingBlockIds.update { it + blockId }
        try {
            val hasEverything = downloadEachPart(blockId, details, isRefresh)
            if (tellsWhenItFails && !hasEverything) {
                showNativeToast(getString(Res.string.book_couldnt_load_details_toast))
            }
        } finally {
            _loadingBlockIds.update { it - blockId }
        }
    }

    /** Downloads part after part, showing each as soon as it arrives, and returns false when one failed. */
    private suspend fun downloadEachPart(blockId: String, details: BookDetails, isRefresh: Boolean): Boolean {
        val newestDetails = if (isRefresh) resultOrNull { titleSource.findBook(details.openLibraryId) } else details
        if (isRefresh && newestDetails != null) {
            host.changeDetails(blockId, details.openLibraryId) { it.withNewestFacts(newestDetails) }
        }
        val detailsToComplete = newestDetails ?: details
        val hasDescriptionAndCover = loadDescriptionAndCover(blockId, detailsToComplete, isRefresh)
        val savedAuthor = details.mainAuthor
        val author = if (isRefresh || savedAuthor == null) loadMainAuthor(blockId, detailsToComplete, savedAuthor) else savedAuthor
        if (author != null) saveAuthorPhoto(blockId, details.openLibraryId, author)
        val hasAuthor = author != null || detailsToComplete.mainAuthorId == null
        return newestDetails != null && hasDescriptionAndCover && hasAuthor
    }

    /** Downloads the description and the cover side by side when they are needed, and returns false when one failed. */
    private suspend fun loadDescriptionAndCover(blockId: String, details: BookDetails, isRefresh: Boolean): Boolean = coroutineScope {
        val needsDescription = isRefresh || details.isDescriptionMissing()
        val needsCover = details.isCoverMissing()
        val descriptionDownload = async { if (needsDescription) resultOrNull { titleSource.loadDescription(details.openLibraryId) } else null }
        val coverDownload = async { if (needsCover) savedImageFileNameOf(details.coverUrl) else null }
        val description = descriptionDownload.await()
        val coverFileName = coverDownload.await()
        host.changeDetails(blockId, details.openLibraryId) { it.withDownloads(description, coverFileName) }
        val hasDescription = !needsDescription || description != null
        val hasCover = !needsCover || coverFileName != null
        hasDescription && hasCover
    }

    /** Downloads the first author's page, keeping a saved photo that is still the same; null means no author or a failure. */
    private suspend fun loadMainAuthor(blockId: String, details: BookDetails, savedAuthor: BookAuthor?): BookAuthor? {
        val authorId = details.mainAuthorId ?: return null
        val downloadedAuthor = resultOrNull { titleSource.loadAuthor(authorId) } ?: return null
        val hasSamePhoto = savedAuthor?.photoUrl == downloadedAuthor.photoUrl
        val author = if (hasSamePhoto) downloadedAuthor.copy(photoFilePath = savedAuthor?.photoFilePath) else downloadedAuthor
        host.changeDetails(blockId, details.openLibraryId) { it.copy(mainAuthor = author) }
        return author
    }

    /** Saves the author's photo on this device; when that fails, the next time the details open tries again. */
    private suspend fun saveAuthorPhoto(blockId: String, openLibraryId: String, author: BookAuthor) {
        if (!author.isPhotoMissing()) return
        val photoFileName = savedImageFileNameOf(author.photoUrl) ?: return
        host.changeDetails(blockId, openLibraryId) { it.copy(mainAuthor = author.copy(photoFilePath = photoFileName)) }
    }

    /** Downloads an image into the media folder and returns its file name, or null when there is no image or it failed. */
    private suspend fun savedImageFileNameOf(url: String?): String? =
        if (url == null) null else webImageFetcher.fetchIntoMedia(url)?.localFileName

    /** Returns what the request gives, or null when it failed. */
    private suspend fun <T> resultOrNull(request: suspend () -> T): T? =
        try {
            request()
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Exception) {
            null
        }
}

/** Tells whether the description was never downloaded; a book that has none counts as downloaded. */
private fun BookDetails.isDescriptionMissing(): Boolean = description.isBlank() && !isDescriptionLoaded

/** Tells whether the book has a cover that is not saved on this device yet. */
private fun BookDetails.isCoverMissing(): Boolean = coverUrl != null && coverFilePath == null

/** Tells whether the author has a photo that is not saved on this device yet. */
private fun BookAuthor.isPhotoMissing(): Boolean = photoUrl != null && photoFilePath == null

/** Changes the details in the block, unless another book was chosen meanwhile. */
private fun BookBlockHost.changeDetails(blockId: String, openLibraryId: String, change: (BookDetails) -> BookDetails) =
    changeBookBlock(blockId) { block ->
        val details = block.details
        if (details == null || details.openLibraryId != openLibraryId) block else block.copy(details = change(details))
    }

/** Fills in what was downloaded; a part that is null keeps its old value. */
private fun BookDetails.withDownloads(newDescription: String?, newCoverFileName: String?): BookDetails =
    copy(
        description = newDescription ?: description,
        isDescriptionLoaded = isDescriptionLoaded || newDescription != null,
        coverFilePath = newCoverFileName ?: coverFilePath
    )

/** Takes over newly found facts, keeping the parts that are downloaded separately. */
private fun BookDetails.withNewestFacts(newest: BookDetails): BookDetails =
    newest.copy(
        description = description,
        isDescriptionLoaded = isDescriptionLoaded,
        coverFilePath = coverFilePath,
        mainAuthor = mainAuthor
    )

/** Returns the block with the chosen book, taking over the status the book already has elsewhere. */
internal fun BookBlock.withChosenBook(details: BookDetails, linkedState: ReadingState?, now: Long): BookBlock =
    copy(
        details = details,
        addedAt = now,
        readingStatus = linkedState?.status ?: ReadingStatus.WANT_TO_READ,
        ratingHalfStars = linkedState?.ratingHalfStars,
        readingStateChangedAt = linkedState?.changedAt ?: 0L
    )
