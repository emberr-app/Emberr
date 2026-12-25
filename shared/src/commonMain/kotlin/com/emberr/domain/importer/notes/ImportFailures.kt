// Collects the names of the files, folders and attachments an import could not bring in.
package com.emberr.domain.importer.notes

import kotlinx.coroutines.CancellationException

/** The names that failed during one import, each listed once in the order they failed. */
internal class ImportFailures {

    private val failedNames = linkedSetOf<String>()

    val names: List<String> get() = failedNames.toList()

    /** Lists the name as failed. */
    fun add(name: String) {
        failedNames += name
    }

    /** Runs the action and lists the name when it throws, so the import goes on with the next item. */
    inline fun recordFailureOf(name: String, action: () -> Unit) {
        try {
            action()
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Exception) {
            add(name)
        }
    }
}
