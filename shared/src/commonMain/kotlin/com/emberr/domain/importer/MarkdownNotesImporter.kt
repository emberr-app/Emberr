// Imports text, Markdown and Obsidian canvas files, with their folders and attachments, as notes and canvases.
package com.emberr.domain.importer

import com.emberr.data.local.room.entity.FolderEntity
import com.emberr.data.local.room.entity.NoteMetadataEntity
import com.emberr.domain.canvas.CanvasContent
import com.emberr.domain.canvas.CanvasRepository
import com.emberr.domain.importer.notes.AttachmentCopier
import com.emberr.domain.importer.notes.ConvertedFiles
import com.emberr.domain.importer.notes.CreatedItemsRemover
import com.emberr.domain.importer.notes.ImportDestination
import com.emberr.domain.importer.notes.ImportFailures
import com.emberr.domain.importer.notes.ImportListeners
import com.emberr.domain.importer.notes.ImportedFilesConverter
import com.emberr.domain.importer.notes.ImportedNoteSaver
import com.emberr.domain.importer.notes.ImportedPropertySaver
import com.emberr.domain.importer.notes.ItemsCreatedByImport
import com.emberr.domain.model.NoteContent
import com.emberr.domain.reminders.ReminderRescheduler
import com.emberr.domain.repository.NoteRepository
import com.emberr.domain.repository.PropertyRepository
import com.emberr.domain.util.media.MediaStorageHelper
import com.emberr.domain.util.media.WebImageFetcher
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Runs one import at a time and reports its progress; stopping it removes everything it added. */
class MarkdownNotesImporter(
    private val repository: NoteRepository,
    private val propertyRepository: PropertyRepository,
    private val canvasRepository: CanvasRepository,
    private val mediaStorageHelper: MediaStorageHelper,
    private val webImageFetcher: WebImageFetcher,
    private val reminderRescheduler: ReminderRescheduler,
    private val appScope: CoroutineScope
) {

    private val _progress = MutableStateFlow<ImportProgress>(ImportProgress.NotStarted)
    val progress: StateFlow<ImportProgress> = _progress.asStateFlow()

    private val createdItemsRemover = CreatedItemsRemover(repository, propertyRepository, mediaStorageHelper)
    private var importJob: Job? = null

    /** Imports the files in the background into the space, inside the target folder or at the top level for null. */
    fun startImport(pickedFiles: PickedImportFiles, spaceId: String, targetFolderId: String? = null) {
        _progress.value = ImportProgress.Importing(handledNoteCount = 0, totalNoteCount = pickedFiles.noteFiles.size, doneFraction = 0f)
        // Imports the files even if the screen closes, then schedules reminders and indexes the saved notes
        importJob = appScope.launch {
            val savedNotes = mutableListOf<Pair<NoteMetadataEntity, NoteContent>>()
            val savedCanvases = mutableListOf<Pair<String, CanvasContent>>()
            val noteIdsByPath = mutableMapOf<String, String>()
            val result = try {
                pickedFiles.use { files ->
                    importFiles(
                        pickedFiles = files,
                        spaceId = spaceId,
                        targetFolderId = targetFolderId,
                        onFileImported = { path, noteId -> noteIdsByPath[path] = noteId },
                        onCanvasSaved = { noteId, canvas -> savedCanvases += noteId to canvas },
                        onNoteSaved = { metadata, content -> savedNotes += metadata to content }
                    )
                }
            } catch (cancellation: CancellationException) {
                _progress.value = ImportProgress.Stopped
                throw cancellation
            } catch (_: Throwable) {
                ImportResult(
                    spaceId = spaceId,
                    importedNoteCount = savedNotes.size + savedCanvases.size,
                    createdFolderCount = 0,
                    copiedAttachmentCount = 0,
                    failedNames = emptyList(),
                    stoppedEarly = true
                )
            }
            withContext(NonCancellable) {
                reminderRescheduler.rescheduleUpcomingReminders()
                _progress.value = ImportProgress.Finished(result, noteIdsByPath)
                savedNotes.forEach { (metadata, content) -> repository.indexNote(metadata, content) }
                savedCanvases.forEach { (noteId, canvas) -> repository.indexCanvas(noteId, canvas) }
            }
        }
    }

    /** Stops the running import; what it created is removed in the background. */
    fun stopImport() {
        if (_progress.value !is ImportProgress.Importing) return
        _progress.value = ImportProgress.Stopping
        importJob?.cancel()
    }

    /** Forgets an import that has ended, so its result isn't shown again. */
    fun clearFinishedImport() {
        if (_progress.value is ImportProgress.Finished || _progress.value == ImportProgress.Stopped) {
            _progress.value = ImportProgress.NotStarted
        }
    }

    /** Imports the files and returns the result, deleting everything it created when it is cancelled. */
    suspend fun importFiles(
        pickedFiles: PickedImportFiles,
        spaceId: String,
        targetFolderId: String? = null,
        onFileImported: (path: String, noteId: String) -> Unit = { _, _ -> },
        onCanvasSaved: (String, CanvasContent) -> Unit = { _, _ -> },
        onNoteSaved: (NoteMetadataEntity, NoteContent) -> Unit = { _, _ -> }
    ): ImportResult {
        val createdItems = ItemsCreatedByImport()
        val listeners = ImportListeners(onFileImported, onCanvasSaved, onNoteSaved)
        return try {
            importFilesRecordingCreatedItems(pickedFiles, spaceId, targetFolderId, createdItems, listeners)
        } catch (cancellation: CancellationException) {
            withContext(NonCancellable) { createdItemsRemover.delete(createdItems) }
            throw cancellation
        }
    }

    /** Converts and saves the notes, canvases, folders and attachments, noting each created item so it can be undone. */
    private suspend fun importFilesRecordingCreatedItems(
        pickedFiles: PickedImportFiles,
        spaceId: String,
        targetFolderId: String?,
        createdItems: ItemsCreatedByImport,
        listeners: ImportListeners
    ): ImportResult {
        val now = System.currentTimeMillis()
        val failures = ImportFailures()
        val convertedFiles = ImportedFilesConverter(failures, now).convert(pickedFiles)
        val categoryIdsByKey = createCalendarCategories(convertedFiles, createdItems)
        val progressTracker = progressTrackerFor(convertedFiles)
        val folderIdsByPath = if (pickedFiles.createsFolders) {
            createFolders(listedNotePathsOf(convertedFiles), spaceId, now, failures, createdItems)
        } else {
            emptyMap()
        }
        val destination = ImportDestination(spaceId, targetFolderId, folderIdsByPath)
        val attachmentCopier = AttachmentCopier(
            mediaStorageHelper = mediaStorageHelper,
            webImageFetcher = webImageFetcher,
            attachmentFilesByPath = convertedFiles.attachmentFilesByPath,
            progressTracker = progressTracker,
            createdItems = createdItems,
            failures = failures,
            now = now
        )
        val noteSaver = ImportedNoteSaver(
            repository = repository,
            canvasRepository = canvasRepository,
            propertySaver = ImportedPropertySaver(propertyRepository, spaceId, createdItems, now),
            attachmentCopier = attachmentCopier,
            categoryIdsByKey = categoryIdsByKey,
            destination = destination,
            listeners = listeners,
            createdItems = createdItems,
            failures = failures,
            now = now
        )

        saveConvertedFiles(convertedFiles, noteSaver, progressTracker)
        val unlinkedAttachmentPaths = convertedFiles.unlinkedAttachmentPaths()
        if (unlinkedAttachmentPaths.isNotEmpty()) {
            noteSaver.saveUnlinkedAttachments(unlinkedAttachmentPaths, destination.folderIdFor(sharedTopFolderOf(pickedFiles.files)))
        }

        return ImportResult(
            spaceId = spaceId,
            importedNoteCount = noteSaver.savedNoteCount,
            createdFolderCount = folderIdsByPath.size,
            copiedAttachmentCount = attachmentCopier.savedFileCount,
            failedNames = failures.names
        )
    }

    /** Saves the converted notes and canvases one by one, moving the progress on after each file. */
    private suspend fun saveConvertedFiles(
        convertedFiles: ConvertedFiles,
        noteSaver: ImportedNoteSaver,
        progressTracker: ImportProgressTracker
    ) {
        for (plannedNote in convertedFiles.plannedNotes) {
            val convertedNote = convertedFiles.notesById[plannedNote.noteId]
            if (convertedNote != null) noteSaver.saveNote(plannedNote, convertedNote)

            val convertedCanvas = convertedFiles.canvasesById[plannedNote.noteId]
            if (convertedCanvas != null) {
                val isEmbeddedInANote = plannedNote.noteId in convertedFiles.embeddedCanvasNoteIds
                noteSaver.saveCanvas(plannedNote, convertedCanvas, isEmbeddedInANote)
            }
            progressTracker.noteHandled(plannedNote.workBytes)
        }
    }

    /** Finds or creates the calendar categories named in the notes' tasks, and returns their ids by key. */
    private suspend fun createCalendarCategories(
        convertedFiles: ConvertedFiles,
        createdItems: ItemsCreatedByImport
    ): Map<String, String> {
        val categoryNames = convertedFiles.notesById.values.flatMap { note -> note.taskCategoryNamesByBlockId.values }
        return ImportedCalendarCategories(repository).categoryIdsFor(categoryNames) { categoryId ->
            createdItems.categoryIds += categoryId
        }
    }

    /** Makes the tracker that publishes progress, except while the import is being stopped. */
    private fun progressTrackerFor(convertedFiles: ConvertedFiles): ImportProgressTracker {
        val noteBytes = convertedFiles.plannedNotes.sumOf { plannedNote -> plannedNote.workBytes }
        val attachmentBytes = convertedFiles.attachmentFilesByPath.values.sumOf { file -> file.sizeBytes }
        return ImportProgressTracker(
            totalNoteCount = convertedFiles.plannedNotes.size,
            totalWorkBytes = noteBytes + attachmentBytes,
            publish = { progress -> _progress.update { current -> if (current == ImportProgress.Stopping) current else progress } }
        )
    }

    /** Returns the paths of the notes shown in the notes list, which leaves out canvases embedded in a note. */
    private fun listedNotePathsOf(convertedFiles: ConvertedFiles): List<String> =
        convertedFiles.plannedNotes
            .filterNot { plannedNote -> plannedNote.noteId in convertedFiles.embeddedCanvasNoteIds }
            .map { plannedNote -> plannedNote.path }

    /** Creates the folders that hold the notes, parents first, and returns their ids by path. */
    private suspend fun createFolders(
        notePaths: List<String>,
        spaceId: String,
        now: Long,
        failures: ImportFailures,
        createdItems: ItemsCreatedByImport
    ): Map<String, String> {
        val folderIdsByPath = mutableMapOf<String, String>()
        val folderPaths = ImportPaths.folderPathsHoldingNotes(notePaths)
            .sortedWith(compareBy({ it.count { character -> character == '/' } }, { it }))

        for (folderPath in folderPaths) {
            val folderId = newImportId()
            failures.recordFailureOf(folderPath) {
                createdItems.folderIds += folderId
                repository.insertFolderInSpace(
                    spaceId,
                    FolderEntity(
                        folderId = folderId,
                        name = folderPath.substringAfterLast('/'),
                        parentFolderId = folderIdsByPath[ImportPaths.folderOf(folderPath)],
                        createdAt = now,
                        spaceId = spaceId
                    )
                )
                folderIdsByPath[folderPath] = folderId
            }
        }
        return folderIdsByPath
    }

    /** Returns the top folder that holds every file, or an empty path when they don't share one. */
    private fun sharedTopFolderOf(files: List<ImportFile>): String {
        val topFolders = files.map { file -> file.relativePath.substringBefore('/', missingDelimiterValue = "") }.toSet()
        return topFolders.singleOrNull().orEmpty()
    }
}
