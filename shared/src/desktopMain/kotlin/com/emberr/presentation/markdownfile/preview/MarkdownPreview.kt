// Describes how a Markdown file looks on screen while its text stays exactly as written in the file.
package com.emberr.presentation.markdownfile.preview

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.OffsetMapping
import com.emberr.domain.model.CalloutType
import com.emberr.domain.model.TextAlignment
import com.emberr.presentation.markdownfile.links.LinkTargets
import com.emberr.presentation.markdownfile.pictures.ShownPicture
import com.emberr.presentation.shared.editor.links.rememberWebLinkColor
import com.emberr.ui.theme.LocalAppIsDark

/** A part of the file's text, from start up to but not including end. */
data class SourceRange(val start: Int, val end: Int) {
    /** Whether the character at the index is in this part. */
    fun containsCharacter(index: Int): Boolean = index in start until end
}

/** A part of the text on screen, where both ends are cursor positions. */
data class ShownRange(val start: Int, val end: Int)

/** The parts of a shape's first and last line that stay outside it, in sp. */
data class OuterGaps(val above: Float = 0f, val below: Float = 0f)

/** Where a box stands, which decides its color and width and the room below it. */
enum class BoxPlace { PAGE, QUOTE, CALLOUT }

/** Shapes drawn behind the text. */
sealed interface PreviewDecoration {
    val shownRange: ShownRange
    val outerGaps: OuterGaps get() = OuterGaps()

    /** The first text you can see in the shape, which buttons beside it line up with. */
    val firstTextOffset: Int get() = shownRange.start

    /** The colored box around a callout. */
    data class CalloutBox(
        override val shownRange: ShownRange,
        override val outerGaps: OuterGaps,
        val calloutType: CalloutType
    ) : PreviewDecoration
    /** The box around an aside. */
    data class PlainBox(
        override val shownRange: ShownRange,
        override val outerGaps: OuterGaps,
        override val firstTextOffset: Int
    ) : PreviewDecoration
    /** The bar beside quoted lines. */
    data class QuoteBar(override val shownRange: ShownRange) : PreviewDecoration
    /** The box around code; the code is empty when there is nothing to copy. */
    data class CodeBox(
        override val shownRange: ShownRange,
        override val outerGaps: OuterGaps,
        override val firstTextOffset: Int,
        val code: String,
        val place: BoxPlace = BoxPlace.PAGE
    ) : PreviewDecoration
    /** The line across the page. */
    data class DividerLine(override val shownRange: ShownRange) : PreviewDecoration
}

/** A checkbox drawn over the gap left for it; stateIndex is where the file holds its " " or "x". */
data class PreviewCheckbox(val shownOffset: Int, val stateIndex: Int, val isChecked: Boolean)

/** A callout's icon drawn over the gap left for it. */
data class PreviewCalloutIcon(val shownOffset: Int, val calloutType: CalloutType)

/** A picture on its own line; shownPicture is null while it can't be shown, and captionRange is where its caption is or can be typed. */
data class PreviewPicture(
    val sourceRange: SourceRange,
    val shownOffset: Int,
    val address: String,
    val captionRange: SourceRange?,
    val shownPicture: ShownPicture?
) {
    /** The caption under a picture that is shown, which is the only part of its line that can be edited. */
    val editableCaption: SourceRange? get() = if (shownPicture == null) null else captionRange
}

/** One table cell and where the file holds its text, without the spaces around it. */
data class PreviewTableCell(val sourceRange: SourceRange, val text: String)

/** A table drawn over the empty lines left for it and its "New Row" button; layout is null while the page's width isn't known. */
data class PreviewTable(
    val sourceRange: SourceRange,
    val sourceText: String,
    val shownRange: ShownRange,
    val rows: List<List<PreviewTableCell>>,
    val columnAlignments: List<TextAlignment>,
    val layout: TableLayout?,
    val linkTargets: LinkTargets,
    /** The part of the last line that stays empty below the table, in sp. */
    val roomBelow: Float
) {
    val isInQuote: Boolean get() = quoteMarksOf(sourceText).isNotEmpty()
    val columnCount: Int get() = rows.maxOf { row -> row.size }

    /** Returns how a column is aligned, which is left when the "---" line is too short to say. */
    fun alignmentOf(columnIndex: Int): TextAlignment = columnAlignments.getOrNull(columnIndex) ?: TextAlignment.LEFT
}

/** Formatting around words: the text between the two markers is formatted. The closing one can be empty, as after a backslash. */
data class InlineFormatRange(val opening: SourceRange, val closing: SourceRange, val isFootnote: Boolean = false)

/** Two whole lines that only make sense together, such as the fences around code. */
data class LinePair(val opening: SourceRange, val closing: SourceRange)

/** A heading that is marked by a line of "=" or "-" under its title. */
data class UnderlinedHeading(val title: SourceRange, val underline: SourceRange)

/** The colors the preview gives to text; the theme decides the shades of highlights and code. */
data class MarkdownPreviewColors(
    val mutedText: Color,
    val link: Color,
    val codeBackground: Color,
    val isDarkTheme: Boolean
)

/** Remembers the preview colors of the current theme. */
@Composable
fun rememberMarkdownPreviewColors(): MarkdownPreviewColors {
    val colorScheme = MaterialTheme.colorScheme
    val linkColor = rememberWebLinkColor()
    val isDarkTheme = LocalAppIsDark.current
    return remember(colorScheme, linkColor, isDarkTheme) {
        MarkdownPreviewColors(
            mutedText = colorScheme.outline,
            link = linkColor,
            codeBackground = colorScheme.surface,
            isDarkTheme = isDarkTheme
        )
    }
}

/** The text on screen, everything drawn around it, and which parts of the file are hidden. */
class MarkdownPreview(
    val shownText: AnnotatedString,
    val offsetMapping: OffsetMapping,
    val decorations: List<PreviewDecoration>,
    val checkboxes: List<PreviewCheckbox>,
    val calloutIcons: List<PreviewCalloutIcon>,
    val tables: List<PreviewTable>,
    val pictures: List<PreviewPicture>,
    /** Markers at the start of a line, such as "# " or "> ". */
    val linePrefixes: List<SourceRange>,
    /** Markers around words, such as "**". */
    val inlineMarkers: List<SourceRange>,
    /** Lines the cursor skips, such as tables and code fences. */
    val lockedRanges: List<SourceRange>,
    val inlineFormats: List<InlineFormatRange>,
    val linePairs: List<LinePair>,
    /** Dividers and pictures that can't have a caption: they show no words, and Backspace below them deletes them. */
    val drawnLines: List<SourceRange>,
    /** Parts where Markdown means nothing, such as code. */
    val literalRanges: List<SourceRange>,
    val underlinedHeadings: List<UnderlinedHeading>
) {
    /** Lines whose words can't be made bold or colored: code, tables, dividers and captions. */
    val unformattableRanges: List<SourceRange>
        get() = lockedRanges + literalRanges + pictures.filter { it.editableCaption != null }.map { it.sourceRange }

    /** Lines that nothing can be added to or joined with: code, tables, dividers and pictures. */
    val fixedRanges: List<SourceRange>
        get() = literalRanges + lockedRanges + pictures.map { picture -> picture.sourceRange }

    /** Finds the underlined heading that a position is on, with its hidden line. */
    fun underlinedHeadingAt(position: Int): UnderlinedHeading? =
        underlinedHeadings.firstOrNull { heading -> position in heading.title.start..heading.underline.end }

    /** Finds the shown picture whose line a position is on, if it can have a caption. */
    fun captionedPictureAt(position: Int): PreviewPicture? = pictures.firstOrNull { picture ->
        picture.editableCaption != null && position in picture.sourceRange.start..picture.sourceRange.end
    }
}
