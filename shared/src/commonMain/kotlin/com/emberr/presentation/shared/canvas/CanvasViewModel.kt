// The canvas view model: loads, saves, duplicates, moves and copies the open canvas to another space, its title, favorite and trash state, and its AI search index.
package com.emberr.presentation.shared.canvas

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.emberr.data.local.prefs.SettingsManager
import com.emberr.data.local.room.entity.CanvasEdgeEntity
import com.emberr.data.local.room.entity.CanvasNodeEntity
import com.emberr.data.local.room.entity.CanvasNodeShape
import com.emberr.data.local.room.entity.CanvasNodeType
import com.emberr.data.local.room.entity.CanvasSide
import com.emberr.data.local.room.entity.CanvasStrokeEntity
import com.emberr.data.local.room.entity.CanvasStrokeTool
import com.emberr.domain.canvas.CanvasContent
import com.emberr.domain.canvas.CanvasLineStyle
import com.emberr.domain.canvas.CanvasStrokeStyle
import com.emberr.domain.canvas.CanvasTextStyle
import com.emberr.domain.canvas.CanvasToolSettingsStore
import com.emberr.domain.canvas.CanvasRepository
import com.emberr.domain.canvas.CanvasStrokePoint
import com.emberr.domain.canvas.CanvasStrokePoints
import com.emberr.domain.canvas.CanvasViewPosition
import com.emberr.domain.canvas.CanvasViewPositionStore
import com.emberr.domain.canvas.cleanedEdgeLabel
import com.emberr.domain.canvas.isFreeText
import com.emberr.domain.canvas.isGroup
import com.emberr.domain.canvas.isInside
import com.emberr.domain.canvas.withGroupMembers
import com.emberr.domain.canvas.withTextStyle
import com.emberr.domain.model.NoteContent
import com.emberr.domain.repository.NoteRepository
import com.emberr.domain.duplicate.NoteDuplicator
import com.emberr.domain.duplicate.canBeDuplicated
import com.emberr.domain.favorites.canBeFavorited
import com.emberr.domain.move.NO_NOTE_DESTINATION_CHOICES
import com.emberr.domain.move.NoteDestination
import com.emberr.domain.move.NoteDestinationChoices
import com.emberr.domain.move.NoteDestinationLister
import com.emberr.domain.move.NotePlaces
import com.emberr.domain.move.moveNotesTo
import com.emberr.domain.util.media.ClipboardImage
import com.emberr.domain.util.media.ImageClipboard
import com.emberr.domain.util.media.MediaInfo
import com.emberr.domain.util.media.MediaStorageHelper
import com.emberr.domain.util.media.readImagePixelSize
import com.emberr.presentation.shared.components.text.CANVAS_GROUP_DEFAULT_TITLE
import com.emberr.presentation.shared.editor.ActiveEditorRegistry
import com.emberr.presentation.shared.editor.UnsavedWorkHolder
import com.emberr.presentation.shared.move.copiedToSpaceMessage
import com.emberr.presentation.shared.move.movedToMessage
import com.emberr.domain.util.sync.SyncCoordinator
import com.emberr.domain.util.sync.NoteSyncEvent
import com.emberr.domain.util.sync.SyncEventBus
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.canvas_could_not_duplicate
import emberr.shared.generated.resources.canvas_duplicated
import emberr.shared.generated.resources.canvas_images_pasted
import emberr.shared.generated.resources.editor_failed_to_paste_image
import emberr.shared.generated.resources.editor_image_pasted
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.CancellationException
import com.emberr.presentation.shared.components.text.couldNotMoveToTrashMessage
import com.emberr.presentation.shared.components.text.movedToTrashMessage
import com.emberr.domain.util.system.showNativeToast
import java.util.UUID
import org.jetbrains.compose.resources.getPluralString
import org.jetbrains.compose.resources.getString

private const val SAVE_DELAY_MILLIS = 500L

/** Loads a canvas, keeps its undo steps and saves its changes. */
class CanvasViewModel(
    private val canvasRepository: CanvasRepository,
    private val noteRepository: NoteRepository,
    private val viewPositionStore: CanvasViewPositionStore,
    private val toolSettingsStore: CanvasToolSettingsStore,
    private val settingsManager: SettingsManager,
    private val mediaStorageHelper: MediaStorageHelper,
    private val canvasBlockPlacer: CanvasBlockPlacer,
    private val noteDuplicator: NoteDuplicator,
    private val noteDestinationLister: NoteDestinationLister,
    private val appScope: CoroutineScope
) : ViewModel(), UnsavedWorkHolder {

    private val _canvas = MutableStateFlow(CanvasContent())
    val canvas: StateFlow<CanvasContent> = _canvas.asStateFlow()

    private val _isAddingImage = MutableStateFlow(false)
    val isAddingImage: StateFlow<Boolean> = _isAddingImage.asStateFlow()

    private var noteId: String? = null
    private val loadedNoteId = MutableStateFlow<String?>(null)

    @OptIn(ExperimentalCoroutinesApi::class)
    private val loadedMetadata = loadedNoteId
        .flatMapLatest { id -> if (id == null) flowOf(null) else noteRepository.observeNoteMetadata(id) }

    val title: StateFlow<String> = loadedMetadata
        .map { it?.title.orEmpty() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), "")

    val isFavorite: StateFlow<Boolean> = loadedMetadata
        .map { it?.isFavorite == true }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    val canBeFavorited: StateFlow<Boolean> = loadedMetadata
        .map { metadata -> metadata == null || metadata.canBeFavorited() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)

    val canBeDuplicated: StateFlow<Boolean> = loadedMetadata
        .map { metadata -> metadata?.canBeDuplicated() == true }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    /** Where the open canvas can be moved to in its space, and copied to in the other spaces. */
    val destinationChoices: StateFlow<NoteDestinationChoices> = noteDestinationLister
        .observeChoicesFor(loadedMetadata)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), NO_NOTE_DESTINATION_CHOICES)
    private val unsavedNodes = LinkedHashMap<String, CanvasNodeEntity>()
    private val unsavedEdges = LinkedHashMap<String, CanvasEdgeEntity>()
    private val unsavedStrokes = LinkedHashMap<String, CanvasStrokeEntity>()
    private val nodesBeingSaved = LinkedHashMap<String, CanvasNodeEntity>()
    private val edgesBeingSaved = LinkedHashMap<String, CanvasEdgeEntity>()
    private val strokesBeingSaved = LinkedHashMap<String, CanvasStrokeEntity>()
    private var saveJob: Job? = null
    private var lastStartedSave: Job? = null
    private val history = CanvasHistory()
    private var textEditStepNodeId: String? = null
    private var labelEditStepEdgeId: String? = null
    private var freeTextCreatedInOpenStepId: String? = null
    private var lastIndexedSignature: Int? = null
    private var needsIndexBaseline = true

    init {
        ActiveEditorRegistry.registerCanvas(this)
        viewModelScope.launch {
            SyncEventBus.events.filterIsInstance<NoteSyncEvent.NoteChanged>().collect { event ->
                if (event.entityId == noteId) reloadFromDatabase()
            }
        }
        viewModelScope.launch {
            canvasRepository.locallySavedNoteIds.collect { savedNoteId ->
                if (savedNoteId == noteId) reloadFromDatabase()
            }
        }
    }

    /** Reads the open canvas note's title from the database, or returns an empty string if none is open. */
    suspend fun currentTitle(): String {
        val targetNoteId = noteId ?: return ""
        return noteRepository.getNoteById(targetNoteId)?.title.orEmpty()
    }

    /** Saves a new title for the open canvas note in the background and refreshes its AI search index. */
    fun renameCanvas(newTitle: String) {
        val targetNoteId = noteId ?: return
        // Saves the title and re-indexes the canvas in the app scope, so both finish even if the canvas closes.
        appScope.launch(Dispatchers.IO) {
            writeCanvasTitle(targetNoteId, newTitle)
            noteRepository.indexCanvas(targetNoteId, _canvas.value)
            lastIndexedSignature = indexSignatureOf(_canvas.value)
        }
    }

    /** Saves a new title for the open canvas note in the background without re-indexing, for a title still being typed. */
    fun saveCanvasTitle(newTitle: String) {
        val targetNoteId = noteId ?: return
        // Writes the title in the app scope, so it finishes even if the canvas closes.
        appScope.launch(Dispatchers.IO) { writeCanvasTitle(targetNoteId, newTitle) }
    }

    /** Writes the canvas note's new title and keeps its content as it is. */
    private suspend fun writeCanvasTitle(targetNoteId: String, newTitle: String) {
        SyncCoordinator.mutex.withLock {
            val metadata = noteRepository.getNoteById(targetNoteId) ?: return@withLock
            val content = noteRepository.getNoteContent(targetNoteId) ?: NoteContent(blocks = emptyList())
            noteRepository.saveNote(metadata.copy(title = newTitle, titleUpdatedAt = System.currentTimeMillis()), content)
        }
    }

    /** Flips the open canvas note between favorite and not favorite and saves it in the background. */
    fun toggleFavorite() {
        val targetNoteId = noteId ?: return
        appScope.launch(Dispatchers.IO) {
            SyncCoordinator.mutex.withLock {
                val metadata = noteRepository.getNoteById(targetNoteId) ?: return@withLock
                val content = noteRepository.getNoteContent(targetNoteId) ?: NoteContent(blocks = emptyList())
                noteRepository.saveNote(
                    metadata.copy(isFavorite = !metadata.isFavorite, favoriteUpdatedAt = System.currentTimeMillis()),
                    content
                )
            }
        }
    }

    /** Saves the canvas's queued changes, then a numbered copy of it, and shows whether the copy was made. */
    fun duplicateCanvas() {
        val targetNoteId = noteId ?: return
        saveJob?.cancel()
        val lastSave = saveUnsavedChanges()
        // Copies on the app scope so closing the canvas can't stop the copy halfway
        appScope.launch(Dispatchers.Main) {
            lastSave?.join()
            val isDuplicated = noteDuplicator.duplicateOne(targetNoteId)
            val message = if (isDuplicated) Res.string.canvas_duplicated else Res.string.canvas_could_not_duplicate
            showNativeToast(getString(message))
        }
    }

    /** Moves the canvas into the destination folder of its space, or to its top level, and says where it went. */
    fun moveCanvas(destination: NoteDestination) {
        val targetNoteId = noteId ?: return
        // Moves on the app scope so closing the canvas can't stop the move halfway
        appScope.launch(Dispatchers.Main) {
            if (noteRepository.moveNotesTo(listOf(targetNoteId), destination)) showNativeToast(movedToMessage(destination))
        }
    }

    /** Lists the places in every space, the canvas's own first, and a few recent ones in its space to suggest. */
    suspend fun movePlaces(): NotePlaces = noteDestinationLister.loadMovePlaces(listOfNotNull(noteId))

    /** Saves the canvas's queued changes, then copies it into another space and says whether it worked. */
    fun copyCanvasToSpace(destination: NoteDestination) {
        val targetNoteId = noteId ?: return
        saveJob?.cancel()
        val lastSave = saveUnsavedChanges()
        // Copies on the app scope so closing the canvas can't stop the copy halfway
        appScope.launch(Dispatchers.Main) {
            lastSave?.join()
            val copyCount = noteDuplicator.copyToSpace(listOf(targetNoteId), destination)
            showNativeToast(copiedToSpaceMessage(copyCount, destination.spaceName))
        }
    }

    /** Saves pending changes, moves the open canvas note to the trash, shows a toast and then calls onMoved. */
    fun moveCanvasToTrash(onMoved: () -> Unit) {
        val targetNoteId = noteId ?: return
        saveJob?.cancel()
        saveUnsavedChanges()
        viewModelScope.launch {
            val trashedTitle = try {
                withContext(Dispatchers.IO) {
                    SyncCoordinator.mutex.withLock {
                        val metadata = noteRepository.getNoteById(targetNoteId) ?: return@withLock null
                        val content = noteRepository.getNoteContent(targetNoteId) ?: NoteContent(blocks = emptyList())
                        val now = System.currentTimeMillis()
                        noteRepository.saveNote(metadata.copy(trashedAt = now, updatedAt = now), content)
                        metadata.title
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                e.printStackTrace()
                showNativeToast(couldNotMoveToTrashMessage())
                return@launch
            }
            if (trashedTitle != null) showNativeToast(movedToTrashMessage(trashedTitle))
            onMoved()
        }
    }

    /** Opens a canvas note: saves and resets the previous one if it changed, then loads the new one from the database. */
    fun loadCanvas(noteId: String) {
        if (this.noteId != noteId) {
            saveJob?.cancel()
            saveUnsavedChanges()
            indexInBackgroundIfChanged()
            lastIndexedSignature = null
            needsIndexBaseline = true
            this.noteId = noteId
            loadedNoteId.value = noteId
            history.clear()
            textEditStepNodeId = null
            labelEditStepEdgeId = null
            _canvas.value = CanvasContent()
            viewModelScope.launch { canvasBlockPlacer.moveLeftoverBlocksOntoCanvas(noteId) }
        }
        viewModelScope.launch { reloadFromDatabase() }
    }

    /** Returns the last saved pan and zoom position for a canvas, or null if none was saved. */
    fun savedViewPosition(canvasNoteId: String): CanvasViewPosition? = viewPositionStore.load(canvasNoteId)

    /** Remembers the current pan and zoom position of a canvas so it reopens in the same place. */
    fun saveViewPosition(canvasNoteId: String, position: CanvasViewPosition) {
        viewPositionStore.save(canvasNoteId, position)
    }

    /** Returns the last used width, color and opacity for a drawing tool. */
    fun savedStrokeStyle(tool: CanvasStrokeTool): CanvasStrokeStyle = toolSettingsStore.loadStrokeStyle(tool)

    /** Remembers the width, color and opacity chosen for a drawing tool. */
    fun saveStrokeStyle(tool: CanvasStrokeTool, style: CanvasStrokeStyle) {
        toolSettingsStore.saveStrokeStyle(tool, style)
    }

    /** Returns the last used eraser size. */
    fun savedEraserRadius(): Float = toolSettingsStore.loadEraserRadius()

    /** Returns the last used style for free text on the canvas. */
    fun savedTextStyle(): CanvasTextStyle = toolSettingsStore.loadTextStyle()

    /** Returns the last used line pattern and arrow head setting for the line tool. */
    fun savedLineStyle(): CanvasLineStyle = toolSettingsStore.loadLineStyle()

    /** Remembers the line pattern and arrow head setting chosen for the line tool. */
    fun saveLineStyle(style: CanvasLineStyle) {
        toolSettingsStore.saveLineStyle(style)
    }

    /** Remembers the style chosen for free text on the canvas. */
    fun saveTextStyle(style: CanvasTextStyle) {
        toolSettingsStore.saveTextStyle(style)
    }

    /** Remembers the eraser size the user picked. */
    fun saveEraserRadius(radius: Float) {
        toolSettingsStore.saveEraserRadius(radius)
    }

    /** Returns whether the dot grid background is turned on for a canvas. */
    fun isDotGridVisible(canvasNoteId: String): Boolean = settingsManager.isCanvasDotGridVisible(canvasNoteId)

    /** Saves whether the dot grid background is shown for a canvas. */
    fun saveDotGridVisible(canvasNoteId: String, isVisible: Boolean) {
        settingsManager.saveCanvasDotGridVisible(canvasNoteId, isVisible)
    }

    /** Starts a new undo step from the current canvas and resets the text, label and new free text tracking. */
    fun beginUndoStep() {
        history.beginStep(_canvas.value)
        textEditStepNodeId = null
        labelEditStepEdgeId = null
        freeTextCreatedInOpenStepId = null
    }

    /** Ends text editing on a node and deletes it if it is free text that was left empty. */
    fun finishTextEditing(nodeId: String) {
        textEditStepNodeId = null
        freeTextCreatedInOpenStepId = null
        val node = _canvas.value.nodes.firstOrNull { it.nodeId == nodeId } ?: return
        if (node.isFreeText && node.text.isBlank()) deleteExactly(setOf(nodeId))
    }

    /** Takes back the last change by restoring the items to how they were before it. */
    fun undo() {
        val step = history.takeStepToUndo(_canvas.value) ?: return
        textEditStepNodeId = null
        labelEditStepEdgeId = null
        restoreStates(step.nodesBefore, step.edgesBefore, step.strokesBefore)
    }

    /** Applies the last undone change again by restoring the items to how they were after it. */
    fun redo() {
        val step = history.takeStepToRedo(_canvas.value) ?: return
        textEditStepNodeId = null
        labelEditStepEdgeId = null
        restoreStates(step.nodesAfter, step.edgesAfter, step.strokesAfter)
    }

    /** Adds a new empty card in the given area, grows a target group to fit it, and returns the new card's id. */
    fun createNode(
        worldRect: Rect,
        groupToGrowId: String? = null,
        shape: CanvasNodeShape = CanvasNodeShape.RECTANGLE
    ): String {
        beginUndoStep()
        val now = System.currentTimeMillis()
        val node = CanvasNodeEntity(
            nodeId = UUID.randomUUID().toString(),
            noteId = noteId.orEmpty(),
            x = worldRect.left,
            y = worldRect.top,
            width = worldRect.width.coerceAtLeast(CANVAS_MIN_NODE_WIDTH),
            height = worldRect.height.coerceAtLeast(CANVAS_MIN_NODE_HEIGHT),
            text = "",
            createdAt = now,
            updatedAt = now,
            shape = shape
        )
        _canvas.value = _canvas.value.copy(nodes = _canvas.value.nodes + node)
        rememberUnsavedNode(node)
        val groupToGrow = _canvas.value.nodes.firstOrNull { it.nodeId == groupToGrowId && it.isGroup }
        if (groupToGrow != null && !node.isInside(groupToGrow)) {
            val grownBounds = groupToGrow.worldRect.expandedToInclude(node.worldRect.inflate(CANVAS_GROUP_PADDING))
            setNodeBounds(groupToGrow.nodeId, grownBounds)
        }
        return node.nodeId
    }

    /** Copies the picked image files into app storage and adds them to the canvas around the given point. */
    fun addImagesFromFiles(urisOrPaths: List<String>, worldCenter: Offset) {
        val filesToAdd = urisOrPaths.filter { it.isNotBlank() }
        if (filesToAdd.isEmpty()) return
        addImages(worldCenter) { filesToAdd.mapNotNull { uriOrPath -> mediaStorageHelper.copyUriToInternalStorage(uriOrPath) } }
    }

    /** Saves any images on the clipboard into app storage and adds them to the canvas around the given point. */
    fun pasteImageFromClipboard(worldCenter: Offset) = addImages(worldCenter, announcesPasteResult = true) {
        ImageClipboard.readImages().mapNotNull { image ->
            when (image) {
                is ClipboardImage.FromFile -> mediaStorageHelper.copyUriToInternalStorage(image.uriOrPath)
                is ClipboardImage.FromPngBytes ->
                    mediaStorageHelper.saveBytesToInternalStorage(image.bytes, extension = "png", mimeType = "image/png")
            }
        }
    }

    /** Saves images with the given function, then places them as image cards in a grid centered on a point. */
    private fun addImages(worldCenter: Offset, announcesPasteResult: Boolean = false, saveToMediaFolder: suspend () -> List<MediaInfo>) {
        val targetNoteId = noteId ?: return
        if (_isAddingImage.value) return
        _isAddingImage.value = true
        viewModelScope.launch {
            try {
                val savedImages = withContext(Dispatchers.IO) {
                    saveToMediaFolder().map { mediaInfo ->
                        mediaInfo.localFileName to readImagePixelSize(mediaStorageHelper.getAbsoluteMediaPath(mediaInfo.localFileName))
                    }
                }
                if (announcesPasteResult) showNativeToast(pasteResultMessage(savedImages.size))
                if (savedImages.isEmpty() || noteId != targetNoteId) return@launch
                val cardSizes = savedImages.map { (_, pixelSize) -> canvasImageCardSize(pixelSize) }
                val grid = gridLayoutOf(cardSizes)
                val gridTopLeft = gridTopLeftCenteredOn(worldCenter, grid.size)
                beginUndoStep()
                val now = System.currentTimeMillis()
                val newNodes = savedImages.mapIndexed { index, (fileName, _) ->
                    canvasImageNode(targetNoteId, fileName, gridTopLeft + grid.topLeftCorners[index], cardSizes[index], now)
                }
                _canvas.value = _canvas.value.copy(nodes = _canvas.value.nodes + newNodes)
                newNodes.forEach { rememberUnsavedNode(it) }
            } finally {
                _isAddingImage.value = false
            }
        }
    }

    /** Returns the toast text for a paste: failed, one image pasted, or how many images were pasted. */
    private suspend fun pasteResultMessage(pastedCount: Int): String = when (pastedCount) {
        0 -> getString(Res.string.editor_failed_to_paste_image)
        1 -> getString(Res.string.editor_image_pasted)
        else -> getPluralString(Res.plurals.canvas_images_pasted, pastedCount, pastedCount)
    }

    /** Adds a new empty free text item at the given point with the given style and returns its id. */
    fun createFreeText(worldTopLeft: Offset, startingHeight: Float, style: CanvasTextStyle): String {
        beginUndoStep()
        val now = System.currentTimeMillis()
        val node = CanvasNodeEntity(
            nodeId = UUID.randomUUID().toString(),
            noteId = noteId.orEmpty(),
            x = worldTopLeft.x,
            y = worldTopLeft.y,
            width = CANVAS_FREE_TEXT_STARTING_WIDTH,
            height = startingHeight,
            text = "",
            createdAt = now,
            updatedAt = now,
            type = CanvasNodeType.FREE_TEXT
        ).withTextStyle(style)
        _canvas.value = _canvas.value.copy(nodes = _canvas.value.nodes + node)
        rememberUnsavedNode(node)
        freeTextCreatedInOpenStepId = node.nodeId
        return node.nodeId
    }

    /** Changes the style of a free text item, starting an undo step unless it was just created. */
    fun setFreeTextStyle(nodeId: String, style: CanvasTextStyle) {
        if (freeTextCreatedInOpenStepId != nodeId) beginUndoStep()
        updateNode(nodeId) { it.withTextStyle(style) }
    }

    /** Sets the width and height of a free text item. */
    fun setFreeTextSize(nodeId: String, width: Float, height: Float) = updateNode(nodeId) {
        it.copy(width = width, height = height)
    }

    /** Adds a group box around the given cards with some padding and returns its id, or null if no cards were given. */
    fun createGroup(memberNodeIds: Set<String>): String? {
        val members = _canvas.value.nodes.filter { it.nodeId in memberNodeIds }
        if (members.isEmpty()) return null
        beginUndoStep()
        val groupBounds = members.map { it.worldRect }
            .reduce { bounds, rect -> bounds.expandedToInclude(rect) }
            .inflate(CANVAS_GROUP_PADDING)
        val now = System.currentTimeMillis()
        val group = CanvasNodeEntity(
            nodeId = UUID.randomUUID().toString(),
            noteId = noteId.orEmpty(),
            x = groupBounds.left,
            y = groupBounds.top,
            width = groupBounds.width,
            height = groupBounds.height,
            text = CANVAS_GROUP_DEFAULT_TITLE,
            createdAt = now,
            updatedAt = now,
            type = CanvasNodeType.GROUP
        )
        _canvas.value = _canvas.value.copy(nodes = _canvas.value.nodes + group)
        rememberUnsavedNode(group)
        return group.nodeId
    }

    /** Moves the given cards from their start positions by the drag distance and queues them for saving. */
    fun moveNodes(startPositions: Map<String, Offset>, travel: Offset) {
        val now = System.currentTimeMillis()
        val movedNodes = mutableListOf<CanvasNodeEntity>()
        _canvas.value = _canvas.value.copy(
            nodes = _canvas.value.nodes.map { node ->
                val startPosition = startPositions[node.nodeId] ?: return@map node
                node.copy(x = startPosition.x + travel.x, y = startPosition.y + travel.y, updatedAt = now)
                    .also { movedNodes.add(it) }
            }
        )
        movedNodes.forEach { rememberUnsavedNode(it) }
    }

    /** Moves the given drawn strokes from their start positions by the drag distance and queues them for saving. */
    fun moveStrokes(startPositions: Map<String, Offset>, travel: Offset) {
        val now = System.currentTimeMillis()
        val movedStrokes = mutableListOf<CanvasStrokeEntity>()
        _canvas.value = _canvas.value.copy(
            strokes = _canvas.value.strokes.map { stroke ->
                val startPosition = startPositions[stroke.strokeId] ?: return@map stroke
                stroke.copy(x = startPosition.x + travel.x, y = startPosition.y + travel.y, updatedAt = now)
                    .also { movedStrokes.add(it) }
            }
        )
        movedStrokes.forEach { rememberUnsavedStroke(it) }
    }

    /** Sets a card's position and size to the given rectangle. */
    fun setNodeBounds(nodeId: String, bounds: Rect) = updateNode(nodeId) {
        it.copy(x = bounds.left, y = bounds.top, width = bounds.width, height = bounds.height)
    }

    /** Makes a card taller (or bigger for equal-sided shapes) when its text no longer fits; never shrinks it. */
    fun growNodeToFitText(nodeId: String, textHeight: Float) {
        val node = _canvas.value.nodes.firstOrNull { it.nodeId == nodeId } ?: return
        val neededHeight = node.shape.heightToFitText(node.width, node.height, textHeight)
        if (neededHeight <= node.height) return
        updateNode(nodeId) {
            if (it.shape.keepsEqualSides) it.copy(width = neededHeight, height = neededHeight)
            else it.copy(height = neededHeight)
        }
    }

    /** Changes a card's text, grouping all typing in one card into a single undo step. */
    fun updateNodeText(nodeId: String, text: String) {
        if (textEditStepNodeId != nodeId) {
            if (freeTextCreatedInOpenStepId != nodeId) beginUndoStep()
            textEditStepNodeId = nodeId
        }
        updateNode(nodeId) { it.copy(text = text) }
    }

    /** Changes a card's color as one undoable step. */
    fun setNodeColor(nodeId: String, colorName: String?) {
        beginUndoStep()
        updateNode(nodeId) { it.copy(color = colorName) }
    }

    /** Removes a group box but keeps the cards that were inside it. */
    fun ungroup(groupId: String) {
        beginUndoStep()
        deleteExactly(setOf(groupId))
    }

    /** Deletes the given cards, plus the cards inside any deleted group, as one undoable step. */
    fun deleteNodes(nodeIds: Set<String>) {
        beginUndoStep()
        deleteExactly(_canvas.value.withGroupMembers(nodeIds))
    }

    /** Deletes the given cards and erases the given drawn strokes. */
    fun deleteNodesAndStrokes(nodeIds: Set<String>, strokeIds: Set<String>) {
        deleteNodes(nodeIds)
        eraseStrokes(strokeIds)
    }

    /** Copies the given cards, strokes and arrows between them slightly offset, and returns the ids of the copies. */
    fun duplicateItems(nodeIds: Set<String>, strokeIds: Set<String>): CanvasItemIds? {
        val targetNoteId = noteId ?: return null
        val current = _canvas.value
        val copiedNodeIds = current.withGroupMembers(nodeIds)
        val originals = CanvasContent(
            nodes = current.nodes.filter { it.nodeId in copiedNodeIds },
            edges = current.edges.filter { it.fromNodeId in copiedNodeIds && it.toNodeId in copiedNodeIds },
            strokes = current.strokes.filter { it.strokeId in strokeIds }
        )
        if (originals.nodes.isEmpty() && originals.strokes.isEmpty()) return null
        beginUndoStep()
        val now = System.currentTimeMillis()
        val copies = originals.copiedForNote(targetNoteId, now) { UUID.randomUUID().toString() }
        val placedNodes = copies.nodes.mapIndexed { index, node ->
            val stackingOrderStamp = now + index
            node.copy(x = node.x + CANVAS_DUPLICATE_OFFSET, y = node.y + CANVAS_DUPLICATE_OFFSET, createdAt = stackingOrderStamp)
        }
        val placedEdges = copies.edges.map { it.copy(createdAt = now) }
        val placedStrokes = copies.strokes.mapIndexed { index, stroke ->
            val stackingOrderStamp = now + index
            stroke.copy(x = stroke.x + CANVAS_DUPLICATE_OFFSET, y = stroke.y + CANVAS_DUPLICATE_OFFSET, createdAt = stackingOrderStamp)
        }
        _canvas.value = current.copy(
            nodes = current.nodes + placedNodes,
            edges = current.edges + placedEdges,
            strokes = current.strokes + placedStrokes
        )
        placedNodes.forEach { rememberUnsavedNode(it) }
        placedEdges.forEach { rememberUnsavedEdge(it) }
        placedStrokes.forEach { rememberUnsavedStroke(it) }
        return CanvasItemIds(placedNodes.mapTo(HashSet()) { it.nodeId }, placedStrokes.mapTo(HashSet()) { it.strokeId })
    }

    /** Soft-deletes exactly the given cards and any arrows connected to them, without adding group members. */
    private fun deleteExactly(nodeIds: Set<String>) {
        val now = System.currentTimeMillis()
        val current = _canvas.value
        val (deletedNodes, remainingNodes) = current.nodes.partition { it.nodeId in nodeIds }
        if (deletedNodes.isEmpty()) return
        val (connectedEdges, remainingEdges) = current.edges.partition { it.fromNodeId in nodeIds || it.toNodeId in nodeIds }
        _canvas.value = current.copy(nodes = remainingNodes, edges = remainingEdges)
        deletedNodes.forEach { rememberUnsavedNode(it.copy(isDeleted = true, updatedAt = now)) }
        connectedEdges.forEach { rememberUnsavedEdge(it.copy(isDeleted = true, updatedAt = now)) }
    }

    /** Adds an arrow between two different cards, attached to the given sides. */
    fun createEdge(fromNodeId: String, fromSide: CanvasSide, toNodeId: String, toSide: CanvasSide) {
        if (fromNodeId == toNodeId) return
        beginUndoStep()
        val now = System.currentTimeMillis()
        val edge = CanvasEdgeEntity(
            edgeId = UUID.randomUUID().toString(),
            noteId = noteId.orEmpty(),
            fromNodeId = fromNodeId,
            fromSide = fromSide,
            toNodeId = toNodeId,
            toSide = toSide,
            createdAt = now,
            updatedAt = now
        )
        _canvas.value = _canvas.value.copy(edges = _canvas.value.edges + edge)
        rememberUnsavedEdge(edge)
    }

    /** Moves one end of an arrow to a new card and side, unless both ends would land on the same card. */
    fun reconnectEdge(edgeId: String, moveArrowHead: Boolean, newNodeId: String, newSide: CanvasSide) {
        val current = _canvas.value
        val edge = current.edges.firstOrNull { it.edgeId == edgeId } ?: return
        val reconnectedEdge = if (moveArrowHead) {
            edge.copy(toNodeId = newNodeId, toSide = newSide)
        } else {
            edge.copy(fromNodeId = newNodeId, fromSide = newSide)
        }
        if (reconnectedEdge.fromNodeId == reconnectedEdge.toNodeId) return
        beginUndoStep()
        val stampedEdge = reconnectedEdge.copy(updatedAt = System.currentTimeMillis())
        _canvas.value = current.copy(edges = current.edges.map { if (it.edgeId == edgeId) stampedEdge else it })
        rememberUnsavedEdge(stampedEdge)
    }

    /** Changes an arrow's label, grouping all typing in one label into a single undo step. */
    fun updateEdgeLabel(edgeId: String, label: String) {
        if (labelEditStepEdgeId != edgeId) {
            beginUndoStep()
            labelEditStepEdgeId = edgeId
        }
        updateEdge(edgeId) { it.copy(label = label) }
    }

    /** Ends editing of an arrow's label and saves a cleaned-up version of the text if it changed. */
    fun finishEdgeLabelEditing(edgeId: String) {
        labelEditStepEdgeId = null
        val edge = _canvas.value.edges.firstOrNull { it.edgeId == edgeId } ?: return
        val cleanedLabel = cleanedEdgeLabel(edge.label)
        if (cleanedLabel != edge.label) updateEdge(edgeId) { it.copy(label = cleanedLabel) }
    }

    /** Changes an arrow's color as one undoable step. */
    fun setEdgeColor(edgeId: String, colorName: String?) {
        beginUndoStep()
        updateEdge(edgeId) { it.copy(color = colorName) }
    }

    /** Changes an arrow's line pattern, such as solid or dashed, as one undoable step. */
    fun setEdgeLinePattern(edgeId: String, linePattern: String?) {
        beginUndoStep()
        updateEdge(edgeId) { it.copy(linePattern = linePattern) }
    }

    /** Removes an arrow from the canvas and marks it deleted so sync sees it. */
    fun deleteEdge(edgeId: String) {
        val current = _canvas.value
        val deletedEdge = current.edges.firstOrNull { it.edgeId == edgeId } ?: return
        beginUndoStep()
        _canvas.value = current.copy(edges = current.edges - deletedEdge)
        rememberUnsavedEdge(deletedEdge.copy(isDeleted = true, updatedAt = System.currentTimeMillis()))
    }

    /** Adds a freehand drawn stroke, storing its points relative to the first point. */
    fun addStroke(
        tool: CanvasStrokeTool,
        worldPoints: List<CanvasStrokePoint>,
        width: Float,
        color: String?,
        opacity: Float = 1f,
        usesPressure: Boolean = true
    ) {
        val origin = worldPoints.firstOrNull() ?: return
        beginUndoStep()
        val now = System.currentTimeMillis()
        val stroke = CanvasStrokeEntity(
            strokeId = UUID.randomUUID().toString(),
            noteId = noteId.orEmpty(),
            tool = tool,
            x = origin.x,
            y = origin.y,
            points = CanvasStrokePoints.encode(worldPoints.map { it.copy(x = it.x - origin.x, y = it.y - origin.y) }),
            width = width,
            createdAt = now,
            updatedAt = now,
            color = color,
            opacity = opacity,
            usesPressure = usesPressure
        )
        _canvas.value = _canvas.value.copy(strokes = _canvas.value.strokes + stroke)
        rememberUnsavedStroke(stroke)
    }

    /** Adds a straight line from start to end with the chosen pattern, arrow head, width and color. */
    fun addLine(worldStart: Offset, worldEnd: Offset, lineStyle: CanvasLineStyle, strokeStyle: CanvasStrokeStyle) {
        beginUndoStep()
        val now = System.currentTimeMillis()
        val relativeEnd = worldEnd - worldStart
        val line = CanvasStrokeEntity(
            strokeId = UUID.randomUUID().toString(),
            noteId = noteId.orEmpty(),
            tool = CanvasStrokeTool.LINE,
            x = worldStart.x,
            y = worldStart.y,
            points = CanvasStrokePoints.encode(listOf(CanvasStrokePoint(0f, 0f), CanvasStrokePoint(relativeEnd.x, relativeEnd.y))),
            width = strokeStyle.width,
            createdAt = now,
            updatedAt = now,
            color = strokeStyle.colorName,
            opacity = strokeStyle.opacity,
            usesPressure = false,
            linePattern = lineStyle.pattern,
            hasArrowHead = lineStyle.hasArrowHead
        )
        _canvas.value = _canvas.value.copy(strokes = _canvas.value.strokes + line)
        rememberUnsavedStroke(line)
    }

    /** Changes a drawn line's color and width as one undoable step. */
    fun setLineColorAndWidth(strokeId: String, colorName: String?, width: Float) {
        beginUndoStep()
        updateStroke(strokeId) { it.copy(color = colorName, width = width) }
    }

    /** Changes a drawn line's pattern and arrow head, such as a dashed arrow, as one undoable step. */
    fun setLineStyle(strokeId: String, lineStyle: CanvasLineStyle) {
        beginUndoStep()
        updateStroke(strokeId) { it.copy(linePattern = lineStyle.pattern, hasArrowHead = lineStyle.hasArrowHead) }
    }

    /** Removes the given drawn strokes from the canvas and marks them deleted so sync sees it. */
    fun eraseStrokes(strokeIds: Set<String>) {
        val current = _canvas.value
        val (erasedStrokes, remainingStrokes) = current.strokes.partition { it.strokeId in strokeIds }
        if (erasedStrokes.isEmpty()) return
        val now = System.currentTimeMillis()
        _canvas.value = current.copy(strokes = remainingStrokes)
        erasedStrokes.forEach { rememberUnsavedStroke(it.copy(isDeleted = true, updatedAt = now)) }
    }

    /** Applies a change to one arrow, stamps the updated time and queues it for saving. */
    private fun updateEdge(edgeId: String, change: (CanvasEdgeEntity) -> CanvasEdgeEntity) {
        var updatedEdge: CanvasEdgeEntity? = null
        _canvas.value = _canvas.value.copy(
            edges = _canvas.value.edges.map { edge ->
                if (edge.edgeId != edgeId) return@map edge
                change(edge).copy(updatedAt = System.currentTimeMillis()).also { updatedEdge = it }
            }
        )
        updatedEdge?.let { rememberUnsavedEdge(it) }
    }

    /** Applies a change to one drawn stroke, stamps the updated time and queues it for saving. */
    private fun updateStroke(strokeId: String, change: (CanvasStrokeEntity) -> CanvasStrokeEntity) {
        var updatedStroke: CanvasStrokeEntity? = null
        _canvas.value = _canvas.value.copy(
            strokes = _canvas.value.strokes.map { stroke ->
                if (stroke.strokeId != strokeId) return@map stroke
                change(stroke).copy(updatedAt = System.currentTimeMillis()).also { updatedStroke = it }
            }
        )
        updatedStroke?.let { rememberUnsavedStroke(it) }
    }

    /** Applies a change to one card, stamps the updated time and queues it for saving. */
    private fun updateNode(nodeId: String, change: (CanvasNodeEntity) -> CanvasNodeEntity) {
        var updatedNode: CanvasNodeEntity? = null
        _canvas.value = _canvas.value.copy(
            nodes = _canvas.value.nodes.map { node ->
                if (node.nodeId != nodeId) return@map node
                change(node).copy(updatedAt = System.currentTimeMillis()).also { updatedNode = it }
            }
        )
        updatedNode?.let { rememberUnsavedNode(it) }
    }

    /** Puts cards, arrows and strokes back to saved states for undo or redo, deleting those whose state is null. */
    private fun restoreStates(
        nodeStates: Map<String, CanvasNodeEntity?>,
        edgeStates: Map<String, CanvasEdgeEntity?>,
        strokeStates: Map<String, CanvasStrokeEntity?>
    ) {
        val now = System.currentTimeMillis()
        val current = _canvas.value
        val nodesById = current.nodes.associateByTo(LinkedHashMap<String, CanvasNodeEntity>()) { it.nodeId }
        val edgesById = current.edges.associateByTo(LinkedHashMap<String, CanvasEdgeEntity>()) { it.edgeId }
        val strokesById = current.strokes.associateByTo(LinkedHashMap<String, CanvasStrokeEntity>()) { it.strokeId }
        nodeStates.forEach { (nodeId, restoredState) ->
            if (restoredState == null) {
                val removedNode = nodesById.remove(nodeId) ?: return@forEach
                rememberUnsavedNode(removedNode.copy(isDeleted = true, updatedAt = now))
            } else {
                val restoredNode = restoredState.copy(isDeleted = false, updatedAt = now)
                nodesById[nodeId] = restoredNode
                rememberUnsavedNode(restoredNode)
            }
        }
        edgeStates.forEach { (edgeId, restoredState) ->
            if (restoredState == null) {
                val removedEdge = edgesById.remove(edgeId) ?: return@forEach
                rememberUnsavedEdge(removedEdge.copy(isDeleted = true, updatedAt = now))
            } else {
                val restoredEdge = restoredState.copy(isDeleted = false, updatedAt = now)
                edgesById[edgeId] = restoredEdge
                rememberUnsavedEdge(restoredEdge)
            }
        }
        strokeStates.forEach { (strokeId, restoredState) ->
            if (restoredState == null) {
                val removedStroke = strokesById.remove(strokeId) ?: return@forEach
                rememberUnsavedStroke(removedStroke.copy(isDeleted = true, updatedAt = now))
            } else {
                val restoredStroke = restoredState.copy(isDeleted = false, updatedAt = now)
                strokesById[strokeId] = restoredStroke
                rememberUnsavedStroke(restoredStroke)
            }
        }
        _canvas.value = CanvasContent(
            nodes = nodesById.values.sortedBy { it.createdAt },
            edges = edgesById.values.sortedBy { it.createdAt },
            strokes = strokesById.values.sortedBy { it.createdAt }
        ).liveOnly()
    }

    /** Queues a changed card for saving, records it in the undo step and schedules a save. */
    private fun rememberUnsavedNode(node: CanvasNodeEntity) {
        unsavedNodes[node.nodeId] = node
        history.recordTouchedNode(node.nodeId)
        scheduleSave()
    }

    /** Queues a changed arrow for saving, records it in the undo step and schedules a save. */
    private fun rememberUnsavedEdge(edge: CanvasEdgeEntity) {
        unsavedEdges[edge.edgeId] = edge
        history.recordTouchedEdge(edge.edgeId)
        scheduleSave()
    }

    /** Queues a changed stroke for saving, records it in the undo step and schedules a save. */
    private fun rememberUnsavedStroke(stroke: CanvasStrokeEntity) {
        unsavedStrokes[stroke.strokeId] = stroke
        history.recordTouchedStroke(stroke.strokeId)
        scheduleSave()
    }

    /** Restarts a short timer and saves all queued changes when it ends, so quick edits are saved together. */
    private fun scheduleSave() {
        saveJob?.cancel()
        saveJob = viewModelScope.launch {
            delay(SAVE_DELAY_MILLIS)
            saveUnsavedChanges()
        }
    }

    /** Writes all queued changes to the database in the app scope, tracks them until the write finishes, and returns that write, or null when nothing was queued. */
    private fun saveUnsavedChanges(): Job? {
        val targetNoteId = noteId ?: return null
        val nodesToSave = unsavedNodes.values.toList()
        val edgesToSave = unsavedEdges.values.toList()
        val strokesToSave = unsavedStrokes.values.toList()
        if (nodesToSave.isEmpty() && edgesToSave.isEmpty() && strokesToSave.isEmpty()) return null
        unsavedNodes.clear()
        unsavedEdges.clear()
        unsavedStrokes.clear()
        nodesToSave.forEach { nodesBeingSaved[it.nodeId] = it }
        edgesToSave.forEach { edgesBeingSaved[it.edgeId] = it }
        strokesToSave.forEach { strokesBeingSaved[it.strokeId] = it }
        // Writes on the app scope so closing the canvas can't stop the save, and queues the changes again when it fails.
        val save = appScope.launch {
            var isSaved = false
            try {
                canvasRepository.saveChanges(
                    targetNoteId,
                    CanvasContent(nodes = nodesToSave, edges = edgesToSave, strokes = strokesToSave)
                )
                isSaved = true
            } finally {
                withContext(Dispatchers.Main) {
                    if (!isSaved && targetNoteId == noteId) queueAgain(nodesToSave, edgesToSave, strokesToSave)
                    nodesToSave.forEach { if (nodesBeingSaved[it.nodeId] === it) nodesBeingSaved.remove(it.nodeId) }
                    edgesToSave.forEach { if (edgesBeingSaved[it.edgeId] === it) edgesBeingSaved.remove(it.edgeId) }
                    strokesToSave.forEach { if (strokesBeingSaved[it.strokeId] === it) strokesBeingSaved.remove(it.strokeId) }
                }
            }
        }
        lastStartedSave = save
        return save
    }

    /** Puts changes that could not be stored back in the queue, without replacing ones made since. */
    private fun queueAgain(nodes: List<CanvasNodeEntity>, edges: List<CanvasEdgeEntity>, strokes: List<CanvasStrokeEntity>) {
        nodes.forEach { node -> if (node.nodeId !in unsavedNodes) unsavedNodes[node.nodeId] = node }
        edges.forEach { edge -> if (edge.edgeId !in unsavedEdges) unsavedEdges[edge.edgeId] = edge }
        strokes.forEach { stroke -> if (stroke.strokeId !in unsavedStrokes) unsavedStrokes[stroke.strokeId] = stroke }
    }

    /** Waits for the save that is running, then stores what is still queued and says whether that worked. */
    override suspend fun saveUnsavedWork(): Boolean {
        saveJob?.cancel()
        lastStartedSave?.join()
        val save = saveUnsavedChanges() ?: return true
        save.join()
        return !save.isCancelled
    }

    /** Reloads the canvas from the database, laying unsaved and still-saving changes on top so no edits are lost. */
    private suspend fun reloadFromDatabase() {
        val targetNoteId = noteId ?: return
        val stored = canvasRepository.loadCanvasIncludingDeleted(targetNoteId)
        if (targetNoteId != noteId) return
        val nodesById = stored.nodes.associateByTo(LinkedHashMap<String, CanvasNodeEntity>()) { it.nodeId }
        val edgesById = stored.edges.associateByTo(LinkedHashMap<String, CanvasEdgeEntity>()) { it.edgeId }
        val strokesById = stored.strokes.associateByTo(LinkedHashMap<String, CanvasStrokeEntity>()) { it.strokeId }
        nodesBeingSaved.values.filter { it.noteId == targetNoteId }.forEach { nodesById[it.nodeId] = it }
        edgesBeingSaved.values.filter { it.noteId == targetNoteId }.forEach { edgesById[it.edgeId] = it }
        strokesBeingSaved.values.filter { it.noteId == targetNoteId }.forEach { strokesById[it.strokeId] = it }
        unsavedNodes.values.forEach { nodesById[it.nodeId] = it }
        unsavedEdges.values.forEach { edgesById[it.edgeId] = it }
        unsavedStrokes.values.forEach { strokesById[it.strokeId] = it }
        _canvas.value = CanvasContent(
            nodes = nodesById.values.sortedBy { it.createdAt },
            edges = edgesById.values.sortedBy { it.createdAt },
            strokes = strokesById.values.sortedBy { it.createdAt }
        ).liveOnly()
        if (needsIndexBaseline) {
            lastIndexedSignature = indexSignatureOf(_canvas.value)
            needsIndexBaseline = false
        }
    }

    /** Updates the AI search index for this canvas right away if its text or arrows changed since the last index. */
    suspend fun indexForAiNowIfChanged() {
        val (targetNoteId, canvasToIndex) = claimIndexingIfChanged() ?: return
        noteRepository.indexCanvas(targetNoteId, canvasToIndex)
    }

    /** Starts updating the AI search index in the app scope if the canvas text or arrows changed. */
    private fun indexInBackgroundIfChanged() {
        val (targetNoteId, canvasToIndex) = claimIndexingIfChanged() ?: return
        appScope.launch { noteRepository.indexCanvas(targetNoteId, canvasToIndex) }
    }

    /** Returns the note id and canvas to index if they changed since the last index, and marks them as indexed. */
    private fun claimIndexingIfChanged(): Pair<String, CanvasContent>? {
        val targetNoteId = noteId ?: return null
        if (needsIndexBaseline) return null
        val canvasToIndex = _canvas.value
        val signature = indexSignatureOf(canvasToIndex)
        if (signature == lastIndexedSignature) return null
        lastIndexedSignature = signature
        return targetNoteId to canvasToIndex
    }

    /** Returns a number built from card texts, types and arrow ends, used to tell if the AI index is out of date. */
    private fun indexSignatureOf(canvas: CanvasContent): Int = listOf(
        canvas.nodes.map { Triple(it.nodeId, it.text, it.type) },
        canvas.edges.map { it.fromNodeId to it.toNodeId }
    ).hashCode()

    /** Runs when the screen is closed for good: saves pending changes, updates the AI index and unregisters the canvas. */
    override fun onCleared() {
        super.onCleared()
        saveJob?.cancel()
        saveUnsavedChanges()
        indexInBackgroundIfChanged()
        ActiveEditorRegistry.unregisterCanvas(this)
    }
}
