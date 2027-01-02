// Runs exports beside the window and knows whether one is still busy.
package com.emberr.domain.util.export

import java.util.concurrent.atomic.AtomicInteger

/** Starts exports in their own threads and counts the ones that are not done. */
object DesktopExportThreads {

    private val runningExportCount = AtomicInteger(0)

    val isExporting: Boolean get() = runningExportCount.get() > 0

    /** Runs the export off the window's thread, because its file dialog waits for an answer. */
    fun start(export: () -> Unit) {
        runningExportCount.incrementAndGet()
        Thread {
            try {
                export()
            } finally {
                runningExportCount.decrementAndGet()
            }
        }.start()
    }
}
