package com.emberr.domain.canvas.freehand

import kotlin.math.abs
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.test.fail

class FreehandStrokeTest {

    private val tolerance = 1e-6

    private fun inputPointsOf(text: String): List<FreehandInputPoint> =
        text.split(' ').filter { it.isNotEmpty() }.map { point ->
            val values = point.split(',').map { it.toDouble() }
            FreehandInputPoint(values[0], values[1], values.getOrNull(2))
        }

    private fun outlineOf(text: String): List<FreehandPoint> =
        text.split(' ').filter { it.isNotEmpty() }.map { point ->
            val values = point.split(',').map { it.toDouble() }
            FreehandPoint(values[0], values[1])
        }

    private fun assertClose(expected: Double, actual: Double, description: String) {
        if (!(abs(expected - actual) <= tolerance)) fail("$description: expected $expected but was $actual")
    }

    private fun assertOutlinesMatch(expected: List<FreehandPoint>, actual: List<FreehandPoint>, name: String) {
        assertEquals(expected.size, actual.size, "$name: number of outline points")
        expected.zip(actual).forEachIndexed { index, (expectedPoint, actualPoint) ->
            assertClose(expectedPoint.x, actualPoint.x, "$name: x of point $index")
            assertClose(expectedPoint.y, actualPoint.y, "$name: y of point $index")
        }
    }

    private fun List<FreehandPoint>.hasNoInvalidNumbers() = all { it.x.isFinite() && it.y.isFinite() }

    @Test
    fun everyUpstreamStrokeMatchesTheUpstreamOutline() {
        FreehandStrokeFixtures.inputs.forEach { (name, inputText) ->
            val expected = outlineOf(FreehandStrokeFixtures.outlinesWithDefaultOptions.getValue(name))
            assertOutlinesMatch(expected, freehandStroke(inputPointsOf(inputText)), name)
        }
    }

    @Test
    fun randomOptionsNeverProduceInvalidNumbers() {
        val random = Random(seed = 20260926)
        FreehandStrokeFixtures.inputs.forEach { (name, inputText) ->
            val inputPoints = inputPointsOf(inputText)
            repeat(500) {
                val options = FreehandStrokeOptions(
                    size = random.nextDouble() * 100,
                    thinning = random.nextDouble(),
                    smoothing = random.nextDouble(),
                    streamline = random.nextDouble(),
                    simulatesPressure = random.nextBoolean(),
                    isComplete = random.nextBoolean(),
                    start = FreehandStrokeEnd(hasCap = random.nextBoolean(), taper = FreehandTaper.Distance(random.nextDouble() * 100)),
                    end = FreehandStrokeEnd(hasCap = random.nextBoolean(), taper = FreehandTaper.Distance(random.nextDouble() * 100))
                )
                assertTrue(freehandStroke(inputPoints, options).hasNoInvalidNumbers(), "$name with $options")
            }
        }
    }
}
