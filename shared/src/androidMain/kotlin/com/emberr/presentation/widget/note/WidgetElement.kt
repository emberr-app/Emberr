// The drawable pieces of a note - text lines, dividers and table records - and how blocks become them.
package com.emberr.presentation.widget.note

import com.emberr.domain.model.BookBlock
import com.emberr.domain.model.BookmarkBlock
import com.emberr.domain.model.BulletedListBlock
import com.emberr.domain.model.CalloutBlock
import com.emberr.domain.model.CalloutBoxBlock
import com.emberr.domain.model.CanvasBlock
import com.emberr.domain.model.CheckboxBlock
import com.emberr.domain.model.CodeBlock
import com.emberr.domain.model.ColumnBlock
import com.emberr.domain.model.ColumnsBlock
import com.emberr.domain.model.CredentialsBlock
import com.emberr.domain.model.DatabaseBlock
import com.emberr.domain.model.DocumentBlock
import com.emberr.domain.model.HeadingBlock
import com.emberr.domain.model.ImageBlock
import com.emberr.domain.model.LinkedNoteBlock
import com.emberr.domain.model.MovieBlock
import com.emberr.domain.model.NoteBlock
import com.emberr.domain.model.NumberedListBlock
import com.emberr.domain.model.PersonDetailBlock
import com.emberr.domain.model.PropertyBlock
import com.emberr.domain.model.QuoteBlock
import com.emberr.domain.model.ReadingListBlock
import com.emberr.domain.model.SolidDividerBlock
import com.emberr.domain.model.TableBlock
import com.emberr.domain.model.TaskPriority
import com.emberr.domain.model.TextBlock
import com.emberr.domain.model.ThreeDotDividerBlock
import com.emberr.domain.model.ToggleBlock
import com.emberr.domain.model.UnknownBlock
import com.emberr.domain.model.VoiceBlock
import com.emberr.domain.model.WatchlistBlock
import com.emberr.domain.model.highlightColorNameOrNull
import com.emberr.domain.model.inlineSpansOrEmpty
import com.emberr.domain.model.summaryLine
import com.emberr.domain.model.valueAsText
import com.emberr.domain.model.withColumnRowsStacked
import com.emberr.presentation.shared.components.text.loadShownBookmarkTitle
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import com.emberr.presentation.shared.editor.blockViews.callout.nameResource
import com.emberr.presentation.shared.editor.blockViews.book.nameResource as readingStatusNameResource
import com.emberr.presentation.shared.editor.blockViews.movie.nameResource as watchStatusNameResource
import com.emberr.presentation.shared.editor.blockViews.property.labelResource
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.editor_block_reading_list
import emberr.shared.generated.resources.widgets_label_prefix
import emberr.shared.generated.resources.widgets_linked_note
import emberr.shared.generated.resources.widgets_image
import emberr.shared.generated.resources.widgets_canvas
import emberr.shared.generated.resources.widgets_database
import emberr.shared.generated.resources.widgets_watchlist
import emberr.shared.generated.resources.widgets_credentials
import emberr.shared.generated.resources.widgets_voice_note_length
import emberr.shared.generated.resources.widgets_needs_newer_version
import emberr.shared.generated.resources.widgets_table
import org.jetbrains.compose.resources.getString

@Serializable
enum class WidgetTextStyleName { HEADING, SUBHEADING, BODY, QUOTE, CODE, SUBTLE }

@Serializable
enum class WidgetLineMarker { BULLET, UNCHECKED_BOX, CHECKED_BOX }

/** One drawable piece of a note in the widget: a text line, a divider or a table record. */
@Serializable
sealed interface WidgetElement {
    val key: String

    /** A line of text with its style, indent, highlights, and an optional bullet or to-do box. */
    @Serializable
    @SerialName("text")
    data class TextLine(
        override val key: String,
        val text: String,
        val style: WidgetTextStyleName,
        val indentationLevel: Int,
        val isStruckThrough: Boolean,
        val isHighlighted: Boolean = false,
        val highlightColorName: String? = null,
        val highlightedRanges: List<HighlightedRange> = emptyList(),
        val marker: WidgetLineMarker? = null,
        val checkboxPriority: TaskPriority = TaskPriority.NONE,
        val isInProgress: Boolean = false
    ) : WidgetElement

    @Serializable
    @SerialName("divider")
    data class DividerLine(
        override val key: String,
        val isDotted: Boolean = false
    ) : WidgetElement

    @Serializable
    @SerialName("record")
    data class Record(
        override val key: String,
        val fields: List<RecordField>,
        val indentationLevel: Int
    ) : WidgetElement
}

@Serializable
data class RecordField(
    val label: String,
    val value: String
)

@Serializable
data class HighlightedRange(
    val start: Int,
    val end: Int,
    val colorName: String? = null
)

private const val maximumRenderCost = 120
private const val maximumCharactersPerLine = 300
private const val maximumRecords = 8
private const val maximumFieldsPerRecord = 6
private const val maximumCharactersPerLabel = 40
private const val maximumCharactersPerValue = 120

/** Turns a note's blocks into widget lines until the widget's drawing budget runs out; in-progress marks show only when asked. */
suspend fun buildElementsFromBlocks(
    blocks: List<NoteBlock>,
    linkedNoteTitles: Map<String, String>,
    showsInProgressMarks: Boolean
): List<WidgetElement> {
    val collected = mutableListOf<WidgetElement>()
    var spentRenderCost = 0

    for (block in blocks.withColumnRowsStacked()) {
        if (block.isDeleted) continue

        for (element in convertBlockToElements(block, linkedNoteTitles, showsInProgressMarks)) {
            val elementCost = estimateRenderCost(element)
            if (spentRenderCost + elementCost > maximumRenderCost) return collected
            collected += element
            spentRenderCost += elementCost
        }
    }

    return collected
}

private fun estimateRenderCost(element: WidgetElement): Int = when (element) {
    is WidgetElement.TextLine -> 1 + element.highlightedRanges.size
    is WidgetElement.DividerLine -> 1
    is WidgetElement.Record -> element.fields.size * 2
}

/** Turns one block into the widget lines that show it. */
private suspend fun convertBlockToElements(
    block: NoteBlock,
    linkedNoteTitles: Map<String, String>,
    showsInProgressMarks: Boolean
): List<WidgetElement> = when (block) {
    is HeadingBlock -> textLine(
        block = block,
        text = block.text,
        style = if (block.level <= 1) WidgetTextStyleName.HEADING else WidgetTextStyleName.SUBHEADING
    )

    is TextBlock -> textLine(block, block.text, WidgetTextStyleName.BODY)

    is QuoteBlock -> if (block.text.isBlank()) {
        emptyList()
    } else {
        textLine(block, block.text.trimEnd() + "\u201D", WidgetTextStyleName.QUOTE, prefix = "\u201C")
    }

    is BulletedListBlock -> textLine(block, block.text, WidgetTextStyleName.BODY, marker = WidgetLineMarker.BULLET)

    is NumberedListBlock -> textLine(block, block.text, WidgetTextStyleName.BODY, prefix = "${block.number}.  ")

    is ToggleBlock -> textLine(block, block.text, WidgetTextStyleName.BODY, prefix = "▸  ")

    is CalloutBlock -> textLine(block, block.text, WidgetTextStyleName.BODY, prefix = getString(Res.string.widgets_label_prefix, getString(block.calloutType.nameResource)))

    is CheckboxBlock -> textLine(
        block = block,
        text = block.text,
        style = WidgetTextStyleName.BODY,
        isStruckThrough = block.isChecked || block.isStrikeThrough,
        marker = if (block.isChecked) WidgetLineMarker.CHECKED_BOX else WidgetLineMarker.UNCHECKED_BOX,
        checkboxPriority = block.priority,
        isInProgress = showsInProgressMarks && block.countsAsInProgress
    )

    is CodeBlock -> block.code.lines().mapIndexed { index, codeLine ->
        WidgetElement.TextLine(
            key = "${block.id}#$index",
            text = codeLine.take(maximumCharactersPerLine),
            style = WidgetTextStyleName.CODE,
            indentationLevel = block.indentationLevel,
            isStruckThrough = false
        )
    }

    is BookmarkBlock -> textLine(
        block = block,
        text = block.title?.takeIf { it.isNotBlank() }?.let { loadShownBookmarkTitle(it) } ?: block.url,
        style = WidgetTextStyleName.SUBTLE
    )

    is LinkedNoteBlock -> textLine(
        block = block,
        text = linkedNoteTitles[block.linkedNoteId] ?: getString(Res.string.widgets_linked_note),
        style = WidgetTextStyleName.SUBTLE
    )

    is ImageBlock -> textLine(block, getString(Res.string.widgets_image), WidgetTextStyleName.SUBTLE)

    is CanvasBlock -> textLine(block, getString(Res.string.widgets_canvas), WidgetTextStyleName.SUBTLE)

    is DatabaseBlock -> textLine(block, block.title.ifBlank { getString(Res.string.widgets_database) }, WidgetTextStyleName.SUBTLE)

    is MovieBlock -> summaryElements(block, block.summaryLine(watchStatusLabel = getString(block.watchStatus.watchStatusNameResource)))

    is BookBlock -> summaryElements(block, block.summaryLine(readingStatusLabel = getString(block.readingStatus.readingStatusNameResource)))

    is WatchlistBlock -> textLine(block, block.title.ifBlank { getString(Res.string.widgets_watchlist) }, WidgetTextStyleName.SUBTLE)

    is ReadingListBlock -> textLine(block, block.title.ifBlank { getString(Res.string.editor_block_reading_list) }, WidgetTextStyleName.SUBTLE)

    is CredentialsBlock -> textLine(block, block.serviceName.ifBlank { getString(Res.string.widgets_credentials) }, WidgetTextStyleName.SUBTLE)

    is PropertyBlock -> {
        val value = block.valueAsText()
        if (value.isBlank()) emptyList()
        else textLine(block, value, WidgetTextStyleName.BODY, prefix = getString(Res.string.widgets_label_prefix, block.propertyType?.let { getString(it.labelResource) } ?: block.customLabel))
    }

    is DocumentBlock -> textLine(block, block.fileName, WidgetTextStyleName.SUBTLE)

    is VoiceBlock -> textLine(
        block = block,
        text = getString(Res.string.widgets_voice_note_length, formatSecondsAsClock(block.durationSeconds)),
        style = WidgetTextStyleName.SUBTLE
    )

    is TableBlock -> convertTableToElements(block)

    is SolidDividerBlock -> listOf(WidgetElement.DividerLine(key = "${block.id}#0"))

    is ThreeDotDividerBlock -> listOf(WidgetElement.DividerLine(key = "${block.id}#0", isDotted = true))

    is PersonDetailBlock -> emptyList()

    is ColumnsBlock, is ColumnBlock, is CalloutBoxBlock -> emptyList()

    is UnknownBlock -> textLine(block, getString(Res.string.widgets_needs_newer_version), WidgetTextStyleName.SUBTLE)
}

/** Shows a movie's or book's summary as one line, or nothing before a title is chosen. */
private fun summaryElements(block: NoteBlock, summary: String?): List<WidgetElement> =
    if (summary == null) emptyList() else textLine(block, summary, WidgetTextStyleName.SUBTLE)

/** Turns one block's text into a single widget line, or nothing when the line is blank. */
private fun textLine(
    block: NoteBlock,
    text: String,
    style: WidgetTextStyleName,
    prefix: String = "",
    isStruckThrough: Boolean = block.isStrikeThrough,
    marker: WidgetLineMarker? = null,
    checkboxPriority: TaskPriority = TaskPriority.NONE,
    isInProgress: Boolean = false
): List<WidgetElement> {
    val trimmedLine = (prefix + text).trim()
    if (trimmedLine.isBlank()) return emptyList()

    val renderedText = trimmedLine.take(maximumCharactersPerLine)
    return listOf(
        WidgetElement.TextLine(
            key = "${block.id}#0",
            text = renderedText,
            style = style,
            indentationLevel = block.indentationLevel,
            isStruckThrough = isStruckThrough,
            isHighlighted = block.isHighlighted,
            highlightColorName = block.highlightColorNameOrNull(),
            highlightedRanges = highlightedRangesIn(block, prefix, text, renderedText),
            marker = marker,
            checkboxPriority = checkboxPriority,
            isInProgress = isInProgress
        )
    )
}

private fun highlightedRangesIn(
    block: NoteBlock,
    prefix: String,
    text: String,
    renderedText: String
): List<HighlightedRange> {
    if (block.isHighlighted) return emptyList()

    val highlightedSpans = block.inlineSpansOrEmpty().filter { span -> span.highlight }
    if (highlightedSpans.isEmpty()) return emptyList()

    val untrimmedLine = prefix + text
    val charactersDroppedFromStart = untrimmedLine.length - untrimmedLine.trimStart().length
    val shiftFromBlockTextToLine = prefix.length - charactersDroppedFromStart

    val rangesInLine = highlightedSpans
        .map { span ->
            HighlightedRange(
                start = (span.start + shiftFromBlockTextToLine).coerceIn(0, renderedText.length),
                end = (span.end + shiftFromBlockTextToLine).coerceIn(0, renderedText.length),
                colorName = span.highlightColorName
            )
        }
        .filter { range -> range.end > range.start }
        .sortedBy { range -> range.start }

    return mergeTouchingRanges(rangesInLine)
}

private fun mergeTouchingRanges(sortedRanges: List<HighlightedRange>): List<HighlightedRange> {
    val merged = mutableListOf<HighlightedRange>()
    for (range in sortedRanges) {
        val previous = merged.lastOrNull()
        if (previous != null && range.start <= previous.end && previous.colorName == range.colorName) {
            merged[merged.lastIndex] = previous.copy(end = maxOf(previous.end, range.end))
        } else {
            merged += range
        }
    }
    return merged
}

private suspend fun convertTableToElements(block: TableBlock): List<WidgetElement> {
    val records = buildRecords(
        key = block.id,
        allRows = block.rows,
        indentationLevel = block.indentationLevel
    )
    if (records.isEmpty()) return emptyList()

    val title = WidgetElement.TextLine(
        key = "${block.id}#title",
        text = getString(Res.string.widgets_table),
        style = WidgetTextStyleName.SUBHEADING,
        indentationLevel = block.indentationLevel,
        isStruckThrough = false
    )

    return listOf(title) + records
}

private fun buildRecords(
    key: String,
    allRows: List<List<String>>,
    indentationLevel: Int
): List<WidgetElement> {
    val nonEmptyRows = allRows.filter { row -> row.any { cell -> cell.isNotBlank() } }
    if (nonEmptyRows.size < 2) return emptyList()

    val labels = nonEmptyRows.first().map { label -> label.trim().take(maximumCharactersPerLabel) }

    return nonEmptyRows.drop(1).take(maximumRecords).mapIndexedNotNull { rowIndex, row ->
        val fields = row.take(maximumFieldsPerRecord).mapIndexedNotNull { cellIndex, cell ->
            val value = cell.trim().take(maximumCharactersPerValue)
            if (value.isBlank()) null else RecordField(
                label = labels.getOrNull(cellIndex).orEmpty().ifBlank { "—" },
                value = value
            )
        }

        if (fields.isEmpty()) null else WidgetElement.Record(
            key = "$key#record$rowIndex",
            fields = fields,
            indentationLevel = indentationLevel
        )
    }
}

private fun formatSecondsAsClock(totalSeconds: Int): String {
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return "$minutes:${seconds.toString().padStart(2, '0')}"
}
