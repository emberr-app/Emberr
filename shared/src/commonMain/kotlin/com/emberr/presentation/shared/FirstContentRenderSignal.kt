package com.emberr.presentation.shared

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

object FirstContentRenderSignal {

    private val firstContentRendered = CompletableDeferred<Unit>()

    val longestWaitForFirstContent = 3.seconds

    fun reportContentRendered() {
        firstContentRendered.complete(Unit)
    }

    suspend fun awaitFirstContentOrTimeout(longestWait: Duration = longestWaitForFirstContent) {
        withTimeoutOrNull(longestWait) { firstContentRendered.await() }
    }
}
