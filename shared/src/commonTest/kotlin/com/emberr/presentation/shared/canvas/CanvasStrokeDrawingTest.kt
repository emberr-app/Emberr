package com.emberr.presentation.shared.canvas

import androidx.compose.ui.geometry.Offset
import com.emberr.data.local.room.entity.CanvasStrokeTool
import com.emberr.domain.canvas.CanvasStrokePoint
import com.emberr.domain.canvas.defaultStyle
import kotlin.test.Test
import kotlin.test.assertEquals

class CanvasStrokeDrawingTest {

    private val penWidth = CanvasStrokeTool.PEN.defaultStyle.width

    private fun straightLine(pressure: Float?) = (0..50).map { step -> CanvasStrokePoint(step * 2f, 0f, pressure) }

    private fun penOutline(points: List<CanvasStrokePoint>, usesPressure: Boolean = true) =
        canvasStrokeOutline(points, penWidth, usesPressure, isComplete = true)

    @Test
    fun aStrokeWherePressureIsMissingForSomePointsIsDrawnAsIfNoneHadPressure() {
        val mixed = straightLine(pressure = null).mapIndexed { index, point -> if (index % 2 == 0) point.copy(pressure = 1f) else point }

        assertEquals(penOutline(straightLine(pressure = null)), penOutline(mixed))
    }

    @Test
    fun aFastEraserSwipeIsCheckedAlongTheWholeWayAndNotJustWhereItLanded() {
        val positions = eraserPositionsBetween(Offset(0f, 0f), Offset(100f, 0f), spacing = 10f)

        assertEquals(10, positions.size)
        assertEquals(Offset(100f, 0f), positions.last())
        assertEquals(listOf(Offset(5f, 5f)), eraserPositionsBetween(Offset(5f, 5f), Offset(5f, 5f), spacing = 10f))
    }
}

