// Reads the list items of a Markdown file and draws the bullets, numbers and checkboxes in front of them.
package com.emberr.presentation.markdownfile.export.pdf.markdown

import androidx.compose.ui.text.AnnotatedString
import com.emberr.presentation.markdownfile.export.pdf.page.PdfMarker
import com.emberr.presentation.markdownfile.export.pdf.pictures.PdfIcons
import com.emberr.presentation.markdownfile.export.pdf.text.PdfTextLayout
import com.emberr.presentation.markdownfile.export.pdf.text.PdfTextStyle
import com.emberr.presentation.markdownfile.preview.bulletPrefix
import com.emberr.presentation.markdownfile.preview.checkboxPrefix
import com.emberr.presentation.markdownfile.preview.listLevelOf
import com.emberr.presentation.markdownfile.preview.numberedMarker

private const val LIST_LEVEL_WIDTH = 20f
private const val MARKER_WIDTH = 14f
private const val ROOM_AFTER_NUMBER = 4f
private const val BULLET = "\u2022"

/** A list item's Markdown text without its mark, how the text looks, and what is drawn in front of it. */
internal class PdfListItem(val text: String, val style: PdfTextStyle, val marker: PdfMarker)

/** Turns lines into list items. */
internal class PdfListItems(private val textLayout: PdfTextLayout, private val icons: PdfIcons) {

    /** Returns the list item on a line, or null for any other line. */
    fun itemIn(lineText: String, style: PdfTextStyle): PdfListItem? {
        val checkbox = checkboxPrefix.find(lineText)
        val bullet = bulletPrefix.find(lineText)
        val number = numberedMarker.find(lineText)
        return when {
            checkbox != null -> todoIn(checkbox, lineText, style)
            bullet != null -> {
                val marker = textMarkerOf(BULLET, bullet.groupValues[1], style)
                PdfListItem(lineText.substring(bullet.value.length), style, marker)
            }
            number != null -> {
                val marker = textMarkerOf(number.value.trim(), number.groupValues[1], style)
                PdfListItem(lineText.substring(number.value.length), style, marker)
            }
            else -> null
        }
    }

    /** Returns a to-do; the text of a finished one is muted and crossed out. */
    private fun todoIn(checkbox: MatchResult, lineText: String, style: PdfTextStyle): PdfListItem {
        val isChecked = checkbox.groupValues[2] != " "
        val icon = if (isChecked) icons.checkedCheckbox else icons.emptyCheckbox
        val indent = listLevelOf(checkbox.groupValues[1]) * LIST_LEVEL_WIDTH
        val marker = PdfMarker(indent + ICON_INDENT) { page, left, top, lineHeight ->
            page.drawIcon(icon, left + indent, top, lineHeight, ICON_SIZE, mutedColor)
        }
        val textStyle = if (isChecked) style.copy(color = mutedColor, isStruckThrough = true) else style
        return PdfListItem(lineText.substring(checkbox.value.length), textStyle, marker)
    }

    /** Returns a bullet or number at the level of its list item; long numbers push the text further to the right. */
    private fun textMarkerOf(markerText: String, spacesBefore: String, style: PdfTextStyle): PdfMarker {
        val markerLine = textLayout.singleLineOf(AnnotatedString(markerText), style)
        val indent = listLevelOf(spacesBefore) * LIST_LEVEL_WIDTH
        val markerWidth = maxOf(MARKER_WIDTH, markerLine.width + ROOM_AFTER_NUMBER)
        return PdfMarker(indent + markerWidth) { page, left, top, lineHeight ->
            page.drawText(markerLine, left + indent, top, lineHeight, style.size)
        }
    }
}
