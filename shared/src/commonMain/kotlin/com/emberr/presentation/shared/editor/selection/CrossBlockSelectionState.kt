package com.emberr.presentation.shared.editor.selection

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.unit.toSize

interface SelectableTextField {
    fun storedOffsetAt(pointInWindow: Offset): Int?
    fun storedOffsetBeside(storedOffset: Int, forward: Boolean): Int?
    fun storedOffsetOnNextLine(storedOffset: Int, downward: Boolean, windowX: Float?): Int?
    fun storedOffsetOnOuterLine(onFirstLine: Boolean, windowX: Float?): Int?
    fun cursorRectInWindow(storedOffset: Int): Rect?
    fun selectionIfFocused(): TextRange?
    fun collapseSelectionIfFocused()
}

interface CrossBlockSelectionHost {
    fun onSelectingStarted()
    fun textLengthOf(blockId: String): Int?
    fun revealFocus(step: SelectionStep)
    fun replaceSelectionWithTypedText(typedText: String)
    fun placeCaret(position: BlockTextPosition)
    fun selectBlock(blockId: String)
    fun clearBlockSelection()
    fun scrollByPage(downward: Boolean, afterScroll: (didScroll: Boolean) -> Unit)
}

private data class CaretGoal(val position: BlockTextPosition, val windowX: Float)

data class BlockSelectionBoxAnchor(val blockId: String?, val distanceFromBlockEdge: Float)

enum class SelectionStep { CharacterBack, CharacterForward, LineUp, LineDown }

val LocalCrossBlockSelection = staticCompositionLocalOf<CrossBlockSelectionState?> { null }

@Stable
class CrossBlockSelectionState {
    private var anchor by mutableStateOf<BlockTextPosition?>(null)
    private var focus by mutableStateOf<BlockTextPosition?>(null)
    var blockIdsInOrder by mutableStateOf<List<String>>(emptyList())
    var host: CrossBlockSelectionHost? = null
    var focusFieldAboveBlocks: (() -> Unit)? = null
    private var caretGoal: CaretGoal? = null
    var longPressedWord: CrossBlockTextRange? = null
        private set
    var isBeingTouched by mutableStateOf(false)
    var magnifiedPointInWindow by mutableStateOf<Offset?>(null)
        private set
    var blockSelectionBoxInList by mutableStateOf<Rect?>(null)

    private var listCoordinates: LayoutCoordinates? = null
    private val blockCoordinates = mutableMapOf<String, LayoutCoordinates>()
    private val blockContentCoordinates = mutableMapOf<String, LayoutCoordinates>()
    private val selectableTextFields = mutableMapOf<String, SelectableTextField>()

    val range: CrossBlockTextRange?
        get() {
            val anchor = anchor ?: return null
            val focus = focus ?: return null
            return orderedTextRange(anchor, focus, blockIdsInOrder)
        }

    val isActive: Boolean get() = range != null

    val anchorPosition: BlockTextPosition? get() = anchor

    val focusPosition: BlockTextPosition? get() = focus

    fun blockIdsInSelection(): List<String> = range?.let { blockIdsInRange(it, blockIdsInOrder) }.orEmpty()

    fun startAt(position: BlockTextPosition) {
        anchor = position
        focus = position
        host?.onSelectingStarted()
    }

    fun startFromTextField(blockId: String, fieldSelection: TextRange, step: SelectionStep): Boolean {
        anchor = BlockTextPosition(blockId, fieldSelection.start)
        focus = BlockTextPosition(blockId, fieldSelection.end)
        val movedFocus = focusMovedBy(step)
        if (movedFocus == null) {
            clear()
            return false
        }
        host?.onSelectingStarted()
        focus = movedFocus
        host?.revealFocus(step)
        return true
    }

    fun selectWord(blockId: String, word: TextRange) {
        val wordStart = BlockTextPosition(blockId, word.start)
        val wordEnd = BlockTextPosition(blockId, word.end)
        startAt(wordStart)
        focus = wordEnd
        longPressedWord = CrossBlockTextRange(wordStart, wordEnd)
    }

    fun extendLongPressedWordTo(position: BlockTextPosition) {
        val word = longPressedWord ?: return
        when {
            position.comesBefore(word.start) -> {
                anchor = word.end
                focus = position
            }
            word.end.comesBefore(position) -> {
                anchor = word.start
                focus = position
            }
            else -> {
                anchor = word.start
                focus = word.end
            }
        }
    }

    fun forgetLongPressedWord() {
        longPressedWord = null
    }

    fun startFromFocusedTextSelection(blockId: String, towards: BlockTextPosition): Boolean {
        val fieldSelection = selectableTextFields[blockId]?.selectionIfFocused()?.takeIf { !it.collapsed } ?: return false
        val movesForward = blockIdsInOrder.indexOf(towards.blockId) > blockIdsInOrder.indexOf(blockId)
        startAt(BlockTextPosition(blockId, if (movesForward) fieldSelection.min else fieldSelection.max))
        return true
    }

    fun takeOverFocusedTextSelection() {
        val (blockId, fieldSelection) = selectableTextFields.entries.firstNotNullOfOrNull { (blockId, field) ->
            field.selectionIfFocused()?.takeIf { !it.collapsed }?.let { blockId to it }
        } ?: return
        startAt(BlockTextPosition(blockId, fieldSelection.start))
        focus = BlockTextPosition(blockId, fieldSelection.end)
    }

    fun collapseFocusedTextSelection() {
        selectableTextFields.values.forEach { it.collapseSelectionIfFocused() }
    }

    fun magnifyFocusLineAt(pointInWindow: Offset) {
        val focus = focus ?: return
        val focusLine = selectableTextFields[focus.blockId]?.cursorRectInWindow(focus.offset)
        magnifiedPointInWindow = focusLine?.let { Offset(pointInWindow.x, it.center.y) }
    }

    fun hideMagnifier() {
        magnifiedPointInWindow = null
    }

    fun startMovingEdge(movesStart: Boolean) {
        val range = range ?: return
        longPressedWord = null
        anchor = if (movesStart) range.end else range.start
        focus = if (movesStart) range.start else range.end
    }

    fun selectWholeNote(): Boolean {
        val firstBlockId = blockIdsInOrder.firstOrNull() ?: return false
        val lastBlockId = blockIdsInOrder.last()
        startAt(BlockTextPosition(firstBlockId, 0))
        focus = BlockTextPosition(lastBlockId, host?.textLengthOf(lastBlockId) ?: 0)
        return true
    }

    fun extendByKeyboard(step: SelectionStep) {
        focus = focusMovedBy(step) ?: return
        host?.revealFocus(step)
    }

    fun selectFromTextFieldToEdgeOfNote(blockId: String, fieldSelection: TextRange, toEnd: Boolean): Boolean {
        val edge = edgeOfNote(toEnd)?.takeIf { it.blockId != blockId } ?: return false
        anchor = BlockTextPosition(blockId, fieldSelection.start)
        focus = edge
        host?.onSelectingStarted()
        host?.revealFocus(if (toEnd) SelectionStep.LineDown else SelectionStep.LineUp)
        return true
    }

    fun extendToEdgeOfNote(toEnd: Boolean) {
        focus = edgeOfNote(toEnd) ?: return
        host?.revealFocus(if (toEnd) SelectionStep.LineDown else SelectionStep.LineUp)
    }

    private fun edgeOfNote(toEnd: Boolean): BlockTextPosition? {
        val edgeBlockId = (if (toEnd) blockIdsInOrder.lastOrNull() else blockIdsInOrder.firstOrNull()) ?: return null
        return BlockTextPosition(edgeBlockId, if (toEnd) host?.textLengthOf(edgeBlockId) ?: 0 else 0)
    }

    fun moveCaret(
        from: BlockTextPosition,
        step: SelectionStep,
        selectsBlocksWithoutText: Boolean,
        moveInsideBlock: (Int) -> Unit
    ): Boolean {
        val host = host ?: return false
        val goalX = goalXFor(from)
        val field = selectableTextFields[from.blockId]
        val offsetInsideBlock = when (step) {
            SelectionStep.LineUp -> field?.storedOffsetOnNextLine(from.offset, downward = false, windowX = goalX)
            SelectionStep.LineDown -> field?.storedOffsetOnNextLine(from.offset, downward = true, windowX = goalX)
            SelectionStep.CharacterBack, SelectionStep.CharacterForward -> null
        }
        if (offsetInsideBlock != null) {
            rememberGoal(BlockTextPosition(from.blockId, offsetInsideBlock), step, goalX)
            moveInsideBlock(offsetInsideBlock)
            return true
        }
        return moveCaretOutOfBlock(from, step, goalX, host, selectsBlocksWithoutText)
    }

    fun moveCaretFromSelectedBlock(blockId: String, step: SelectionStep): Boolean {
        val host = host ?: return false
        val from = BlockTextPosition(blockId, 0)
        return moveCaretOutOfBlock(from, step, goalXFor(from), host, selectsBlocksWithoutText = true)
    }

    fun moveCaretAboveBlocks(): Boolean {
        val fieldAbove = focusFieldAboveBlocks ?: return false
        caretGoal = null
        host?.clearBlockSelection()
        fieldAbove()
        return true
    }

    fun moveCaretByPage(from: BlockTextPosition, downward: Boolean): Boolean {
        val host = host ?: return false
        val caretPoint = selectableTextFields[from.blockId]?.cursorRectInWindow(from.offset)?.center ?: return false
        host.scrollByPage(downward) { didScroll ->
            val target = if (didScroll) positionAt(caretPoint, mustBeInsideBlock = false) else null
            if (target == null) {
                moveCaretToEdgeOfNote(toEnd = downward)
            } else {
                caretGoal = null
                goTo(target, host)
            }
        }
        return true
    }

    fun moveCaretIntoFirstBlock(windowX: Float?, selectsBlocksWithoutText: Boolean): Boolean {
        val host = host ?: return false
        val firstBlockId = blockIdsInOrder.firstOrNull { selectsBlocksWithoutText || host.textLengthOf(it) != null } ?: return false
        val offset = selectableTextFields[firstBlockId]?.storedOffsetOnOuterLine(onFirstLine = true, windowX = windowX) ?: 0
        val target = BlockTextPosition(firstBlockId, offset)
        caretGoal = windowX?.let { CaretGoal(target, it) }
        goTo(target, host)
        return true
    }

    fun moveCaretToEdgeOfNote(toEnd: Boolean): Boolean {
        val host = host ?: return false
        val blockIdsWithText = blockIdsInOrder.filter { host.textLengthOf(it) != null }
        val blockId = (if (toEnd) blockIdsWithText.lastOrNull() else blockIdsWithText.firstOrNull()) ?: return false
        caretGoal = null
        host.placeCaret(BlockTextPosition(blockId, if (toEnd) host.textLengthOf(blockId) ?: 0 else 0))
        return true
    }

    private fun moveCaretOutOfBlock(
        from: BlockTextPosition,
        step: SelectionStep,
        goalX: Float?,
        host: CrossBlockSelectionHost,
        selectsBlocksWithoutText: Boolean
    ): Boolean {
        val target = positionInNeighbourBlock(from, step, goalX, skipsBlocksWithoutText = !selectsBlocksWithoutText)
        if (target == null) {
            val movesBack = step == SelectionStep.LineUp || step == SelectionStep.CharacterBack
            return movesBack && moveCaretAboveBlocks()
        }
        rememberGoal(target, step, goalXCarriedInto(target.blockId, from.blockId, goalX))
        goTo(target, host)
        return true
    }

    private fun goTo(target: BlockTextPosition, host: CrossBlockSelectionHost) {
        if (host.textLengthOf(target.blockId) == null) host.selectBlock(target.blockId) else host.placeCaret(target)
    }

    private fun goalXFor(from: BlockTextPosition): Float? =
        caretGoal?.takeIf { it.position == from }?.windowX
            ?: selectableTextFields[from.blockId]?.cursorRectInWindow(from.offset)?.left

    private fun rememberGoal(position: BlockTextPosition, step: SelectionStep, goalX: Float?) {
        val movesByLine = step == SelectionStep.LineUp || step == SelectionStep.LineDown
        caretGoal = if (movesByLine && goalX != null) CaretGoal(position, goalX) else null
    }

    fun extendTo(position: BlockTextPosition) {
        focus = position
    }

    fun clear() {
        anchor = null
        focus = null
        longPressedWord = null
    }

    fun selectedTextRangeIn(blockId: String, textLength: Int): TextRange? {
        val range = range ?: return null
        if (blockId !in blockIdsInSelection()) return null
        val from = if (blockId == range.start.blockId) range.start.offset.coerceIn(0, textLength) else 0
        val to = if (blockId == range.end.blockId) range.end.offset.coerceIn(from, textLength) else textLength
        return TextRange(from, to)
    }

    fun contains(position: BlockTextPosition): Boolean {
        val range = range ?: return false
        if (position.blockId !in blockIdsInSelection()) return false
        if (position.blockId == range.start.blockId && position.offset < range.start.offset) return false
        if (position.blockId == range.end.blockId && position.offset > range.end.offset) return false
        return true
    }

    fun isBlockInRange(blockId: String): Boolean = blockId in blockIdsInSelection()

    fun continuesPastBlock(blockId: String): Boolean {
        val range = range ?: return false
        return blockId != range.end.blockId && blockId in blockIdsInSelection()
    }

    fun hasTextField(blockId: String): Boolean = blockId in selectableTextFields

    fun focusedTextSelectionAnchor(): BlockTextPosition? = selectableTextFields.entries.firstNotNullOfOrNull { (blockId, field) ->
        field.selectionIfFocused()?.let { BlockTextPosition(blockId, it.start) }
    }

    fun scrollNeededToShowFocus(topInsetPx: Float, bottomInsetPx: Float): Float? {
        val focus = focus ?: return null
        val list = listCoordinates?.takeIf { it.isAttached } ?: return null
        val focusRect = cursorRectInWindow(focus) ?: return null
        val visibleTop = list.positionInWindow().y + topInsetPx
        val visibleBottom = list.positionInWindow().y + list.size.height - bottomInsetPx
        return when {
            focusRect.top < visibleTop -> focusRect.top - visibleTop
            focusRect.bottom > visibleBottom -> focusRect.bottom - visibleBottom
            else -> 0f
        }
    }

    fun cursorRectInWindow(position: BlockTextPosition): Rect? =
        selectableTextFields[position.blockId]?.cursorRectInWindow(position.offset)
            ?: blockCoordinates[position.blockId]?.takeIf { it.isAttached }?.let { Rect(it.positionInWindow(), it.size.toSize()) }

    fun rememberListCoordinates(coordinates: LayoutCoordinates) {
        listCoordinates = coordinates
    }

    fun windowPointOf(pointInList: Offset): Offset? = listCoordinates?.takeIf { it.isAttached }?.localToWindow(pointInList)

    fun rememberBlockCoordinates(blockId: String, coordinates: LayoutCoordinates) {
        blockCoordinates.rememberOnlyFor(blockId, coordinates)
    }

    fun rememberBlockContentCoordinates(blockId: String, coordinates: LayoutCoordinates) {
        blockContentCoordinates.rememberOnlyFor(blockId, coordinates)
    }

    private fun MutableMap<String, LayoutCoordinates>.rememberOnlyFor(blockId: String, coordinates: LayoutCoordinates) {
        entries.removeAll { (otherBlockId, otherCoordinates) -> otherCoordinates === coordinates && otherBlockId != blockId }
        this[blockId] = coordinates
    }

    fun forgetBlockCoordinates(blockId: String) {
        if (blockCoordinates[blockId]?.isAttached != true) blockCoordinates.remove(blockId)
        if (blockContentCoordinates[blockId]?.isAttached != true) blockContentCoordinates.remove(blockId)
    }

    fun isEmptySpaceAt(pointInWindow: Offset): Boolean {
        val blockId = blockIdAt(pointInWindow) ?: return isBelowLastBlock(pointInWindow.y)
        val content = blockContentCoordinates[blockId]?.takeIf { it.isAttached } ?: return false
        val contentLeft = content.positionInWindow().x
        return pointInWindow.x < contentLeft || pointInWindow.x > contentLeft + content.size.width
    }

    fun blockIdUnderSelectionBoxCorner(pointInWindow: Offset): String? =
        if (isBelowLastBlock(pointInWindow.y)) null else positionAt(pointInWindow, mustBeInsideBlock = false)?.blockId

    fun selectionBoxAnchorAt(pointInWindow: Offset): BlockSelectionBoxAnchor? {
        val blockId = blockIdUnderSelectionBoxCorner(pointInWindow)
        val edgeY = selectionBoxAnchorEdgeY(blockId) ?: return null
        return BlockSelectionBoxAnchor(blockId, pointInWindow.y - edgeY)
    }

    fun selectionBoxAnchorYInList(anchor: BlockSelectionBoxAnchor): Float? {
        val list = listCoordinates?.takeIf { it.isAttached } ?: return null
        val edgeY = selectionBoxAnchorEdgeY(anchor.blockId)
        if (edgeY != null) return list.windowToLocal(Offset(0f, edgeY + anchor.distanceFromBlockEdge)).y
        val anchorIndex = blockIdsInOrder.indexOf(anchor.blockId ?: blockIdsInOrder.lastOrNull())
        val firstVisibleIndex = blockIdsInOrder.indexOfFirst { blockCoordinates[it]?.isAttached == true }
        if (anchorIndex == -1 || firstVisibleIndex == -1) return null
        return if (anchorIndex < firstVisibleIndex) -1f else list.size.height + 1f
    }

    private fun selectionBoxAnchorEdgeY(blockId: String?): Float? {
        val edgeBlockId = blockId ?: blockIdsInOrder.lastOrNull() ?: return null
        val coordinates = blockCoordinates[edgeBlockId]?.takeIf { it.isAttached } ?: return null
        val top = coordinates.positionInWindow().y
        return if (blockId == null) top + coordinates.size.height else top
    }

    fun blockIdsTouchedBySelectionBox(anchorBlockId: String?, pointerBlockId: String?): List<String> {
        val cornerIndexes = listOfNotNull(anchorBlockId, pointerBlockId).map { blockIdsInOrder.indexOf(it) }.filter { it != -1 }
        val firstIndex = cornerIndexes.minOrNull() ?: return emptyList()
        val reachesBelowLastBlock = anchorBlockId == null || pointerBlockId == null
        val lastIndex = if (reachesBelowLastBlock) blockIdsInOrder.lastIndex else cornerIndexes.max()
        return blockIdsInOrder.subList(firstIndex, lastIndex + 1)
    }

    private fun blockIdAt(pointInWindow: Offset): String? {
        val (blockId, distance) = closestBlockTo(pointInWindow) ?: return null
        return blockId.takeIf { distance == 0f }
    }

    private fun isBelowLastBlock(y: Float): Boolean {
        val lastBlock = blockIdsInOrder.lastOrNull()?.let { blockCoordinates[it] }?.takeIf { it.isAttached } ?: return false
        return y > lastBlock.positionInWindow().y + lastBlock.size.height
    }

    fun registerTextField(blockId: String, field: SelectableTextField) {
        selectableTextFields[blockId] = field
    }

    fun forgetTextField(blockId: String, field: SelectableTextField) {
        if (selectableTextFields[blockId] === field) selectableTextFields.remove(blockId)
    }

    fun positionAt(pointInWindow: Offset, mustBeInsideBlock: Boolean): BlockTextPosition? {
        val (blockId, distance) = closestBlockTo(pointInWindow) ?: return null
        if (mustBeInsideBlock && distance > 0f) return null
        val offset = selectableTextFields[blockId]?.storedOffsetAt(pointInWindow) ?: 0
        return BlockTextPosition(blockId, offset)
    }

    private fun focusMovedBy(step: SelectionStep): BlockTextPosition? {
        val focus = focus ?: return null
        val goalX = goalXFor(focus)
        val field = selectableTextFields[focus.blockId]
        val offsetInsideBlock = when (step) {
            SelectionStep.CharacterBack -> field?.storedOffsetBeside(focus.offset, forward = false)
            SelectionStep.CharacterForward -> field?.storedOffsetBeside(focus.offset, forward = true)
            SelectionStep.LineUp -> field?.storedOffsetOnNextLine(focus.offset, downward = false, windowX = goalX)
            SelectionStep.LineDown -> field?.storedOffsetOnNextLine(focus.offset, downward = true, windowX = goalX)
        }
        val movedFocus = offsetInsideBlock?.let { BlockTextPosition(focus.blockId, it) }
            ?: positionInNeighbourBlock(focus, step, goalX, skipsBlocksWithoutText = false)
            ?: return null
        rememberGoal(movedFocus, step, goalXCarriedInto(movedFocus.blockId, focus.blockId, goalX))
        return movedFocus
    }

    private fun positionInNeighbourBlock(
        from: BlockTextPosition,
        step: SelectionStep,
        cursorX: Float?,
        skipsBlocksWithoutText: Boolean
    ): BlockTextPosition? {
        val movesForward = step == SelectionStep.CharacterForward || step == SelectionStep.LineDown
        val fromIndex = blockIdsInOrder.indexOf(from.blockId)
        if (fromIndex == -1) return null
        val blockIdsInDirection = if (movesForward) blockIdsInOrder.drop(fromIndex + 1) else blockIdsInOrder.take(fromIndex).asReversed()
        val neighbourId = blockIdsInDirection.firstOrNull { !skipsBlocksWithoutText || host?.textLengthOf(it) != null } ?: return null
        val neighbourField = selectableTextFields[neighbourId]
        val neighbourLength = host?.textLengthOf(neighbourId) ?: 0
        val cursorXInNeighbour = goalXCarriedInto(neighbourId, from.blockId, cursorX)
        val offsetInNeighbour = when (step) {
            SelectionStep.CharacterForward -> 0
            SelectionStep.CharacterBack -> neighbourLength
            SelectionStep.LineDown -> neighbourField?.storedOffsetOnOuterLine(onFirstLine = true, windowX = cursorXInNeighbour) ?: 0
            SelectionStep.LineUp -> neighbourField?.storedOffsetOnOuterLine(onFirstLine = false, windowX = cursorXInNeighbour) ?: neighbourLength
        }
        return BlockTextPosition(neighbourId, offsetInNeighbour)
    }

    private fun goalXCarriedInto(blockId: String, fromBlockId: String, goalX: Float?): Float? {
        if (goalX == null) return null
        val fromBlock = blockCoordinates[fromBlockId]?.takeIf { it.isAttached } ?: return goalX
        val toBlock = blockCoordinates[blockId]?.takeIf { it.isAttached } ?: return goalX
        val fromLeft = fromBlock.positionInWindow().x
        val toLeft = toBlock.positionInWindow().x
        val areSideBySide = toLeft >= fromLeft + fromBlock.size.width || fromLeft >= toLeft + toBlock.size.width
        return if (areSideBySide) goalX - fromLeft + toLeft else goalX
    }

    private fun BlockTextPosition.comesBefore(other: BlockTextPosition): Boolean {
        val index = blockIdsInOrder.indexOf(blockId)
        val otherIndex = blockIdsInOrder.indexOf(other.blockId)
        return index < otherIndex || (index == otherIndex && offset < other.offset)
    }

    private fun closestBlockTo(pointInWindow: Offset): Pair<String, Float>? {
        val blockIdsInNote = blockIdsInOrder.toSet()
        val closestBlock = blockCoordinates.entries
            .filter { it.value.isAttached && it.key in blockIdsInNote }
            .minWithOrNull(
                compareBy(
                    { verticalDistance(it.value, pointInWindow.y) },
                    { horizontalDistance(it.value, pointInWindow.x) }
                )
            )
            ?: return null
        return closestBlock.key to verticalDistance(closestBlock.value, pointInWindow.y)
    }

    private fun horizontalDistance(coordinates: LayoutCoordinates, x: Float): Float {
        val left = coordinates.positionInWindow().x
        val right = left + coordinates.size.width
        return when {
            x < left -> left - x
            x > right -> x - right
            else -> 0f
        }
    }

    private fun verticalDistance(coordinates: LayoutCoordinates, y: Float): Float {
        val top = coordinates.positionInWindow().y
        val bottom = top + coordinates.size.height
        return when {
            y < top -> top - y
            y > bottom -> y - bottom
            else -> 0f
        }
    }
}
