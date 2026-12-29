// Spaces out requests to free web services that allow only a few per second.
package com.emberr.domain.util.network

import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.time.Duration
import kotlin.time.TimeMark
import kotlin.time.TimeSource

/** Keeps at least the given time between the starts of two requests. */
class RequestSpacing(
    private val shortestTimeBetweenRequests: Duration,
    private val timeSource: TimeSource = TimeSource.Monotonic
) {
    private val turnMutex = Mutex()
    private var lastRequestMark: TimeMark? = null

    /** Waits until the next request may start; a request cancelled while waiting uses up no turn. */
    suspend fun waitForTurn() = turnMutex.withLock {
        val sinceLastRequest = lastRequestMark?.elapsedNow() ?: Duration.INFINITE
        if (sinceLastRequest < shortestTimeBetweenRequests) delay(shortestTimeBetweenRequests - sinceLastRequest)
        lastRequestMark = timeSource.markNow()
    }
}
