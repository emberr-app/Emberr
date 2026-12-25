// Saves converted notes, canvases and unlinked attachments as notes in the space they are imported into.
package com.emberr.domain.importer.notes

import com.emberr.data.local.room.entity.NoteKind
import com.emberr.data.local.room.entity.NoteMetadataEntity
import com.emberr.domain.canvas.CanvasContent
import com.emberr.domain.canvas.CanvasRepository
import com.emberr.domain.importer.ImportFile
import com.emberr.domain.importer.ImportPaths
import com.emberr.domain.importer.ImportedCalendarCategories
import com.emberr.domain.importer.ImportedProperties
import com.emberr.domain.importer.canvas.ConvertedCanvas
import com.emberr.domain.importer.markdown.ConvertedNote
import com.emberr.domain.importer.markdown.PendingAttachment
import com.emberr.domain.importer.newImportId
import com.emberr.domain.model.CheckboxBlock
import com.emberr.domain.model.DocumentBlock
import com.emberr.domain.model.HeadingBlock
import com.emberr.domain.model.ImageBlock
import com.emberr.domain.model.NoteBlock
import com.emberr.domain.model.NoteContent
import com.emberr.domain.model.generateSnippet
import com.emberr.domain.repository.NoteRepository

private const val UNLINKED_ATTACHMENTS_TITLE = "Unlinked attachments"
private const val ATTACHMENT_FOLDER_HEADING_LEVEL = 2

/** Where imported notes go: the folder created for their path, or else the target folder, which is the top level for null. */
internal class ImportDestination(
    val spaceId: String,
    private val targetFolderId: String?,
    private val folderIdsByPath: Map<String, String>
) {
    /** Returns the id of the folder at the path, or the target folder when none was created for it. */
    fun folderIdFor(folderPath: String): String? = folderIdsByPath[folderPath] ?: targetFolderId
}

/** Called after each saved item, so the caller can index the notes and find them by file path. */
internal class ImportListeners(
    val onFileImported: (path: String, noteId: String) -> Unit,
    val onCanvasSaved: (String, CanvasContent) -> Unit,
    val onNoteSaved: (NoteMetadataEntity, NoteContent) -> Unit
)

/** Saves the notes and canvases of one import, listing those that can't be saved as failed. */
internal class ImportedNoteSaver(
    private val repository: NoteRepository,
    private val canvasRepository: CanvasRepository,
    private val propertySaver: ImportedPropertySaver,
    private val attachmentCopier: AttachmentCopier,
    private val categoryIdsByKey: Map<String, String>,
    private val destination: ImportDestination,
    private val listeners: ImportListeners,
    private val createdItems: ItemsCreatedByImport,
    private val failures: ImportFailures,
    private val now: Long
) {

    /** The number of notes and canvases saved from files so far. */
    var savedNoteCount = 0
        private set

    /** Saves a note with its properties, calendar categories, attachments and web images. */
    suspend fun saveNote(plannedNote: PlannedNote, convertedNote: ConvertedNote) {
        failures.recordFailureOf(plannedNote.path) {
            val details = ImportedProperties.detailsOf(convertedNote.frontMatter, convertedNote.inlineTags)
            val propertyBlocks = propertySaver.propertyBlocksFor(details.properties)
            val blocksWithCategories = withTaskCategories(convertedNote.blocks, convertedNote.taskCategoryNamesByBlockId)
            val blocksWithAttachments = attachmentCopier.withAttachmentsCopied(blocksWithCategories, convertedNote.pendingAttachments)
            val blocks = propertyBlocks + attachmentCopier.withWebImagesDownloaded(blocksWithAttachments, convertedNote.pendingWebImages)
            val metadata = noteMetadata(
                noteId = plannedNote.noteId,
                title = convertedNote.title,
                folderId = destination.folderIdFor(ImportPaths.folderOf(plannedNote.path)),
                createdAt = details.createdAt ?: fileDateOf(plannedNote.file),
                snippet = generateSnippet(blocks)
            )
            saveMarkdownNote(metadata, NoteContent(blocks = blocks))
            finishFile(plannedNote)
        }
    }

    /** Saves a canvas with its images; one shown inside a note stays out of the folders. */
    suspend fun saveCanvas(plannedNote: PlannedNote, convertedCanvas: ConvertedCanvas, isEmbeddedInANote: Boolean) {
        failures.recordFailureOf(plannedNote.path) {
            val content = attachmentCopier.withCanvasImagesCopied(convertedCanvas)
            val metadata = noteMetadata(
                noteId = plannedNote.noteId,
                title = ImportPaths.noteTitleOf(plannedNote.path),
                folderId = if (isEmbeddedInANote) null else destination.folderIdFor(ImportPaths.folderOf(plannedNote.path)),
                createdAt = fileDateOf(plannedNote.file),
                kind = NoteKind.CANVAS,
                isSubNote = isEmbeddedInANote
            )
            createdItems.noteIds += metadata.noteId
            repository.saveNoteInSpace(destination.spaceId, metadata, NoteContent(blocks = emptyList()))
            canvasRepository.saveChanges(plannedNote.noteId, content, stampNoteUpdatedAt = false)
            listeners.onCanvasSaved(plannedNote.noteId, content)
            finishFile(plannedNote)
        }
    }

    /** Saves one note that shows the attachments no imported note links to, grouped by their folders. */
    suspend fun saveUnlinkedAttachments(attachmentPaths: List<String>, folderId: String?) {
        failures.recordFailureOf(UNLINKED_ATTACHMENTS_TITLE) {
            val (emptyBlocks, pendingAttachments) = unlinkedAttachmentBlocks(attachmentPaths)
            val blocks = attachmentCopier.withAttachmentsCopied(emptyBlocks, pendingAttachments)
            val metadata = noteMetadata(
                noteId = newImportId(),
                title = UNLINKED_ATTACHMENTS_TITLE,
                folderId = folderId,
                createdAt = now,
                snippet = generateSnippet(blocks)
            )
            saveMarkdownNote(metadata, NoteContent(blocks = blocks))
        }
    }

    /** Saves the note after recording its id, so stopping the import can remove it. */
    private suspend fun saveMarkdownNote(metadata: NoteMetadataEntity, content: NoteContent) {
        createdItems.noteIds += metadata.noteId
        repository.saveNoteInSpace(destination.spaceId, metadata, content)
        listeners.onNoteSaved(metadata, content)
    }

    /** Counts the file as imported and reports its note id. */
    private fun finishFile(plannedNote: PlannedNote) {
        listeners.onFileImported(plannedNote.path, plannedNote.noteId)
        savedNoteCount++
    }

    /** Returns the blocks for the attachments, with a heading for each folder, and the files to copy into them. */
    private fun unlinkedAttachmentBlocks(attachmentPaths: List<String>): Pair<List<NoteBlock>, List<PendingAttachment>> {
        val blocks = mutableListOf<NoteBlock>()
        val pendingAttachments = mutableListOf<PendingAttachment>()
        for ((folderPath, pathsInFolder) in attachmentPaths.groupBy(ImportPaths::folderOf)) {
            if (folderPath.isNotEmpty()) {
                blocks += HeadingBlock(id = newImportId(), text = folderPath, level = ATTACHMENT_FOLDER_HEADING_LEVEL, updatedAt = now)
            }
            for (attachmentPath in pathsInFolder) {
                val block = emptyBlockForAttachment(attachmentPath)
                blocks += block
                pendingAttachments += PendingAttachment(blockId = block.id, relativePath = attachmentPath)
            }
        }
        return blocks to pendingAttachments
    }

    /** Returns an image or document block that has no file yet. */
    private fun emptyBlockForAttachment(attachmentPath: String): NoteBlock {
        if (ImportPaths.isImageFile(attachmentPath)) return ImageBlock(id = newImportId(), updatedAt = now)
        return DocumentBlock(id = newImportId(), fileName = attachmentPath.substringAfterLast('/'), updatedAt = now)
    }

    /** Gives checkbox blocks the calendar category named in their text. */
    private fun withTaskCategories(blocks: List<NoteBlock>, categoryNamesByBlockId: Map<String, String>): List<NoteBlock> {
        if (categoryNamesByBlockId.isEmpty()) return blocks
        return blocks.map { block ->
            val categoryName = categoryNamesByBlockId[block.id]
            val categoryId = if (categoryName == null) null else categoryIdsByKey[ImportedCalendarCategories.keyOf(categoryName)]
            if (block is CheckboxBlock && categoryId != null) block.copy(categoryId = categoryId) else block
        }
    }

    /** Returns when the file was last changed, or the import's time when that is unknown or in the future. */
    private fun fileDateOf(file: ImportFile): Long = file.lastModifiedAt?.coerceAtMost(now) ?: now

    /** Builds the saved details of an imported note. */
    private fun noteMetadata(
        noteId: String,
        title: String,
        folderId: String?,
        createdAt: Long,
        snippet: String = "",
        kind: NoteKind = NoteKind.NOTE,
        isSubNote: Boolean = false
    ): NoteMetadataEntity =
        NoteMetadataEntity(
            noteId = noteId,
            title = title,
            folderId = folderId,
            isDaily = false,
            dateString = null,
            createdAt = createdAt,
            updatedAt = now,
            filePath = "",
            snippet = snippet,
            spaceId = destination.spaceId,
            kind = kind,
            isSubNote = isSubNote
        )
}
