// Stops a scope in a way the caller can wait for.
package com.emberr.core.coroutines

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.job

/** Cancels everything in this scope, waits until it has stopped, and lets nothing start in it again. */
suspend fun CoroutineScope.stopAndWait() {
    coroutineContext.job.cancelAndJoin()
}
