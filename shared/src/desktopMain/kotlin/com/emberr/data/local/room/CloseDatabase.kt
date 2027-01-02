// Closes the app database on desktop without cutting off work that still uses it.
package com.emberr.data.local.room

import androidx.room.useReaderConnection
import androidx.room.useWriterConnection
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

// Room opens this many connections for reading.
private const val READER_CONNECTION_COUNT = 4

/** Waits for the running writes and reads, then closes the database; closing under a running query could crash the app. */
suspend fun AppDatabase.closeOnceIdle() = coroutineScope {
    useWriterConnection { }

    val isClosed = CompletableDeferred<Unit>()
    val heldReaders = List(READER_CONNECTION_COUNT) { holdReaderUntil(isClosed, this@closeOnceIdle) }
    try {
        heldReaders.awaitAll()
        close()
    } finally {
        isClosed.complete(Unit)
    }
}

/** Takes one reading connection and keeps others from using it; the result completes once it is taken. */
private fun CoroutineScope.holdReaderUntil(isClosed: CompletableDeferred<Unit>, database: AppDatabase): CompletableDeferred<Unit> {
    val isHeld = CompletableDeferred<Unit>()
    // Holds its own connection, because one coroutine only ever gets one.
    launch {
        try {
            database.useReaderConnection {
                isHeld.complete(Unit)
                isClosed.await()
            }
        } catch (cause: Exception) {
            isHeld.completeExceptionally(cause)
        }
    }
    return isHeld
}
