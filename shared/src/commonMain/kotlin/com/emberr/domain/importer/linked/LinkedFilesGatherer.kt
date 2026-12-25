// Gathers the files that uploaded notes link to, asking the person where the app can't decide or look by itself.
package com.emberr.domain.importer.linked

import com.emberr.domain.importer.ImportFile
import com.emberr.domain.importer.ImportFolderReader
import com.emberr.domain.importer.PickedImportFiles
import kotlinx.coroutines.CancellationException

/** Everything one upload imports, and the names of linked files that weren't found. */
class FilesToImport(
    val pickedFiles: List<ImportFile>,
    val linkedFiles: List<ImportFile> = emptyList(),
    val missingNames: List<String> = emptyList()
)

/** Looks around the picked files on disk where the app may do that, and otherwise in a folder the person chooses. */
class LinkedFilesGatherer(
    private val nearbyFileReader: NearbyFileReader?,
    private val importFolderReader: ImportFolderReader?
) {

    /** Returns the picked files with the files they link to; ask shows a question and returns null when it is skipped. */
    suspend fun gather(
        pickedPaths: List<String>,
        pickedFiles: List<ImportFile>,
        ask: suspend (LinkedFilesQuestion) -> LinkedFilesAnswer?
    ): FilesToImport {
        if (pickedFiles.isEmpty()) return FilesToImport(pickedFiles)
        val scannedFiles = LinkScanner.scan(pickedFiles)
        if (nearbyFileReader == null) return gatherFromChosenFolder(scannedFiles, ask)

        val finder = nearbyFileReader.finderAround(pickedPaths) ?: finderWithoutFiles()
        return gatherFromNearbyFiles(LinkedFileCollector(finder, scannedFiles), ask)
    }

    /** Takes the attachments without asking, and the linked notes only when the person agrees. */
    private suspend fun gatherFromNearbyFiles(
        collector: LinkedFileCollector,
        ask: suspend (LinkedFilesQuestion) -> LinkedFilesAnswer?
    ): FilesToImport {
        val linkedNotes = collector.findLinkedNotes()
        if (linkedNotes.isEmpty()) return withAttachments(collector, linkedNotes)

        val answer = ask(LinkedFilesQuestion.ImportLinkedNotes(linkedNotes.size))
        val importsLinkedNotes = answer != null && answer.importsLinkedNotes
        return withAttachments(collector, if (importsLinkedNotes) linkedNotes else emptyList())
    }

    /** Asks for the folder of the linked files when there are any, and takes what is found there. */
    private suspend fun gatherFromChosenFolder(
        scannedFiles: List<ScannedFile>,
        ask: suspend (LinkedFilesQuestion) -> LinkedFilesAnswer?
    ): FilesToImport {
        val pickedFiles = scannedFiles.map { scannedFile -> scannedFile.file }
        val folderQuestion = folderQuestionFor(scannedFiles) ?: return FilesToImport(pickedFiles)
        val answer = ask(folderQuestion) ?: return FilesToImport(pickedFiles)

        val collector = LinkedFileCollector(finderInFolder(answer.folderLocation), scannedFiles)
        val linkedNotes = if (answer.importsLinkedNotes) collector.findLinkedNotes() else emptyList()
        return withAttachments(collector, linkedNotes)
    }

    /** Counts the linked files that weren't picked, or returns null when nothing is missing. */
    private suspend fun folderQuestionFor(scannedFiles: List<ScannedFile>): LinkedFilesQuestion.ChooseFolder? {
        val pickedFileFinder = ListedFileFinder(scannedFiles.map { scannedFile -> scannedFile.file }, topFolder = "")
        val attachmentLinks = mutableSetOf<String>()
        val noteLinks = mutableSetOf<String>()
        for (scannedFile in scannedFiles) {
            for (link in scannedFile.links.attachmentLinks + scannedFile.links.noteLinks) {
                val leadsToPickedNote = pickedFileFinder.noteFor(scannedFile.file.relativePath, link) != null
                if (leadsToPickedNote) continue
                if (LinkScanner.isAttachmentLink(link)) attachmentLinks += link else noteLinks += link
            }
        }
        if (attachmentLinks.isEmpty() && noteLinks.isEmpty()) return null
        return LinkedFilesQuestion.ChooseFolder(attachmentLinks.size, noteLinks.size)
    }

    /** Puts together the picked files, the linked notes and the attachments of both. */
    private suspend fun withAttachments(collector: LinkedFileCollector, linkedNotes: List<ImportFile>): FilesToImport {
        val attachments = collector.findAttachments(linkedNotes)
        return FilesToImport(
            pickedFiles = collector.placedFiles.map { placedFile -> placedFile.file },
            linkedFiles = linkedNotes + attachments.files,
            missingNames = attachments.missingNames
        )
    }

    /** Returns a finder for the chosen folder, or one that finds nothing when the folder can't be read. */
    private suspend fun finderInFolder(folderLocation: String?): LinkedFileFinder {
        val folder = readFolder(folderLocation)
        if (folder == null) return finderWithoutFiles()
        return ListedFileFinder(folder.files, topFolder = folder.pickedNames.firstOrNull().orEmpty())
    }

    /** Returns a finder that finds nothing, so every linked file is reported as missing. */
    private fun finderWithoutFiles(): LinkedFileFinder = ListedFileFinder(files = emptyList(), topFolder = "")

    /** Lists the folder's files, or returns null when it can't be read. */
    private suspend fun readFolder(folderLocation: String?): PickedImportFiles? {
        if (folderLocation == null || importFolderReader == null) return null
        return try {
            importFolderReader.readPickedFolder(folderLocation)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Exception) {
            error.printStackTrace()
            null
        }
    }
}
