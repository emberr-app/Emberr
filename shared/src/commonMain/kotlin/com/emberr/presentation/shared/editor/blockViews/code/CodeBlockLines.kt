package com.emberr.presentation.shared.editor.blockViews.code

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.requireLayoutCoordinates
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.relocation.BringIntoViewModifierNode
import androidx.compose.ui.relocation.bringIntoView
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.emberr.domain.model.CodeBlock
import com.emberr.ui.theme.paperGrainIgnoresScrollInside

private val LineNumberGap = 12.dp

private class DrawnLineNumber(val top: Float, val layout: TextLayoutResult)

@Composable
internal fun codeBlockLinesModifier(block: CodeBlock, codeLayout: TextLayoutResult?, codeStyle: TextStyle): Modifier {
    val horizontalScrollState = rememberScrollState()
    val matchesHeaderInsets = Modifier.padding(start = CodeBlockSideInset, end = CodeBlockSideInset, bottom = CodeBlockVerticalInset)
    val scrollsSideways = if (block.wrapsLines) {
        Modifier
    } else {
        Modifier
            .asksParentsToScrollOnlyUpAndDown()
            .paperGrainIgnoresScrollInside()
            .horizontalScroll(horizontalScrollState)
    }
    if (!block.showsLineNumbers) return matchesHeaderInsets.then(scrollsSideways)

    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val lineNumberStyle = codeStyle.copy(
        color = MaterialTheme.colorScheme.outline,
        fontWeight = FontWeight.Normal,
        fontStyle = FontStyle.Normal,
        textDecoration = TextDecoration.None,
        background = Color.Unspecified
    )
    val laidOutCode = codeLayout?.layoutInput?.text?.text ?: block.code
    val lineCount = laidOutCode.count { it == '\n' } + 1
    val widestNumberWidth = remember(lineCount.toString().length, lineNumberStyle) {
        textMeasurer.measure("0".repeat(lineCount.toString().length), lineNumberStyle).size.width
    }
    val gutterWidth = with(density) { widestNumberWidth.toDp() } + LineNumberGap
    val lineNumbers = remember(codeLayout, lineNumberStyle) {
        codeLayout?.let { layout -> lineNumbersFor(layout) { textMeasurer.measure(it, lineNumberStyle) } }.orEmpty()
    }

    return matchesHeaderInsets
        .drawBehind {
            lineNumbers.forEach { lineNumber ->
                drawText(lineNumber.layout, topLeft = Offset(widestNumberWidth - lineNumber.layout.size.width.toFloat(), lineNumber.top))
            }
        }
        .padding(start = gutterWidth)
        .then(scrollsSideways)
}

private fun lineNumbersFor(codeLayout: TextLayoutResult, measure: (String) -> TextLayoutResult): List<DrawnLineNumber> {
    val code = codeLayout.layoutInput.text.text
    val lineNumbers = mutableListOf<DrawnLineNumber>()
    var lineStart = 0
    var number = 1
    while (true) {
        val top = codeLayout.getLineTop(codeLayout.getLineForOffset(lineStart))
        lineNumbers += DrawnLineNumber(top, measure(number.toString()))
        val lineEnd = code.indexOf('\n', lineStart)
        if (lineEnd == -1) break
        lineStart = lineEnd + 1
        number++
    }
    return lineNumbers
}

private fun Modifier.asksParentsToScrollOnlyUpAndDown(): Modifier = this then UpAndDownBringIntoViewElement

private data object UpAndDownBringIntoViewElement : ModifierNodeElement<UpAndDownBringIntoViewNode>() {
    override fun create() = UpAndDownBringIntoViewNode()

    override fun update(node: UpAndDownBringIntoViewNode) = Unit
}

private class UpAndDownBringIntoViewNode : Modifier.Node(), BringIntoViewModifierNode {

    override suspend fun bringIntoView(childCoordinates: LayoutCoordinates, boundsProvider: () -> Rect?) {
        val ownCoordinates = requireLayoutCoordinates()
        bringIntoView(
            bounds = trimmed@{
                if (!childCoordinates.isAttached || !ownCoordinates.isAttached) return@trimmed null
                val requested = boundsProvider()?.let { rect ->
                    Rect(ownCoordinates.localPositionOf(childCoordinates, rect.topLeft), rect.size)
                } ?: return@trimmed null
                val ownWidth = ownCoordinates.size.width.toFloat()
                Rect(
                    left = requested.left.coerceIn(0f, ownWidth),
                    top = requested.top,
                    right = requested.right.coerceIn(0f, ownWidth),
                    bottom = requested.bottom
                )
            }
        )
    }
}
