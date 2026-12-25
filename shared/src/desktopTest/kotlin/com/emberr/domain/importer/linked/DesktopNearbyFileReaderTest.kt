// Checks which files on disk an uploaded note may bring along.
package com.emberr.domain.importer.linked

import kotlinx.coroutines.test.runTest
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Tests the desktop search with real files in a temporary folder. */
class DesktopNearbyFileReaderTest {

    private val testFolder = createTempDirectory("nearby_files").toFile().canonicalFile

    /** Deletes the files the test made. */
    @AfterTest
    fun deleteTestFolder() {
        testFolder.deleteRecursively()
    }

    /** Creates a file with its folders and returns it. */
    private fun createFile(path: String): File {
        val file = File(testFolder, path)
        file.parentFile.mkdirs()
        file.writeText(path)
        return file
    }

    /** Checks that links are found by path, from the vault's top, and by name anywhere in the vault. */
    @Test
    fun linksAreFoundInsideTheObsidianVault() = runTest {
        createFile("Vault/.obsidian/app.json")
        createFile("Vault/Work/images/chart.png")
        createFile("Vault/Files/report.pdf")
        createFile("Vault/Pictures/2024/cat.png")
        createFile("Vault/Lists/Packing.md")
        val note = createFile("Vault/Work/Plan.md")
        val finder = DesktopNearbyFileReader().finderAround(listOf(note.path))!!

        assertEquals("Work/images/chart.png", finder.attachmentFor("Work/Plan.md", "images/chart.png")?.relativePath)
        assertEquals("Files/report.pdf", finder.attachmentFor("Work/Plan.md", "Files/report.pdf")?.relativePath)
        assertEquals("Pictures/2024/cat.png", finder.attachmentFor("Work/Plan.md", "cat.png")?.relativePath)
        assertEquals("Lists/Packing.md", finder.noteFor("Work/Plan.md", "../Lists/Packing")?.relativePath)
        assertEquals("Lists/Packing.md", finder.noteFor("Work/Plan.md", "Packing")?.relativePath)
        assertNull(finder.attachmentFor("Work/Plan.md", "gone.png"))
    }

    /** Checks that a note can't pull in private files from outside its folder or from hidden folders. */
    @Test
    fun filesOutsideTheNotesFolderAndHiddenFilesAreRefused() = runTest {
        val privateFile = createFile("private/passport.png")
        createFile("private/Diary.md")
        createFile("Notes/.secret/key.png")
        val note = createFile("Notes/Trip.md")
        val finder = DesktopNearbyFileReader().finderAround(listOf(note.path))!!

        listOf("../private/passport.png", privateFile.path, ".secret/key.png", "key.png").forEach { link ->
            assertNull(finder.attachmentFor("Trip.md", link), link)
        }
        assertNull(finder.noteFor("Trip.md", "../private/Diary.md"))
    }
}
