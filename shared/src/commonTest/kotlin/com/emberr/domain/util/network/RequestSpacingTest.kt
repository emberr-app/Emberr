// Checks that requests to free services are spaced out, since going too fast could get the app blocked.
package com.emberr.domain.util.network

import kotlinx.coroutines.delay
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.testTimeSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/** Uses the test's own clock, so nothing really waits. */
class RequestSpacingTest {

    /** The first request goes out at once, a quick second one waits, and a late third one does not. */
    @Test
    fun requestsStartAtLeastTheGivenTimeApart() = runTest {
        val spacing = RequestSpacing(shortestTimeBetweenRequests = 1.seconds, timeSource = testTimeSource)
        val startTimes = mutableListOf<Long>()

        spacing.waitForTurn()
        startTimes += currentTime
        delay(300.milliseconds)
        spacing.waitForTurn()
        startTimes += currentTime
        delay(5.seconds)
        spacing.waitForTurn()
        startTimes += currentTime

        assertEquals(listOf(0L, 1_000L, 6_000L), startTimes)
    }
}
