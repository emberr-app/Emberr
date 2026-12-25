// Runs small tools of the system and reads what they answer.
package com.emberr.core.desktop

import java.io.IOException
import java.util.concurrent.TimeUnit

private const val SECONDS_TO_WAIT_FOR_A_COMMAND = 5L

/** Returns what the command printed, or null when it is missing, fails or takes too long. */
fun runSystemCommand(vararg command: String): String? {
    try {
        val builder = ProcessBuilder(*command).redirectError(ProcessBuilder.Redirect.DISCARD)
        builder.environment().keys.removeAll(BundledRuntimeVariablesThatBreakOtherApps.toSet())
        val process = builder.start()

        if (!process.waitFor(SECONDS_TO_WAIT_FOR_A_COMMAND, TimeUnit.SECONDS)) {
            process.destroyForcibly()
            return null
        }
        val output = process.inputStream.bufferedReader().readText().trim()
        return if (process.exitValue() == 0) output else null
    } catch (_: IOException) {
        return null
    }
}
