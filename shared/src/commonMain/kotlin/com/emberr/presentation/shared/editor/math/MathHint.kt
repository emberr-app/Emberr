// Shows the answer to typed math as faint text after the cursor and lets a tap accept it.
package com.emberr.presentation.shared.editor.math

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp

private const val NON_BREAKING_SPACE = '\u00A0'
private val TapRoomBesideHint = 12.dp
private val TapRoomAboveAndBelowHint = 8.dp

/** Adds the answer after the cursor on screen only, on top of the block's own text styling; the saved text never holds it. */
internal data class MathHintTransformation(
    private val blockTransformation: VisualTransformation,
    private val textWithMath: String,
    private val cursor: Int,
    private val hintText: String,
    private val hintColor: Color
) : VisualTransformation {

    /** Styles the text as usual, then puts the hint in at the cursor if this is still the text it was made for. */
    override fun filter(text: AnnotatedString): TransformedText {
        val blockText = blockTransformation.filter(text)
        if (text.text != textWithMath) return blockText

        val hintStart = blockText.offsetMapping.originalToTransformed(cursor)
        val textWithHint = buildAnnotatedString {
            append(blockText.text.subSequence(0, hintStart))
            withStyle(SpanStyle(color = hintColor)) { append(hintText.replace(' ', NON_BREAKING_SPACE)) }
            append(blockText.text.subSequence(hintStart, blockText.text.length))
        }
        return TransformedText(textWithHint, MathHintOffsets(blockText.offsetMapping, hintStart, hintText.length, cursor))
    }

    /** The characters the hint takes up in the text on screen. */
    fun displayedHintRange(): TextRange {
        val hintStart = blockTransformation.filter(AnnotatedString(textWithMath)).offsetMapping.originalToTransformed(cursor)
        return TextRange(hintStart, hintStart + hintText.length)
    }
}

/** Converts between saved and on-screen positions, keeping the cursor in front of the hint. */
private class MathHintOffsets(
    private val blockOffsets: OffsetMapping,
    private val hintStart: Int,
    private val hintLength: Int,
    private val cursor: Int
) : OffsetMapping {

    /** Moves positions after the cursor past the hint. */
    override fun originalToTransformed(offset: Int): Int {
        val displayedOffset = blockOffsets.originalToTransformed(offset)
        return if (offset <= cursor) displayedOffset else displayedOffset + hintLength
    }

    /** Turns any position inside the hint into the cursor's position. */
    override fun transformedToOriginal(offset: Int): Int = when {
        offset < hintStart -> blockOffsets.transformedToOriginal(offset)
        offset <= hintStart + hintLength -> cursor
        else -> blockOffsets.transformedToOriginal(offset - hintLength)
    }
}

/** Accepts the answer when the hint is tapped or clicked, before the text field can move the cursor. */
internal fun Modifier.acceptMathHintOnTap(
    hint: () -> MathHintTransformation?,
    textLayout: () -> TextLayoutResult?,
    onAccept: () -> Unit
): Modifier = pointerInput(Unit) {
    val roomBeside = TapRoomBesideHint.toPx()
    val roomAboveAndBelow = TapRoomAboveAndBelowHint.toPx()
    awaitEachGesture {
        val press = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        val shownHint = hint() ?: return@awaitEachGesture
        val layout = textLayout() ?: return@awaitEachGesture
        if (currentEvent.buttons.isSecondaryPressed) return@awaitEachGesture

        val tapArea = hintTapArea(layout, shownHint.displayedHintRange(), roomBeside, roomAboveAndBelow)
        if (!tapArea.contains(press.position)) return@awaitEachGesture

        press.consume()
        val release = waitForUpOrCancellation(PointerEventPass.Initial) ?: return@awaitEachGesture
        release.consume()
        onAccept()
    }
}

/** The hint's place on screen, with extra room after, above and below it for a finger. */
private fun hintTapArea(layout: TextLayoutResult, hintRange: TextRange, roomBeside: Float, roomAboveAndBelow: Float): Rect {
    val textLength = layout.layoutInput.text.length
    val startEdge = layout.getCursorRect(hintRange.start.coerceIn(0, textLength))
    val endEdge = layout.getCursorRect(hintRange.end.coerceIn(0, textLength))
    val endsOnSameLine = endEdge.top == startEdge.top
    val right = if (endsOnSameLine) endEdge.right + roomBeside else layout.size.width.toFloat()
    return Rect(
        topLeft = Offset(startEdge.left, startEdge.top - roomAboveAndBelow),
        bottomRight = Offset(right, startEdge.bottom + roomAboveAndBelow)
    )
}
