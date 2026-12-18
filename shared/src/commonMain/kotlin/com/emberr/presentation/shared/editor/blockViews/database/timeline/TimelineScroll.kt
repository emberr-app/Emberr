// Keeps where the endless Timeline is scrolled to, counted in days from today, so it can scroll into any past or future month.
package com.emberr.presentation.shared.editor.blockViews.database.timeline

import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil
import kotlinx.datetime.plus
import kotlin.math.floor

private const val HALF_DAY = 0.5f

/** Follows how far the Timeline is scrolled, as the day under the middle of the view, and scrolls it by finger, wheel, edge drag or glide. */
@Stable
internal class TimelineScroll(private val today: LocalDate) {
    /** Days from the start of today to the middle of the view; the fraction is the part of a day. */
    var middleDayPosition by mutableFloatStateOf(HALF_DAY)
        private set

    /** Pixels per day, kept up to date by the Timeline, to turn scrolled pixels into days. */
    var dayWidthPixels = 1f

    /** Scrolls like a horizontal scroll bar: a positive amount moves later in time. */
    val scrollableState = ScrollableState { pixels ->
        middleDayPosition += pixels / dayWidthPixels
        pixels
    }

    /** Returns how many pixels the view's left edge is from the start of today, with days [dayWidthPixels] wide in a view [viewportWidthPixels] wide. */
    fun leftEdgePixels(dayWidthPixels: Float, viewportWidthPixels: Float): Float =
        middleDayPosition * dayWidthPixels - viewportWidthPixels / 2

    /** Returns the days, counted from today, that are at least partly in a view [viewportWidthPixels] wide with days [dayWidthPixels] wide. */
    fun shownDayIndices(dayWidthPixels: Float, viewportWidthPixels: Float): IntRange {
        val leftEdge = leftEdgePixels(dayWidthPixels, viewportWidthPixels)
        val firstIndex = floor(leftEdge / dayWidthPixels).toInt()
        val lastIndex = floor((leftEdge + viewportWidthPixels) / dayWidthPixels).toInt()
        return firstIndex..maxOf(firstIndex, lastIndex)
    }

    /** Returns the day [dayIndex] days after today. */
    fun dayAt(dayIndex: Int): LocalDate = today.plus(dayIndex, DateTimeUnit.DAY)

    /** Slides the view until the middle of [day] is in the middle of the view. */
    suspend fun glideTo(day: LocalDate) {
        val targetPosition = today.daysUntil(day) + HALF_DAY
        scrollableState.animateScrollBy((targetPosition - middleDayPosition) * dayWidthPixels)
    }
}
