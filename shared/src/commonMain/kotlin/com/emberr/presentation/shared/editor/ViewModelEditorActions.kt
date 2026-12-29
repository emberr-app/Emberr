// Editor actions that pass each change on to an editor view model.
package com.emberr.presentation.shared.editor

import com.emberr.domain.model.AllDaySpan
import com.emberr.domain.model.CalloutType
import com.emberr.domain.model.CredentialsEdit
import com.emberr.domain.model.NoteBlock
import com.emberr.domain.model.PropertyDateRange
import com.emberr.domain.model.RecurrenceRule
import com.emberr.domain.model.TableCellStyle
import com.emberr.domain.model.TaskPriority
import com.emberr.domain.model.TextAlignment
import com.emberr.presentation.shared.editor.blockViews.book.BookBlockEditor
import com.emberr.presentation.shared.editor.blockViews.book.ReadingListBlockEditor
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseBlockEditor
import com.emberr.presentation.shared.editor.blockViews.movie.MovieBlockEditor
import com.emberr.presentation.shared.editor.blockViews.movie.WatchlistBlockEditor
import com.emberr.presentation.shared.editor.markdown.MarkdownShortcut
import com.emberr.presentation.shared.editor.move.BlockDropTarget
import com.emberr.presentation.shared.editor.move.BlockMoveDirection
import com.emberr.presentation.shared.editor.selection.CrossBlockTextRange
import kotlinx.datetime.LocalDate

/** Sends each action to the editor view model; screens add what only they can do, such as picking files. */
abstract class ViewModelEditorActions(
    private val editorViewModel: BaseEditorViewModel,
    private val pickImage: (onPathSelected: (String) -> Unit) -> Unit,
    private val takePhoto: (onPathSelected: (String) -> Unit) -> Unit,
    private val pickDocument: (onPathSelected: (String) -> Unit) -> Unit,
    private val openFile: (filePath: String, mimeType: String) -> Unit
) : EditorActions {

    abstract override fun onOpenTaskOptions(blockId: String, occurrenceDate: String?)

    override fun onClearSlashQuery() = editorViewModel.clearActiveSlashQuery()
    override fun onReplaceSlashQuery(replacement: String) = editorViewModel.replaceActiveSlashQuery(replacement)
    override fun onClearFocusRequest() = editorViewModel.clearFocusRequest()
    override fun onUpdateText(id: String, text: String) = editorViewModel.updateBlockText(id, text)
    /** Keeps the next text change apart from the typing before it when undoing. */
    override fun onStartNewUndoStep() = editorViewModel.startNewUndoStep()
    override fun onToggleCheckbox(id: String, checked: Boolean) = editorViewModel.toggleCheckbox(id, checked)
    override fun countOpenSubtasks(id: String): Int = editorViewModel.countOpenSubtasks(id)
    override fun onCheckTaskWithSubtasks(id: String) = editorViewModel.checkTaskWithSubtasks(id)
    override fun onToggleExpand(id: String) = editorViewModel.toggleFoldedState(id)
    override fun onStartTypingInCalloutBox(boxId: String) = editorViewModel.startTypingInCalloutBox(boxId)
    override fun onSetCalloutBoxIcon(boxId: String, icon: String?) = editorViewModel.setCalloutBoxIcon(boxId, icon)
    override fun onFocusBlock(id: String) = editorViewModel.setFocusedBlock(id)
    override fun onChangeBlockType(type: String) = editorViewModel.changeFocusedBlockType(type)
    override fun onToggleFormat(format: String) = editorViewModel.toggleFormat(format)
    override fun onFormattingShortcut(format: String) = editorViewModel.toggleFormatFromShortcut(format)
    override fun onAdjustIndentation(increase: Boolean) = editorViewModel.adjustIndentation(increase)
    override fun onSetBlockAlignment(alignment: TextAlignment) = editorViewModel.setFocusedBlockAlignment(alignment)
    override fun onEnterPressed(id: String, before: String, after: String) = editorViewModel.handleEnter(id, before, after)
    override fun onShiftEnterPressed(id: String, before: String, after: String) = editorViewModel.handleShiftEnter(id, before, after)
    override fun onBackspaceOnEmpty(id: String) = editorViewModel.handleBackspaceOnEmpty(id)
    override fun onBackspaceAtStartOfText(id: String) = editorViewModel.handleBackspaceAtStartOfText(id)
    override fun onDeleteAtEndOfText(id: String) = editorViewModel.handleDeleteAtEndOfText(id)
    override val canEditTextAcrossBlocks = true
    override fun onBlocksToCopy(range: CrossBlockTextRange, visibleBlocksInRange: List<NoteBlock>) =
        editorViewModel.blocksToCopy(range, visibleBlocksInRange)
    override fun onReplaceTextAcrossBlocks(range: CrossBlockTextRange, blockIdsInRange: List<String>, replacement: String) =
        editorViewModel.replaceTextAcrossBlocks(range, blockIdsInRange, replacement)
    override fun onPasteMarkdown(blockId: String, replacedStart: Int, replacedEnd: Int, markdown: String) =
        editorViewModel.pasteMarkdown(blockId, replacedStart, replacedEnd, markdown)
    override fun onMarkdownShortcut(blockId: String, literalText: String, shortcut: MarkdownShortcut) =
        editorViewModel.applyMarkdownShortcut(blockId, literalText, shortcut)
    override fun onPasteOverTextAcrossBlocks(range: CrossBlockTextRange, blockIdsInRange: List<String>, pastedText: String) =
        editorViewModel.pasteOverTextAcrossBlocks(range, blockIdsInRange, pastedText)
    override fun onToggleFormatAcrossBlocks(range: CrossBlockTextRange, blockIdsInRange: List<String>, format: String) =
        editorViewModel.toggleFormatAcrossBlocks(range, blockIdsInRange, format)
    override fun onSplitAtTextAcrossBlocks(range: CrossBlockTextRange, blockIdsInRange: List<String>) =
        editorViewModel.splitAtTextAcrossBlocks(range, blockIdsInRange)
    override fun onAdjustIndentationOfBlocks(blockIds: Set<String>, increase: Boolean) =
        editorViewModel.adjustIndentationOfBlocks(blockIds, increase)
    override fun canMoveBlock(blockId: String) = editorViewModel.canMoveBlock(blockId)
    override fun onMoveBlocks(blockIds: Set<String>, target: BlockDropTarget) =
        editorViewModel.moveBlocks(blockIds, target)
    override fun indentationLevelAfterDrop(blockIds: Set<String>, target: BlockDropTarget) =
        editorViewModel.indentationLevelAfterDrop(blockIds, target)
    override fun idsMovedTogetherWhenDragging(blockIds: Set<String>) =
        editorViewModel.idsMovedTogetherWhenDragging(blockIds)
    override fun onSetColumnWidthShares(widthSharesByColumnId: Map<String, Float>) =
        editorViewModel.setColumnWidthShares(widthSharesByColumnId)
    override fun onMoveBlocksOneStep(blockIds: Set<String>, direction: BlockMoveDirection) =
        editorViewModel.moveBlocksOneStep(blockIds, direction)
    override fun onToggleSelection(id: String) = editorViewModel.toggleSelection(id)
    override fun onUpdateReminder(id: String, timestamp: Long?, allDay: AllDaySpan?) = editorViewModel.updateReminder(id, timestamp, allDay)
    override val canSetRepeat: Boolean get() = true
    override fun onUpdateRepeat(id: String, rule: RecurrenceRule?) = editorViewModel.updateRepeat(id, rule)
    override val canSetPriority: Boolean get() = true
    override fun onUpdatePriority(id: String, priority: TaskPriority) = editorViewModel.updatePriority(id, priority)
    override val canChangeTaskStatus: Boolean get() = true
    override fun onUpdateInProgress(id: String, isInProgress: Boolean) = editorViewModel.updateInProgress(id, isInProgress)
    override val dailyPageDate: LocalDate? get() = editorViewModel.dailyPageDate
    override fun onUrlSubmit(id: String, url: String) = editorViewModel.handleUrlSubmit(id, url)
    override fun onImagePicked(id: String, uri: String) = editorViewModel.handleImagePicked(id, uri)
    override fun onPasteImage(blockId: String): Boolean {
        editorViewModel.pasteImageFromClipboard(blockId)
        return true
    }
    override fun onFillImageFromClipboard(blockId: String) = editorViewModel.fillImageBlockFromClipboard(blockId)
    override fun onImageFromKeyboard(blockId: String, uriString: String, onImageSaved: () -> Unit): Boolean {
        editorViewModel.pasteImageFromKeyboard(blockId, uriString, onImageSaved)
        return true
    }
    override fun onDocumentPicked(id: String, uri: String) = editorViewModel.handleDocumentPicked(id, uri)
    override fun onAddBlankBlock() = editorViewModel.addBlankBlockBelowFocused()
    override fun mostColumnsInsertableAt(blockId: String) = editorViewModel.mostColumnsInsertableAt(blockId)
    override fun onInsertColumns(columnCount: Int) = editorViewModel.insertColumns(columnCount)
    override fun onInsertLinkedNoteBlock(noteId: String) =
        editorViewModel.insertNewMediaBlock("linked_note", linkedNoteId = noteId)
    override fun onInsertCanvasBlock(canvasNoteId: String) =
        editorViewModel.insertNewMediaBlock("canvas", canvasNoteId = canvasNoteId)
    override suspend fun getLinkableCanvases() = editorViewModel.getLinkableCanvases()
    override fun onInsertLinkedDatabaseBlock(databaseId: String) =
        editorViewModel.insertNewMediaBlock("linked_database", databaseId = databaseId)
    override suspend fun getLinkableDatabases() = editorViewModel.getLinkableDatabases()
    override fun onOutsideTap() {}
    override fun onVoiceRecorded(id: String, filePath: String, duration: Int) = editorViewModel.handleVoiceRecorded(id, filePath, duration)
    override fun onRemoveVoice(id: String) = editorViewModel.handleRemoveVoice(id)
    override fun onDeleteBlock(id: String) = editorViewModel.deleteBlock(id)
    override fun onImageLinkSubmitted(blockId: String, address: String) = editorViewModel.handleImageLinkSubmitted(blockId, address)
    override val imageLinkFetches get() = editorViewModel.imageLinkFetches
    override fun onRequestImagePicker(blockId: String) {
        pickImage { path -> editorViewModel.handleImagePicked(blockId, path) }
    }
    override fun onRequestCamera(blockId: String) {
        takePhoto { path -> editorViewModel.handleImagePicked(blockId, path) }
    }
    override fun onRequestDocumentPicker(blockId: String) {
        pickDocument { path -> editorViewModel.handleDocumentPicked(blockId, path) }
    }
    override fun onOpenFile(filePath: String, mimeType: String) = openFile(filePath, mimeType)
    override fun onStartRecording() = editorViewModel.startHardwareRecording()
    override fun onStopRecording(blockId: String, cancel: Boolean) = editorViewModel.stopHardwareRecording(blockId, cancel)
    override fun onPlayAudio(filePath: String, onComplete: () -> Unit) = editorViewModel.playAudio(filePath, onComplete)
    override fun onStopAudio() = editorViewModel.stopAudio()
    override fun onTogglePin() = editorViewModel.togglePinSelectedBlocks()
    override fun onUpdateTable(id: String, rows: List<List<String>>) =
        editorViewModel.updateTable(id, rows)
    override fun onChangeTableShape(id: String, rows: List<List<String>>, rowIds: List<String>, columnIds: List<String>) =
        editorViewModel.changeTableShape(id, rows, rowIds, columnIds)
    override fun onUpdateCredentials(id: String, edit: CredentialsEdit) =
        editorViewModel.updateCredentials(id, edit)
    override fun onUpdateTableStyle(
        id: String,
        cellStyles: Map<String, TableCellStyle>,
        rowStyles: Map<String, TableCellStyle>,
        columnStyles: Map<String, TableCellStyle>
    ) = editorViewModel.updateTableStyle(id, cellStyles, rowStyles, columnStyles)
    override fun onAddBlockAbove(id: String) = editorViewModel.addBlockAbove(id)
    override fun onAddBlockBelow(id: String) = editorViewModel.addBlockBelow(id)
    override fun onCreateLinkedNote(title: String) = editorViewModel.createLinkedNote(title)
    override suspend fun getNoteMetadata(noteId: String) = editorViewModel.getNoteMetadata(noteId)
    override fun onUpdateLinkedNoteOptions(id: String, showIcon: Boolean, showCoverImage: Boolean) =
        editorViewModel.updateLinkedNoteOptions(id, showIcon, showCoverImage)
    override fun onUpdateCalloutStyle(id: String, calloutType: CalloutType, isFoldable: Boolean) =
        editorViewModel.updateCalloutStyle(id, calloutType, isFoldable)
    override fun onUpdateCodeBlockOptions(id: String, language: String, wrapsLines: Boolean, showsLineNumbers: Boolean) =
        editorViewModel.updateCodeBlockOptions(id, language, wrapsLines, showsLineNumbers)
    override fun onUpdatePropertyText(id: String, text: String) = editorViewModel.updatePropertyText(id, text)
    override fun onUpdatePropertyDate(id: String, range: PropertyDateRange) = editorViewModel.updatePropertyDate(id, range)
    override fun onUpdatePropertyTags(id: String, tags: List<String>) = editorViewModel.updatePropertyTags(id, tags)
    override fun onUpdatePropertyChecked(id: String, isChecked: Boolean) = editorViewModel.updatePropertyChecked(id, isChecked)
    override fun onUpdatePropertyPeople(id: String, personNoteIds: List<String>) = editorViewModel.updatePropertyPeople(id, personNoteIds)
    override val databaseBlockEditor: DatabaseBlockEditor get() = editorViewModel.databaseBlockEditor
    override val movieBlockEditor: MovieBlockEditor get() = editorViewModel.movieBlockEditor
    override val bookBlockEditor: BookBlockEditor get() = editorViewModel.bookBlockEditor
    override val watchlistBlockEditor: WatchlistBlockEditor get() = editorViewModel.watchlistBlockEditor
    override val readingListBlockEditor: ReadingListBlockEditor get() = editorViewModel.readingListBlockEditor
}
