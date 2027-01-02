// The scope for work that outlives a screen, with its endless work kept apart so the rest can be waited for.
package com.emberr.core.coroutines

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.job
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.plus
import kotlin.coroutines.AbstractCoroutineContextElement
import kotlin.coroutines.CoroutineContext

/** Carries the job that work without an end runs under. */
private class EndlessWork(val job: Job) : AbstractCoroutineContextElement(EndlessWork) {
    companion object Key : CoroutineContext.Key<EndlessWork>
}

/** Creates the scope for saves and other work that must finish even when its screen closes. */
fun createAppScope(): CoroutineScope {
    val appJob = SupervisorJob()
    return CoroutineScope(appJob + Dispatchers.Default + EndlessWork(SupervisorJob(parent = appJob)))
}

/** The part of the app scope for work that never ends by itself, such as watching the database. */
fun CoroutineScope.forEndlessWork(): CoroutineScope {
    val endlessWork = coroutineContext[EndlessWork] ?: return this
    return this + endlessWork.job
}

/** Waits until everything with an end is done, including work started while waiting. */
suspend fun CoroutineScope.awaitWorkWithAnEnd() {
    val endlessJob = coroutineContext[EndlessWork]?.job
    while (true) {
        val unfinishedJobs = coroutineContext.job.children
            .filter { job -> job !== endlessJob && !job.isCompleted }
            .toList()
        if (unfinishedJobs.isEmpty()) return
        unfinishedJobs.joinAll()
    }
}

/** Stops the work that never ends by itself and waits until it has stopped. */
suspend fun CoroutineScope.stopEndlessWork() {
    coroutineContext[EndlessWork]?.job?.cancelAndJoin()
}
