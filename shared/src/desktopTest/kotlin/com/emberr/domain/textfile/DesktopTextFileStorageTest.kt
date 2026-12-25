// Checks that saving a file on disk keeps links in place and leaves nothing extra behind.
package com.emberr.domain.textfile

import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Tests saving in a temporary folder. */
class DesktopTextFileStorageTest {

    private val folder = Files.createTempDirectory("emberr-text-file")

    /** Deletes the test's files. */
    @AfterTest
    fun deleteFolder() {
        folder.toFile().deleteRecursively()
    }

    /** Saving through a link changes the file it points to. */
    @Test
    fun savingThroughALinkKeepsTheLink() {
        val file = Files.writeString(folder.resolve("real.md"), "old")
        val link = folder.resolve("link.md")
        val computerAllowsLinks = runCatching { Files.createSymbolicLink(link, file) }.isSuccess
        if (!computerAllowsLinks) return

        DesktopTextFileStorage(link).write("new".encodeToByteArray())

        assertTrue(Files.isSymbolicLink(link))
        assertEquals("new", Files.readString(file))
        assertEquals(setOf("real.md", "link.md"), folder.toFile().list().orEmpty().toSet())
    }
}
