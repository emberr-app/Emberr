// Where a cropped cover image sits in its frame, from side to side and from top to bottom.
package com.emberr.domain.cover

const val CENTERED_COVER_POSITION = 0.5f

/** How far a cropped image is moved: 0 shows its left or top edge, 1 its right or bottom edge. */
data class CoverPosition(
    val horizontal: Float = CENTERED_COVER_POSITION,
    val vertical: Float = CENTERED_COVER_POSITION
)
