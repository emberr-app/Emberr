// The actions an editor screen can do on its blocks.
package com.emberr.presentation.shared.editor

import androidx.compose.runtime.Stable
import com.emberr.data.local.room.entity.NoteMetadataEntity
import com.emberr.domain.database.LinkableDatabase
import com.emberr.domain.model.AllDaySpan
import com.emberr.domain.model.CalloutType
import com.emberr.domain.model.CredentialsEdit
import com.emberr.domain.model.NoteBlock
import com.emberr.domain.model.PropertyDateRange
import com.emberr.domain.model.RecurrenceRule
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
import com.emberr.presentation.shared.editor.selection.TextCaret
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.datetime.LocalDate

data class ImageLinkFetch(val address: String, val hasFailed: Boolean)

private val noImageLinkFetches: StateFlow<Map<String, ImageLinkFetch>> = MutableStateFlow<Map<String, ImageLinkFetch>>(emptyMap()).asStateFlow()

/** Everything a block row can ask its editor to do, from typing to moving blocks. */
@Stable
interface EditorActions {

    fun onClearSlashQuery()
    fun onReplaceSlashQuery(replacement: String)
    fun onClearFocusRequest()
    fun onUpdateText(id: String, text: String)
    /** Makes the next text change its own undo step instead of part of the typing before it. */
    fun onStartNewUndoStep() {}
    fun onToggleCheckbox(id: String, checked: Boolean)
    fun onToggleExpand(id: String)
    /** Adds the first line inside an empty Callout 2 box and starts typing on it. */
    fun onStartTypingInCalloutBox(boxId: String) {}
    /** Sets a Callout 2's icon, or removes it when the icon is null. */
    fun onSetCalloutBoxIcon(boxId: String, icon: String?) {}
    fun onFocusBlock(id: String)
    fun onChangeBlockType(type: String)
    fun onToggleFormat(format: String)
    fun onFormattingShortcut(format: String) {
        if (!GlobalEditorState.currentSelection.collapsed) onToggleFormat(format)
    }
    fun onAdjustIndentation(increase: Boolean)
    fun onSetBlockAlignment(alignment: TextAlignment)
    fun onEnterPressed(id: String, before: String, after: String)
    fun onShiftEnterPressed(id: String, before: String, after: String) = onEnterPressed(id, before, after)
    fun onBackspaceOnEmpty(id: String): TextCaret?
    fun onBackspaceAtStartOfText(id: String): TextCaret? = null
    fun onDeleteAtEndOfText(id: String): TextCaret? = null
    fun backspaceLeavesTopOfNote(id: String): Boolean = false
    val canEditTextAcrossBlocks: Boolean get() = false
    fun onBlocksToCopy(range: CrossBlockTextRange, visibleBlocksInRange: List<NoteBlock>): List<NoteBlock> = visibleBlocksInRange
    fun onReplaceTextAcrossBlocks(range: CrossBlockTextRange, blockIdsInRange: List<String>, replacement: String): TextCaret? = null
    fun onPasteMarkdown(blockId: String, replacedStart: Int, replacedEnd: Int, markdown: String): TextCaret? = null
    fun onMarkdownShortcut(blockId: String, literalText: String, shortcut: MarkdownShortcut): Boolean = false
    fun onPasteOverTextAcrossBlocks(range: CrossBlockTextRange, blockIdsInRange: List<String>, pastedText: String): TextCaret? = null
    fun onSplitAtTextAcrossBlocks(range: CrossBlockTextRange, blockIdsInRange: List<String>): TextCaret? = null
    fun onAdjustIndentationOfBlocks(blockIds: Set<String>, increase: Boolean) {}
    fun canMoveBlock(blockId: String): Boolean = false
    fun onMoveBlocks(blockIds: Set<String>, target: BlockDropTarget): Boolean = false
    fun indentationLevelAfterDrop(blockIds: Set<String>, target: BlockDropTarget): Int? = null
    fun idsMovedTogetherWhenDragging(blockIds: Set<String>): Set<String> = blockIds
    fun onSetColumnWidthShares(widthSharesByColumnId: Map<String, Float>) {}
    fun onMoveBlocksOneStep(blockIds: Set<String>, direction: BlockMoveDirection) {}
    fun onToggleFormatAcrossBlocks(range: CrossBlockTextRange, blockIdsInRange: List<String>, format: String) {}
    fun onToggleSelection(id: String)
    fun onUpdateReminder(id: String, timestamp: Long?, allDay: AllDaySpan?)
    val canSetRepeat: Boolean get() = false
    fun onUpdateRepeat(id: String, rule: RecurrenceRule?) {}
    val canSetPriority: Boolean get() = false
    /** Sets a to-do's priority; screens that allow it also turn on canSetPriority. */
    fun onUpdatePriority(id: String, priority: TaskPriority) {}
    /** Whether this screen lets the person change a to-do's status from the checkbox's menu. */
    val canChangeTaskStatus: Boolean get() = false
    /** Marks a to-do in progress or not started; screens that allow it also turn on canChangeTaskStatus. */
    fun onUpdateInProgress(id: String, isInProgress: Boolean) {}
    /** How many unchecked, non-repeating subtasks sit inside this to-do; 0 on screens that don't offer ticking them with it. */
    fun countOpenSubtasks(id: String): Int = 0
    /** Checks this to-do and every open subtask inside it. */
    fun onCheckTaskWithSubtasks(id: String) {}
    /** Whether the line under a to-do shows its priority marks; screens whose headings already show the priority turn it off. */
    val showsPriorityMarks: Boolean get() = true
    val dailyPageDate: LocalDate? get() = null
    fun onOpenTaskOptions(blockId: String, occurrenceDate: String?) {}
    fun onUrlSubmit(id: String, url: String)
    fun onImagePicked(id: String, uri: String)
    fun onPasteImage(blockId: String): Boolean = false
    fun onFillImageFromClipboard(blockId: String) {}
    fun onImageFromKeyboard(blockId: String, uriString: String, onImageSaved: () -> Unit): Boolean = false
    fun onDocumentPicked(id: String, uri: String)
    fun onAddBlankBlock()
    fun onInsertMediaBlock(type: String)
    /** How many columns a row made from the slash menu at this block may have; 0 when no row may go there. */
    fun mostColumnsInsertableAt(blockId: String): Int = 0
    fun onInsertColumns(columnCount: Int) {}
    fun onOutsideTap()
    fun onVoiceRecorded(id: String, filePath: String, duration: Int)
    fun onRemoveVoice(id: String)
    fun onStartRecording()
    fun onStopRecording(blockId: String, cancel: Boolean)
    fun onPlayAudio(filePath: String, onComplete: () -> Unit)
    fun onStopAudio()
    fun onDeleteBlock(id: String)
    fun onRequestImagePicker(blockId: String)
    fun onImageLinkSubmitted(blockId: String, address: String) {}
    val imageLinkFetches: StateFlow<Map<String, ImageLinkFetch>> get() = noImageLinkFetches
    fun onRequestDocumentPicker(blockId: String)
    fun onOpenFile(filePath: String, mimeType: String)
    fun onTogglePin()
    fun onUpdateTable(id: String, rows: List<List<String>>)
    fun onChangeTableShape(id: String, rows: List<List<String>>, rowIds: List<String>, columnIds: List<String>)
    fun onUpdateCredentials(id: String, edit: CredentialsEdit)
    fun onUpdateTableStyle(
        id: String,
        cellStyles: Map<String, com.emberr.domain.model.TableCellStyle>,
        rowStyles: Map<String, com.emberr.domain.model.TableCellStyle>,
        columnStyles: Map<String, com.emberr.domain.model.TableCellStyle>
    )
    fun onAddBlockAbove(id: String)
    fun onAddBlockBelow(id: String)
    fun onNoteLinkClick(noteId: String)

    /** Opens a linked note in its own tab, or like a normal click where there are no tabs. */
    fun onOpenLinkedNoteInNewTab(noteId: String) = onNoteLinkClick(noteId)
    fun onCreateLinkedNote(title: String): String
    fun onInsertLinkedNoteBlock(noteId: String) {}
    fun onInsertCanvasBlock(canvasNoteId: String) {}
    suspend fun getLinkableCanvases(): List<NoteMetadataEntity> = emptyList()
    fun onInsertLinkedDatabaseBlock(databaseId: String) {}
    suspend fun getLinkableDatabases(): List<LinkableDatabase> = emptyList()
    fun onRequestCamera(blockId: String)
    suspend fun getNoteMetadata(noteId: String): NoteMetadataEntity?
    fun onUpdateLinkedNoteOptions(id: String, showIcon: Boolean, showCoverImage: Boolean)
    fun onUpdateCalloutStyle(id: String, calloutType: CalloutType, isFoldable: Boolean)
    fun onUpdateCodeBlockOptions(id: String, language: String, wrapsLines: Boolean, showsLineNumbers: Boolean)
    fun onUpdatePropertyText(id: String, text: String)
    fun onUpdatePropertyDate(id: String, range: PropertyDateRange)
    fun onUpdatePropertyTags(id: String, tags: List<String>)
    fun onUpdatePropertyChecked(id: String, isChecked: Boolean)
    fun onUpdatePropertyPeople(id: String, personNoteIds: List<String>) {}
    val databaseBlockEditor: DatabaseBlockEditor?
    val movieBlockEditor: MovieBlockEditor? get() = null
    val bookBlockEditor: BookBlockEditor? get() = null
    val watchlistBlockEditor: WatchlistBlockEditor? get() = null
    val readingListBlockEditor: ReadingListBlockEditor? get() = null
}
