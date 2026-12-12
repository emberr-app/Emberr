package com.emberr.presentation.shared

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.seconds

object LaunchAnimationSignal {

    private val launchAnimationFinished = CompletableDeferred<Unit>()

    private val longestWaitForLaunchAnimation = 5.seconds

    fun reportLaunchAnimationFinished() {
        launchAnimationFinished.complete(Unit)
    }

    suspend fun awaitLaunchAnimationFinishedOrTimeout() {
        withTimeoutOrNull(longestWaitForLaunchAnimation) { launchAnimationFinished.await() }
    }
}
