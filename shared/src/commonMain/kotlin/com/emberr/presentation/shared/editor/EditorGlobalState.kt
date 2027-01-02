// State and events that open editors share across the app.
package com.emberr.presentation.shared.editor

import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.text.TextRange
import com.emberr.domain.model.NoteBlock
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlin.time.TimeSource

/** Hides the editor toolbar while this field has the focus. */
fun Modifier.hidesEditorToolbarWhileFocused(): Modifier = composed {
    var isFocused by remember { mutableStateOf(false) }
    // Gives the toolbar back when the field goes away while it has the focus.
    DisposableEffect(Unit) {
        onDispose { if (isFocused) GlobalEditorState.focusedFieldsHidingToolbar -= 1 }
    }
    onFocusChanged { focusState ->
        if (focusState.hasFocus != isFocused) {
            isFocused = focusState.hasFocus
            GlobalEditorState.focusedFieldsHidingToolbar += if (focusState.hasFocus) 1 else -1
        }
    }
}

/** What is focused, selected, pressed or copied in the editors right now. */
object GlobalEditorState {
    var currentlyFocusedBlockId: String? = null

    var focusedFieldsHidingToolbar by mutableIntStateOf(0)

    var isNoteTitleFocused by mutableStateOf(false)

    var isPointerOverWatchlistTitle: Boolean = false

    var lastCopiedMarkdown: String? = null

    var lastCopiedBlocks: List<NoteBlock>? = null

    var clearTextSelectionAcrossBlocks by mutableStateOf<(() -> Unit)?>(null)

    var isDraggingBlocksOnPhone by mutableStateOf(false)

    var currentlyFocusedTableCellKey: String? = null

    var focusedCanvasBlockId: String? = null

    var openCredentialsFormCount by mutableIntStateOf(0)

    val newCredentialsBlocksAwaitingForm = mutableSetOf<String>()

    var pressStartedOnCanvasBlock: Boolean = false

    var pressStartedOnNewDatabaseRow: Boolean = false

    var isPointerOverDatabaseViewPill: Boolean = false

    var rightClickMenusUnderPointer: Int = 0

    val isPointerOverRightClickMenu: Boolean get() = rightClickMenusUnderPointer > 0

    var pressStartedOnViewPill: Boolean = false

    var tapsOutsideNewDatabaseRows by mutableIntStateOf(0)

    var undoOrRedoShortcutOfLastUsedEditor: ((KeyEvent) -> Boolean)? = null

    var lastBlockBoundaryEdit: TimeSource.Monotonic.ValueTimeMark? = null

    var hasTextSelection by mutableStateOf(false)
        private set

    var currentSelection: TextRange = TextRange.Zero
        set(value) {
            field = value
            hasTextSelection = !value.collapsed
        }

    /** Forgets the focus, the selection and the copied blocks of editors whose data was closed. */
    fun forgetClosedEditors() {
        currentlyFocusedBlockId = null
        currentlyFocusedTableCellKey = null
        focusedCanvasBlockId = null
        isNoteTitleFocused = false
        currentSelection = TextRange.Zero
        clearTextSelectionAcrossBlocks = null
        undoOrRedoShortcutOfLastUsedEditor = null
        lastBlockBoundaryEdit = null
        lastCopiedMarkdown = null
        lastCopiedBlocks = null
        newCredentialsBlocksAwaitingForm.clear()
    }
}

/** Passes toolbar and menu actions to the editor they belong to. */
object EditorEventBus {
    val insertSlashEvent = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val cleanupSlashEvent = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val refocusActiveBlockEvent = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    var insertMentionSignal by mutableStateOf<Pair<String, Long>?>(null)
        private set
    private var insertMentionNonce = 0L
    /** Asks the block to start a mention at the cursor. */
    fun requestInsertMention(blockId: String) {
        insertMentionNonce++
        insertMentionSignal = blockId to insertMentionNonce
    }

    var insertTextSignal by mutableStateOf<InsertTextRequest?>(null)
        private set
    private var insertTextNonce = 0L
    /** Asks the block to insert this text at the cursor. */
    fun requestInsertText(blockId: String, text: String) {
        insertTextNonce++
        insertTextSignal = InsertTextRequest(blockId, text, insertTextNonce)
    }

    val confirmMentionEvent = MutableSharedFlow<Pair<String, String>>(extraBufferCapacity = 1)
    val confirmMentionAndOpenEvent = MutableSharedFlow<Pair<String, String>>(extraBufferCapacity = 1)
    val cancelMentionEvent = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
}

/** Text to insert into a block; the nonce tells two equal requests apart. */
data class InsertTextRequest(val blockId: String, val text: String, val nonce: Long)

const val NOTE_TITLE_FIELD_ID = "note_title_field"
