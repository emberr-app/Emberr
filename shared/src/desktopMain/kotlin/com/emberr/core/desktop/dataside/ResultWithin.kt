// Waits for work with a time limit that also holds when the work ignores being stopped.
package com.emberr.core.desktop.dataside

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration

/** Returns what the work returns, or null when it fails or takes too long; late work goes on, so a save is never cut off. */
suspend fun <T : Any> resultWithin(limit: Duration, dispatcher: CoroutineDispatcher, work: suspend () -> T): T? {
    val runningWork = CoroutineScope(SupervisorJob() + dispatcher).async { work() }
    return try {
        withTimeoutOrNull(limit) { runningWork.await() }
    } catch (cause: Exception) {
        currentCoroutineContext().ensureActive()
        cause.printStackTrace()
        null
    }
}
