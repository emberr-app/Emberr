// Reads the picked files and converts them to notes and canvases, before anything is saved.
package com.emberr.domain.importer.notes

import com.emberr.domain.importer.DocumentLinkedNoteFiles
import com.emberr.domain.importer.ImportFile
import com.emberr.domain.importer.ImportPaths
import com.emberr.domain.importer.ImportedLinkTargets
import com.emberr.domain.importer.PickedImportFiles
import com.emberr.domain.importer.TextFileDecoder
import com.emberr.domain.importer.canvas.ConvertedCanvas
import com.emberr.domain.importer.canvas.ObsidianCanvasConverter
import com.emberr.domain.importer.markdown.ConvertedNote
import com.emberr.domain.importer.markdown.ImportedNoteConverter
import com.emberr.domain.importer.newImportId
import com.emberr.domain.model.CanvasBlock

/** A note or canvas file, with the id it is saved under. */
internal class PlannedNote(val file: ImportFile, val noteId: String) {
    val path: String get() = file.relativePath

    /** The file's share of the import's progress; an empty file still counts. */
    val workBytes: Long get() = file.sizeBytes.coerceAtLeast(1)
}

/** The converted notes and canvases by note id, and the attachment files by path. */
internal class ConvertedFiles(
    val plannedNotes: List<PlannedNote>,
    val notesById: Map<String, ConvertedNote>,
    val canvasesById: Map<String, ConvertedCanvas>,
    val attachmentFilesByPath: Map<String, ImportFile>
) {
    val embeddedCanvasNoteIds: Set<String> = notesById.values
        .flatMap { note -> note.blocks.filterIsInstance<CanvasBlock>() }
        .map { canvasBlock -> canvasBlock.canvasNoteId }
        .toSet()

    /** Returns the paths of the attachments that no note or canvas shows, in alphabetical order. */
    fun unlinkedAttachmentPaths(): List<String> {
        val pathsInNotes = notesById.values.flatMap { note -> note.pendingAttachments.map { it.relativePath } }
        val pathsInCanvases = canvasesById.values.flatMap { canvas -> canvas.pendingImages.map { it.relativePath } }
        return (attachmentFilesByPath.keys - pathsInNotes.toSet() - pathsInCanvases.toSet()).sorted()
    }
}

/** Converts the files of one import; a file that can't be read or converted is listed as failed. */
internal class ImportedFilesConverter(private val failures: ImportFailures, private val now: Long) {

    /** Sorts the files into notes, canvases and attachments, and converts the notes and canvases. */
    suspend fun convert(pickedFiles: PickedImportFiles): ConvertedFiles {
        val allNoteFiles = pickedFiles.noteFiles
        val markdownTextsByPath = DocumentLinkedNoteFiles.readableMarkdownTextsOf(allNoteFiles)
        val documentPaths = if (pickedFiles.savesFileLinkedNotesAsDocuments) {
            DocumentLinkedNoteFiles.pathsLinkedOnlyAsDocuments(markdownTextsByPath)
        } else {
            emptySet()
        }
        val plannedNotes = allNoteFiles
            .filterNot { file -> file.relativePath in documentPaths }
            .map { file -> PlannedNote(file = file, noteId = newImportId()) }
        val attachmentFilesByPath = pickedFiles.files
            .filter { file -> !ImportPaths.isNoteFile(file.relativePath) || file.relativePath in documentPaths }
            .associateBy { file -> file.relativePath }
        val linkTargets = ImportedLinkTargets(
            noteIdsByPath = plannedNotes.distinctBy { it.path }.associate { it.path to it.noteId },
            attachmentPaths = attachmentFilesByPath.keys
        )

        val (plannedCanvases, plannedMarkdownNotes) = plannedNotes.partition { ImportPaths.isCanvasFile(it.path) }
        val notesById = convertNotes(plannedMarkdownNotes, markdownTextsByPath, linkTargets)
        val noteTitlesById = notesById.mapValues { (_, note) -> note.title }
        val canvasesById = convertCanvases(plannedCanvases, noteTitlesById, linkTargets)
        return ConvertedFiles(plannedNotes, notesById, canvasesById, attachmentFilesByPath)
    }

    /** Converts the Markdown and text files, using the texts that were already read. */
    private suspend fun convertNotes(
        plannedNotes: List<PlannedNote>,
        markdownTextsByPath: Map<String, String>,
        linkTargets: ImportedLinkTargets
    ): Map<String, ConvertedNote> {
        val notesById = mutableMapOf<String, ConvertedNote>()
        for (plannedNote in plannedNotes) {
            failures.recordFailureOf(plannedNote.path) {
                notesById[plannedNote.noteId] = ImportedNoteConverter.convert(
                    relativePath = plannedNote.path,
                    content = markdownTextsByPath[plannedNote.path] ?: TextFileDecoder.decode(plannedNote.file.readBytes()),
                    linkResolver = linkTargets.resolverFor(plannedNote.path),
                    now = now
                )
            }
        }
        return notesById
    }

    /** Converts the canvas files, showing linked notes by their titles. */
    private suspend fun convertCanvases(
        plannedCanvases: List<PlannedNote>,
        noteTitlesById: Map<String, String>,
        linkTargets: ImportedLinkTargets
    ): Map<String, ConvertedCanvas> {
        val canvasesById = mutableMapOf<String, ConvertedCanvas>()
        for (plannedCanvas in plannedCanvases) {
            failures.recordFailureOf(plannedCanvas.path) {
                canvasesById[plannedCanvas.noteId] = ObsidianCanvasConverter.convert(
                    canvasJson = TextFileDecoder.decode(plannedCanvas.file.readBytes()),
                    linkResolver = linkTargets.resolverFor(plannedCanvas.path),
                    noteTitlesById = noteTitlesById,
                    now = now
                )
            }
        }
        return canvasesById
    }
}
