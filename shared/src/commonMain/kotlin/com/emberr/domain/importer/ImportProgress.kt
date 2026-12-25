// The states an import of text, Markdown and canvas files goes through, its result, and the tracker that measures its progress.
package com.emberr.domain.importer

private const val WHOLE_PERCENT = 100

/** Where an import stands, from not started to finished or stopped. */
sealed interface ImportProgress {
    /** True while files are being imported, or while a stopped import is being undone. */
    val isRunning: Boolean get() = this is Importing || this == Stopping

    /** Nothing is being imported and no result is waiting to be shown. */
    data object NotStarted : ImportProgress

    /** Files are being imported; copyingFileName is the attachment being copied, if any. */
    data class Importing(
        val handledNoteCount: Int,
        val totalNoteCount: Int,
        val doneFraction: Float,
        val copyingFileName: String? = null
    ) : ImportProgress

    /** The person stopped the import, and what it created is being removed. */
    data object Stopping : ImportProgress

    /** The stopped import has been undone. */
    data object Stopped : ImportProgress

    /** The import ended with this result, after saving these notes and canvases, listed by their file paths. */
    data class Finished(val result: ImportResult, val noteIdsByPath: Map<String, String>) : ImportProgress
}

/** What an import added, and the names of the files it couldn't bring in. */
data class ImportResult(
    val spaceId: String,
    val importedNoteCount: Int,
    val createdFolderCount: Int,
    val copiedAttachmentCount: Int,
    val failedNames: List<String>,
    val stoppedEarly: Boolean = false
)

/** Measures progress by file size, and publishes it only when the shown numbers change. */
internal class ImportProgressTracker(
    private val totalNoteCount: Int,
    private val totalWorkBytes: Long,
    private val publish: (ImportProgress.Importing) -> Unit
) {
    private var doneWorkBytes = 0L
    private var handledNoteCount = 0
    private var lastPublished: ImportProgress.Importing? = null

    /** Counts one more note or canvas as done, whether or not it could be saved. */
    fun noteHandled(noteBytes: Long) {
        handledNoteCount++
        doneWorkBytes += noteBytes
        publishIfVisiblyChanged(copyingFileName = null, bytesInProgress = 0L)
    }

    /** Shows the attachment being copied and how much of it is done. */
    fun attachmentCopying(fileName: String, copiedBytes: Long) {
        publishIfVisiblyChanged(copyingFileName = fileName, bytesInProgress = copiedBytes)
    }

    /** Adds a copied attachment's size to the finished work. */
    fun attachmentFinished(attachmentBytes: Long) {
        doneWorkBytes += attachmentBytes
    }

    /** Publishes the progress unless it looks the same on screen as the last one. */
    private fun publishIfVisiblyChanged(copyingFileName: String?, bytesInProgress: Long) {
        val doneFraction = when {
            totalWorkBytes > 0 -> ((doneWorkBytes + bytesInProgress).toFloat() / totalWorkBytes).coerceIn(0f, 1f)
            totalNoteCount > 0 -> handledNoteCount.toFloat() / totalNoteCount
            else -> 0f
        }
        val progress = ImportProgress.Importing(handledNoteCount, totalNoteCount, doneFraction, copyingFileName)
        val previous = lastPublished
        val looksTheSame = previous != null &&
            previous.handledNoteCount == progress.handledNoteCount &&
            previous.copyingFileName == progress.copyingFileName &&
            wholePercentOf(previous.doneFraction) == wholePercentOf(progress.doneFraction)
        if (looksTheSame) return
        lastPublished = progress
        publish(progress)
    }

    /** Rounds a fraction down to the percentage shown on screen. */
    private fun wholePercentOf(fraction: Float): Int = (fraction * WHOLE_PERCENT).toInt()
}
