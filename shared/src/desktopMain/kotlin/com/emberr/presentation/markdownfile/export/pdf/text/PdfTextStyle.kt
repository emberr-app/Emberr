// What a piece of text in a PDF looks like.
package com.emberr.presentation.markdownfile.export.pdf.text

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import com.emberr.presentation.shared.editor.links.WEB_LINK_TAG

/** The look of a piece of text; its size and how far it is raised are in points, and address is what a link opens. */
internal data class PdfTextStyle(
    val size: Float,
    val color: Color = Color.Black,
    val isBold: Boolean = false,
    val isItalic: Boolean = false,
    val isCode: Boolean = false,
    val background: Color = Color.Unspecified,
    val isUnderlined: Boolean = false,
    val isStruckThrough: Boolean = false,
    val raisedBy: Float = 0f,
    val address: String? = null
)

/** Returns the style of the text at a position, starting from the style of its whole line. */
internal fun styleAt(position: Int, text: AnnotatedString, lineStyle: PdfTextStyle): PdfTextStyle {
    var style = lineStyle
    for (span in text.spanStyles) {
        if (position in span.start until span.end) style = style.with(span.item)
    }
    val link = text.getStringAnnotations(WEB_LINK_TAG, position, position + 1).firstOrNull()
    return style.copy(address = link?.item)
}

/** Adds the formatting of the preview to a style; what it leaves open stays as it is. */
private fun PdfTextStyle.with(span: SpanStyle): PdfTextStyle {
    val weight = span.fontWeight
    val decoration = span.textDecoration
    return copy(
        size = if (span.fontSize.isEm) size * span.fontSize.value else size,
        color = if (span.color == Color.Unspecified) color else span.color,
        isBold = if (weight == null) isBold else weight >= FontWeight.SemiBold,
        isItalic = if (span.fontStyle == null) isItalic else span.fontStyle == FontStyle.Italic,
        isCode = isCode || span.fontFamily == FontFamily.Monospace,
        background = if (span.background == Color.Unspecified) background else span.background,
        isUnderlined = isUnderlined || (decoration != null && TextDecoration.Underline in decoration),
        isStruckThrough = isStruckThrough || (decoration != null && TextDecoration.LineThrough in decoration),
        raisedBy = raisedBy + (span.baselineShift?.multiplier ?: 0f) * size
    )
}
