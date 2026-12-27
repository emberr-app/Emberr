// Checks that closing the tab of a text file never loses what was typed.
package com.emberr.presentation.markdownfile.page

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotSame
import kotlin.test.assertSame

/** Tests closing tabs of files in a temporary folder. */
class OpenTextFilesTest {

    private val folder = Files.createTempDirectory("emberr-open-text-files")
    private val file = Files.writeString(folder.resolve("note.md"), "start")
    private val path = file.toString()

    /** Deletes the test's files. */
    @AfterTest
    fun deleteFolder() {
        folder.toFile().deleteRecursively()
    }

    /** The last edit is saved even when the tab closes before the autosave. */
    @Test
    fun closingATabSavesTheLastEdit() = runTest {
        val openTextFiles = OpenTextFiles(backgroundScope)
        val openFile = openTextFiles.fileAt(path)
        openFile.readLatest()
        openFile.session.onTextChange("mine", editedLoadNumber = 1)

        openTextFiles.closeFilesWithoutTab(hasTab = { false })

        assertEquals("mine", Files.readString(file))
        assertNotSame(openFile, openTextFiles.fileAt(path))
    }

    /** When another app changed the file too, the tab is asked back and both versions are still there. */
    @Test
    fun aFileThatCannotBeSavedKeepsItsTextAndComesBack() = runTest {
        val openTextFiles = OpenTextFiles(backgroundScope)
        val openFile = openTextFiles.fileAt(path)
        openFile.readLatest()
        openFile.session.onTextChange("mine", editedLoadNumber = 1)
        Files.writeString(file, "theirs")

        openTextFiles.closeFilesWithoutTab(hasTab = { false })

        assertEquals(path, openTextFiles.requestedPaths.first())
        assertSame(openFile, openTextFiles.fileAt(path))
        assertEquals("theirs", Files.readString(file))
        openFile.session.keepMine()
        assertEquals("mine", Files.readString(file))
    }
}
