// Checks that an open file is saved without losing changes made here or in another app.
package com.emberr.domain.textfile

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** Tests saving and reloading with a file kept in memory. */
@OptIn(ExperimentalCoroutinesApi::class)
class TextFileSessionTest {

    private val storage = FakeTextFileStorage("start")

    /** Edits reach the file by themselves, and opening alone never writes. */
    @Test
    fun editsAreSavedWithoutAsking() = runTest {
        val session = openSession()
        advanceUntilIdle()
        assertEquals(0, storage.writeCount)

        session.onTextChange("start and more", editedLoadNumber = 1)
        advanceUntilIdle()

        assertEquals("start and more", storage.text)
    }

    /** Another app's version stays in the file until the user picks theirs. */
    @Test
    fun outsideChangesAreNotOverwrittenUntilTheUserDecides() = runTest {
        val session = openSession()
        session.onTextChange("mine", editedLoadNumber = 1)
        storage.text = "theirs"

        assertFalse(session.save())
        assertEquals("theirs", storage.text)
        assertEquals(TextFileProblem.CHANGED_ELSEWHERE, session.problem.value)

        session.keepMine()
        assertEquals("mine", storage.text)
        assertTrue(session.save())
    }

    /** An edit typed just before the file was read again can't undo the other app's change. */
    @Test
    fun editsToAnOlderLoadAreIgnored() = runTest {
        val session = openSession()
        storage.text = "theirs"
        session.checkForOutsideChanges()

        session.onTextChange("start!", editedLoadNumber = 1)
        advanceUntilIdle()

        assertEquals("theirs", storage.text)
        assertEquals("theirs", assertIs<TextFileState.Open>(session.state.value).loadedText)
    }

    /** Text typed while another app's change is being read is kept until the user decides. */
    @Test
    fun textTypedDuringAReloadIsKept() = runTest {
        val session = openSession()
        storage.text = "theirs"
        storage.onLoad = { session.onTextChange("mine", editedLoadNumber = 1) }

        session.checkForOutsideChanges()
        assertEquals(TextFileProblem.CHANGED_ELSEWHERE, session.problem.value)

        session.keepMine()
        assertEquals("mine", storage.text)
    }

    /** Text that couldn't be saved is kept and saved on the next try. */
    @Test
    fun aFailedSaveCanBeTriedAgain() = runTest {
        val session = openSession()
        storage.failsToWrite = true
        session.onTextChange("mine", editedLoadNumber = 1)
        advanceUntilIdle()
        assertEquals(TextFileProblem.SAVE_FAILED, session.problem.value)

        storage.failsToWrite = false
        assertTrue(session.save())
        assertEquals("mine", storage.text)
    }

    /** An exported copy of a Windows file keeps its line endings, or every line would look different in other apps. */
    @Test
    fun copiesKeepTheLineEndings() = runTest {
        storage.text = "one\r\ntwo\r\n"
        val session = openSession()

        assertEquals("one\r\nnew\r\n", session.bytesOfCopyWith("one\nnew\n").decodeToString())
    }

    /** Opens the fake file on the test's own clock. */
    private suspend fun TestScope.openSession(): TextFileSession {
        val session = TextFileSession(storage, this, StandardTestDispatcher(testScheduler))
        session.open()
        return session
    }
}

/** Keeps a file's text in memory. */
private class FakeTextFileStorage(var text: String) : TextFileStorage {

    var writeCount = 0
    var failsToWrite = false
    var onLoad: () -> Unit = {}

    override val fileName = "note.md"

    /** Always allows changes. */
    override fun isWritable() = true

    /** Counts the text's bytes; only loading the file asks for this, so it also runs onLoad. */
    override fun sizeInBytes(): Long {
        onLoad()
        return text.encodeToByteArray().size.toLong()
    }

    /** Returns the text's bytes. */
    override fun read(): ByteArray = text.encodeToByteArray()

    /** Replaces the text, or fails when asked to. */
    override fun write(bytes: ByteArray) {
        if (failsToWrite) throw IOException("The disk is full")
        writeCount++
        text = bytes.decodeToString()
    }
}
