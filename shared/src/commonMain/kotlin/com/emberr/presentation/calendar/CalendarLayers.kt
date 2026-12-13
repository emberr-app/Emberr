package com.emberr.presentation.calendar

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp

private enum class CalendarLayerSlot { TimelineHeader, TopBar, Body, Overlays }

@Composable
internal fun CalendarLayers(
    timelineHeaderStartPadding: Dp,
    showsTimelineHeader: Boolean,
    timelineHeader: @Composable () -> Unit,
    topBar: @Composable (timelineHeaderHeight: Dp) -> Unit,
    body: @Composable BoxScope.(topBarHeight: Dp, timelineHeaderHeight: Dp) -> Unit,
    overlays: @Composable BoxScope.(topBarHeight: Dp) -> Unit,
    modifier: Modifier = Modifier
) {
    SubcomposeLayout(modifier = modifier.fillMaxSize()) { constraints ->
        val timelineHeaderStartPx = timelineHeaderStartPadding.roundToPx().coerceIn(0, constraints.maxWidth)
        val timelineHeaderPlaceables = if (showsTimelineHeader) {
            val timelineHeaderConstraints = Constraints(
                maxWidth = constraints.maxWidth - timelineHeaderStartPx,
                maxHeight = constraints.maxHeight
            )
            subcompose(CalendarLayerSlot.TimelineHeader, timelineHeader).map { it.measure(timelineHeaderConstraints) }
        } else {
            emptyList()
        }
        val timelineHeaderHeight = (timelineHeaderPlaceables.maxOfOrNull { it.height } ?: 0).toDp()

        val looseConstraints = constraints.copy(minWidth = 0, minHeight = 0)
        val topBarPlaceables = subcompose(CalendarLayerSlot.TopBar) { topBar(timelineHeaderHeight) }
            .map { it.measure(looseConstraints) }
        val topBarHeightPx = topBarPlaceables.maxOfOrNull { it.height } ?: 0
        val topBarHeight = topBarHeightPx.toDp()

        val bodyPlaceables = subcompose(CalendarLayerSlot.Body) {
            Box(modifier = Modifier.fillMaxSize()) { body(topBarHeight, timelineHeaderHeight) }
        }.map { it.measure(constraints) }
        val overlayPlaceables = subcompose(CalendarLayerSlot.Overlays) {
            Box(modifier = Modifier.fillMaxSize()) { overlays(topBarHeight) }
        }.map { it.measure(constraints) }

        layout(constraints.maxWidth, constraints.maxHeight) {
            bodyPlaceables.forEach { it.place(0, 0) }
            topBarPlaceables.forEach { it.place(0, 0) }
            timelineHeaderPlaceables.forEach { it.place(timelineHeaderStartPx, topBarHeightPx) }
            overlayPlaceables.forEach { it.place(0, 0) }
        }
    }
}
