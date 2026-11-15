package com.emberr.domain.selfhost.sync

import com.emberr.domain.selfhost.translation.NotePayloadSyncException
import com.emberr.domain.selfhost.webdav.WebDavDecryptionException
import com.emberr.domain.selfhost.webdav.WebDavException
import kotlinx.coroutines.test.runTest
import kotlin.coroutines.cancellation.CancellationException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class ReconcileOrSkipBrokenNoteTest {

    @Test
    fun aNoteWithBrokenContentIsSkipped() = runTest {
        val outcome = reconcileOrSkipBrokenNote("recipe") {
            throw NotePayloadSyncException("Failed to decode note payload JSON", IllegalStateException("bad json"))
        }

        assertEquals(ReconcileOutcome.BROKEN_NOTE, outcome)
    }

    @Test
    fun aNoteThatCannotBeDecryptedIsSkipped() = runTest {
        val outcome = reconcileOrSkipBrokenNote("recipe") {
            throw WebDavDecryptionException("Could not decrypt notes/recipe.json", IllegalStateException("tag mismatch"))
        }

        assertEquals(ReconcileOutcome.BROKEN_NOTE, outcome)
    }

    @Test
    fun aServerErrorStillStopsTheSync() = runTest {
        assertFailsWith<WebDavException> {
            reconcileOrSkipBrokenNote("travel") {
                throw WebDavException("GET failed for notes/travel.json with status 503", statusCode = 503)
            }
        }
    }

    @Test
    fun aCancelledSyncIsNotTreatedAsABrokenNote() = runTest {
        assertFailsWith<CancellationException> {
            reconcileOrSkipBrokenNote("travel") {
                throw CancellationException("sync was cancelled")
            }
        }
    }
}
