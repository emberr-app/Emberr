// Checks that saving an exported copy never replaces a file the user didn't choose.
package com.emberr.presentation.markdownfile.export

import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

/** Tests where a copy is saved. */
class FileCopySavingTest {

    private val folder = createTempDirectory("emberr-export").toFile()
    private val textFile = File(folder, "plan.md").apply { writeText("open file") }

    /** Removes the files of a test. */
    @AfterTest
    fun removeFiles() {
        folder.deleteRecursively()
    }

    /** The save window only asks about the name that was typed, so an existing file with the added extension must stay. */
    @Test
    fun addedExtensionKeepsExistingFile() {
        val existingFile = File(folder, "notes.txt").apply { writeText("old") }
        val savedFile = saveCopy(textFile, File(folder, "notes"), "txt", "new".encodeToByteArray())
        assertEquals("old", existingFile.readText())
        assertEquals("notes-1.txt", savedFile.name)
        assertEquals("new", savedFile.readText())
    }

    /** The open file saves itself, so choosing it must not write to it a second time. */
    @Test
    fun openFileIsNotWritten() {
        saveCopy(textFile, File(folder, "plan.md"), "md", "copy".encodeToByteArray())
        assertEquals("open file", textFile.readText())
    }
}
