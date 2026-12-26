// Draws the callout boxes, quote bars, code boxes and dividers behind the preview's text.
package com.emberr.presentation.markdownfile.preview

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.emberr.presentation.shared.editor.blockViews.callout.backgroundColor

/** The space between the sides of a box and its words. */
internal val boxSidePadding = 16.dp
private val boxCornerRadius = 12.dp
private val thinLineWidth = 2.dp

/** The color of the bar beside quoted lines. */
internal val quoteBarColor = Color(0xFFFFD54F)

/** Draws every decoration; the text of a box is narrower than the page's, so its box ends up as wide as the lines around it. */
fun DrawScope.drawPreviewDecorations(
    decorations: List<PreviewDecoration>,
    textLayout: TextLayoutResult,
    surfaceColor: Color,
    dividerColor: Color
) {
    for (decoration in decorations) {
        val top = textLayout.topOf(decoration.shownRange) + decoration.outerGaps.above.sp.toPx()
        val bottom = textLayout.bottomOf(decoration.shownRange) - decoration.outerGaps.below.sp.toPx()
        when (decoration) {
            is PreviewDecoration.CalloutBox -> drawBox(decoration.calloutType.backgroundColor(surfaceColor), top, bottom)
            is PreviewDecoration.PlainBox, is PreviewDecoration.CodeBox -> drawBox(surfaceColor, top, bottom)
            is PreviewDecoration.QuoteBar -> {
                val barX = -boxSidePadding.toPx() + thinLineWidth.toPx() / 2
                drawLine(quoteBarColor, Offset(barX, top), Offset(barX, bottom), thinLineWidth.toPx())
            }
            is PreviewDecoration.DividerLine -> {
                val lineY = (top + bottom) / 2
                drawLine(dividerColor, Offset(0f, lineY), Offset(size.width, lineY), thinLineWidth.toPx())
            }
        }
    }
}

/** Draws one rounded box around the text and the space beside it. */
private fun DrawScope.drawBox(color: Color, top: Float, bottom: Float) {
    val sidePadding = boxSidePadding.toPx()
    drawRoundRect(
        color = color,
        topLeft = Offset(-sidePadding, top),
        size = Size(size.width + sidePadding * 2, bottom - top),
        cornerRadius = CornerRadius(boxCornerRadius.toPx())
    )
}

/** Gives the top edge of the first line in the range. */
fun TextLayoutResult.topOf(range: ShownRange): Float = getLineTop(lineAt(range.start))

/** Gives the bottom edge of the last line in the range. */
fun TextLayoutResult.bottomOf(range: ShownRange): Float = getLineBottom(lineAt(range.end))

/** Finds the line of a screen position, staying inside the text that is laid out. */
fun TextLayoutResult.lineAt(shownOffset: Int): Int =
    getLineForOffset(shownOffset.coerceIn(0, layoutInput.text.length))
