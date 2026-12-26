// The colors and sizes that everything in a PDF shares, chosen for white paper.
package com.emberr.presentation.markdownfile.export.pdf.markdown

import androidx.compose.ui.graphics.Color
import com.emberr.presentation.markdownfile.export.pdf.text.PdfTextStyle
import com.emberr.presentation.markdownfile.preview.MarkdownPreviewColors
import com.emberr.presentation.shared.editor.links.LinkBlueOnLightBackground

private const val TEXT_SIZE = 11f

/** The size of checkboxes and callout icons, and how far the text beside them moves to the right. */
internal const val ICON_SIZE = 12f
internal const val ICON_INDENT = 18f

internal val mutedColor = Color(0xFF757575)
internal val boxColor = Color(0xFFF4F4F4)
internal val lineColor = Color(0xFFCCCCCC)

/** The colors of the preview, chosen for white paper. */
internal val paperColors = MarkdownPreviewColors(
    mutedText = mutedColor,
    link = LinkBlueOnLightBackground,
    codeBackground = boxColor,
    isDarkTheme = false
)

/** The normal text of a PDF. */
internal val paperTextStyle = PdfTextStyle(TEXT_SIZE)
