package com.emberr.presentation.shared.editor.formatting

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.TextRange
import com.emberr.presentation.shared.components.colorpicker.EmberrColorPickerSheet
import com.emberr.presentation.shared.editor.GlobalEditorState

internal class NoteCustomColorRequest(
    val pickerTitle: String,
    val startColorHex: String,
    val selectionWhenOpened: EditorSelectionWhenColorsOpened,
    val applyColorHex: (String) -> Unit
)

internal object NoteCustomColorPicker {
    var openRequest by mutableStateOf<NoteCustomColorRequest?>(null)
}

internal class EditorSelectionWhenColorsOpened private constructor(
    val focusedBlockId: String?,
    val selection: TextRange,
    val tableCellKey: String?
) {
    fun runWithSelectionRestored(action: () -> Unit) {
        val selectionNow = GlobalEditorState.currentSelection
        val tableCellKeyNow = GlobalEditorState.currentlyFocusedTableCellKey
        GlobalEditorState.currentSelection = selection
        GlobalEditorState.currentlyFocusedTableCellKey = tableCellKey
        action()
        GlobalEditorState.currentSelection = selectionNow
        GlobalEditorState.currentlyFocusedTableCellKey = tableCellKeyNow
    }

    companion object {
        fun capture() = EditorSelectionWhenColorsOpened(
            GlobalEditorState.currentlyFocusedBlockId,
            GlobalEditorState.currentSelection,
            GlobalEditorState.currentlyFocusedTableCellKey
        )
    }
}

@Composable
fun NoteCustomColorPickerHost(onReturnToBlock: (blockId: String, selection: TextRange) -> Unit) {
    val request = NoteCustomColorPicker.openRequest
    var pickedColorHex by remember(request) { mutableStateOf<String?>(null) }
    EmberrColorPickerSheet(
        expanded = request != null,
        title = request?.pickerTitle.orEmpty(),
        colorHex = pickedColorHex ?: request?.startColorHex.orEmpty(),
        onColorChange = { colorHex -> pickedColorHex = colorHex },
        onDismiss = {
            NoteCustomColorPicker.openRequest = null
            if (request == null) return@EmberrColorPickerSheet
            pickedColorHex?.let(request.applyColorHex)
            val selectionWhenOpened = request.selectionWhenOpened
            val blockIdToReturnTo = selectionWhenOpened.focusedBlockId
            if (blockIdToReturnTo != null && selectionWhenOpened.tableCellKey == null) {
                onReturnToBlock(blockIdToReturnTo, selectionWhenOpened.selection)
            }
        }
    )
}
