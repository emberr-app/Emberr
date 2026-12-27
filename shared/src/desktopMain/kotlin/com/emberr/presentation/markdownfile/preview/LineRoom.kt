// Sets how much empty room lines get, using invisible characters, because a text field has no setting for space between lines.
package com.emberr.presentation.markdownfile.preview

import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.unit.sp

/** The invisible character that makes only its own line taller. */
internal const val LINE_ROOM_CHARACTER = '\u200B'

private const val LINE_ROOM_FONT_SIZE = 16f

/** The room above and below a line, and between the rows of a heading that wraps, all in sp. */
internal data class LineRoom(val above: Float, val below: Float, val betweenRows: Float = 0f)

/** The room between a box's edge and its first or last line, in sp. */
internal const val BOX_EDGE_ROOM = 14f

/** The room above the language name of a code box, with the gap outside the box included, in sp. */
internal const val CODE_LANGUAGE_ROOM = 21f

/** The part of a box's first and last line that stays outside the box, in sp. */
internal const val BOX_OUTER_GAP = 12f

/** The room between a code box or table at the end of a callout and the callout's edge, in sp. */
internal const val NESTED_BOX_GAP = 8f

/** The gap above a picture, and below one that can't have a caption, in sp. */
internal const val PICTURE_GAP = 6f

/** The gap between a picture and the top of the cursor in its caption, in sp. */
internal const val CAPTION_GAP = 6f

/** The part of a line without words that a picture can cover, in sp. */
private const val EMPTY_LINE_HEIGHT_UNDER_PICTURE = 16f

internal val textLineRoom = LineRoom(above = 2f, below = 2f)
internal val tableRowRoom = LineRoom(above = 4f, below = 4f)
private val largestHeadingRoom = LineRoom(above = 11f, below = 4f, betweenRows = 8f)
private val largeHeadingRoom = LineRoom(above = 7f, below = 4f, betweenRows = 4f)
private val mediumHeadingRoom = LineRoom(above = 5f, below = 4f, betweenRows = 2f)
private val smallHeadingRoom = LineRoom(above = 3f, below = 3f)

/** Gives the room around a heading; bigger headings get more. */
internal fun headingRoomFor(level: Int): LineRoom = when (level) {
    1 -> largestHeadingRoom
    2 -> largeHeadingRoom
    3 -> mediumHeadingRoom
    else -> smallHeadingRoom
}

/** Gives the room for a picture above its caption; without a caption it also covers most of its own empty line. */
internal fun pictureRoomFor(pictureHeight: Float, hasCaption: Boolean): LineRoom {
    val room = if (hasCaption) {
        PICTURE_GAP + pictureHeight + CAPTION_GAP
    } else {
        PICTURE_GAP + pictureHeight + PICTURE_GAP - EMPTY_LINE_HEIGHT_UNDER_PICTURE
    }
    return textLineRoom.copy(above = maxOf(room, textLineRoom.above))
}

/** Styles an invisible character so it adds room above its line. */
internal fun roomAboveStyle(room: Float): SpanStyle = roomStyle(shiftUpFor(room, LINE_ROOM_FONT_SIZE))

/** Styles an invisible character so it adds room below its line. */
internal fun roomBelowStyle(room: Float): SpanStyle = roomStyle(shiftUpFor(-room, LINE_ROOM_FONT_SIZE))

/** Styles the spaces in a heading so every row it wraps onto gets room above it. */
internal fun roomBetweenRowsStyle(room: Float, fontSize: Float): SpanStyle =
    SpanStyle(baselineShift = shiftUpFor(room, fontSize))

/** Styles the invisible character itself, which takes no width. */
private fun roomStyle(shift: BaselineShift): SpanStyle =
    SpanStyle(fontSize = LINE_ROOM_FONT_SIZE.sp, letterSpacing = 0.sp, baselineShift = shift)

/** Works out how far to move a character so its line grows by the room, counted in font sizes. */
private fun shiftUpFor(room: Float, fontSize: Float): BaselineShift = BaselineShift(room / fontSize)
