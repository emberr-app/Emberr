// Writes formatting markers into one line, around formatting it already has, so that Markdown reads every part as meant.
package com.emberr.presentation.markdownfile.format

import com.emberr.presentation.markdownfile.preview.InlineFormatRange
import com.emberr.presentation.markdownfile.preview.MarkdownPreview
import com.emberr.presentation.markdownfile.preview.SourceRange

/** Words to put markers around, with the ways to write the markers, best first. */
internal data class FormatPiece(val start: Int, val end: Int, val markerChoices: List<MarkerPair>)

/** A line with its new markers; positions tells where each character of the old line went. */
internal class PlacedLine(val text: String, val positions: IntArray, val writtenFormats: List<InlineFormatRange>)

/** A piece with the markers chosen for it. */
private data class PlacedPiece(val piece: FormatPiece, val markers: MarkerPair)

/** Formatting the line has already, with the part of it that is visible. */
private data class ExistingFormat(val range: InlineFormatRange, val visibleStart: Int, val visibleEnd: Int) {
    /** Whether the piece covers all visible words of this format. */
    fun isInside(start: Int, end: Int): Boolean = visibleStart >= start && visibleEnd <= end

    /** Whether the piece starts inside this format and ends outside of it, or the other way around. */
    fun crosses(start: Int, end: Int): Boolean {
        val overlaps = start < visibleEnd && end > visibleStart
        val holdsPiece = start >= visibleStart && end <= visibleEnd
        return overlaps && !holdsPiece && !isInside(start, end)
    }
}

/** Puts markers into one line of text without its list or quote marker. */
internal class FormatPlacement(private val line: String, private val inlinePreviewOf: (String) -> MarkdownPreview) {

    private val preview = inlinePreviewOf(line)
    private val isHidden = hiddenCharactersOf(preview, line.length)
    private val existingFormats = preview.inlineFormats.mapNotNull { format -> existingFormatOf(format) }

    /** Formats runs of characters that share the same markers; characters with null stay as they are. */
    fun lineWithFormats(markerChoicesByCharacter: List<List<MarkerPair>?>): PlacedLine {
        val placedPieces = mutableListOf<PlacedPiece>()
        for (piece in piecesOf(markerChoicesByCharacter)) {
            val markers = piece.markerChoices.firstOrNull { markers -> isReadAsMeant(placedPieces + PlacedPiece(piece, markers)) }
            if (markers != null) placedPieces += PlacedPiece(piece, markers)
        }
        return lineWith(placedPieces)
    }

    /** Whether the preview shows the same words and finds the formatting of every piece. */
    private fun isReadAsMeant(placedPieces: List<PlacedPiece>): Boolean {
        val placedLine = lineWith(placedPieces)
        val newPreview = inlinePreviewOf(placedLine.text)
        if (newPreview.shownText.text != preview.shownText.text) return false
        return placedLine.writtenFormats.all { written -> newPreview.inlineFormats.any { found -> found.includesMarkersOf(written) } }
    }

    /** Splits the line into pieces that share their markers and don't cross other formatting. */
    private fun piecesOf(markerChoicesByCharacter: List<List<MarkerPair>?>): List<FormatPiece> {
        val pieces = mutableListOf<FormatPiece>()
        val visiblePositions = line.indices.filter { index -> !isHidden[index] }
        var runStart = 0
        while (runStart < visiblePositions.size) {
            val markerChoices = markerChoicesByCharacter[visiblePositions[runStart]]
            var runEnd = runStart + 1
            while (runEnd < visiblePositions.size && markerChoicesByCharacter[visiblePositions[runEnd]] == markerChoices) runEnd++
            if (markerChoices != null) {
                pieces += piecesBetween(visiblePositions[runStart], visiblePositions[runEnd - 1] + 1, markerChoices)
            }
            runStart = runEnd
        }
        return pieces
    }

    /** Cuts a run wherever other formatting starts or ends in the middle of it, and leaves out spaces at the ends. */
    private fun piecesBetween(start: Int, end: Int, markerChoices: List<MarkerPair>): List<FormatPiece> {
        val wordPositions = (start until end).filter { index -> !isHidden[index] && !line[index].isWhitespace() }
        if (wordPositions.isEmpty()) return emptyList()
        val wordsStart = wordPositions.first()
        val wordsEnd = wordPositions.last() + 1
        val crossedFormat = existingFormats.firstOrNull { format -> format.crosses(wordsStart, wordsEnd) }
            ?: return listOf(FormatPiece(wordsStart, wordsEnd, markerChoices))
        val cutPosition = if (wordsStart < crossedFormat.visibleStart) crossedFormat.visibleStart else crossedFormat.visibleEnd
        return piecesBetween(wordsStart, cutPosition, markerChoices) + piecesBetween(cutPosition, wordsEnd, markerChoices)
    }

    /** Writes the line with the markers of the pieces, which are in order and don't overlap. */
    private fun lineWith(placedPieces: List<PlacedPiece>): PlacedLine {
        val newLine = StringBuilder()
        val positions = IntArray(line.length)
        val writtenFormats = mutableListOf<InlineFormatRange>()
        var copiedUntil = 0

        /** Copies the old line up to a position. */
        fun copyUntil(end: Int) {
            for (index in copiedUntil until end) {
                positions[index] = newLine.length
                newLine.append(line[index])
            }
            copiedUntil = end
        }

        /** Writes one marker and returns where it is. */
        fun write(marker: String): SourceRange {
            newLine.append(marker)
            return SourceRange(newLine.length - marker.length, newLine.length)
        }

        for ((piece, markers) in placedPieces) {
            copyUntil(openingPositionOf(piece))
            val opening = write(markers.opening)
            copyUntil(closingPositionOf(piece))
            writtenFormats += InlineFormatRange(opening, write(markers.closing))
        }
        copyUntil(line.length)
        return PlacedLine(newLine.toString(), positions, writtenFormats)
    }

    /** Finds the place before a piece and before the markers of any formatting that lies completely in it. */
    private fun openingPositionOf(piece: FormatPiece): Int {
        var position = piece.start
        while (true) {
            val outerFormat = existingFormats.firstOrNull { format ->
                format.range.opening.end == position && format.isInside(piece.start, piece.end)
            } ?: return position
            position = outerFormat.range.opening.start
        }
    }

    /** Finds the place behind a piece and behind the markers of any formatting that lies completely in it. */
    private fun closingPositionOf(piece: FormatPiece): Int {
        var position = piece.end
        while (true) {
            val outerFormat = existingFormats.firstOrNull { format ->
                val closing = format.range.closing
                closing.start == position && closing.end > position && format.isInside(piece.start, piece.end)
            } ?: return position
            position = outerFormat.range.closing.end
        }
    }

    /** Finds the visible part of a format, or returns null when it shows nothing. */
    private fun existingFormatOf(range: InlineFormatRange): ExistingFormat? {
        val visiblePositions = (range.opening.end until range.closing.start).filter { index -> !isHidden[index] }
        if (visiblePositions.isEmpty()) return null
        return ExistingFormat(range, visiblePositions.first(), visiblePositions.last() + 1)
    }
}

/** Marks which characters of a line are markers that the preview hides. */
internal fun hiddenCharactersOf(preview: MarkdownPreview, lineLength: Int): BooleanArray {
    val isHidden = BooleanArray(lineLength)
    for (marker in preview.inlineMarkers) isHidden.fill(true, marker.start, marker.end)
    return isHidden
}

/** Whether this format's markers contain the other's; "***" stands for the "**" and the "*" of two formats. */
private fun InlineFormatRange.includesMarkersOf(other: InlineFormatRange): Boolean =
    opening.start <= other.opening.start && opening.end >= other.opening.end &&
        closing.start <= other.closing.start && closing.end >= other.closing.end
