// Runs the system's commands that open links and files in other apps.
package com.emberr.domain.util.system

import com.emberr.core.desktop.BundledRuntimeVariablesThatBreakOtherApps
import java.util.concurrent.TimeUnit

private const val SECONDS_TO_WAIT_FOR_A_LAUNCHER = 6L

/** Runs one command and tells whether it worked; one that keeps running counts as working. */
internal fun runLauncher(command: List<String>): Boolean = try {
    val builder = ProcessBuilder(command)
        .redirectOutput(ProcessBuilder.Redirect.DISCARD)
        .redirectError(ProcessBuilder.Redirect.DISCARD)

    builder.environment().keys.removeAll(BundledRuntimeVariablesThatBreakOtherApps.toSet())

    val process = builder.start()
    val finishedInTime = process.waitFor(SECONDS_TO_WAIT_FOR_A_LAUNCHER, TimeUnit.SECONDS)
    if (finishedInTime) process.exitValue() == 0 else true
} catch (_: Exception) {
    false
}
