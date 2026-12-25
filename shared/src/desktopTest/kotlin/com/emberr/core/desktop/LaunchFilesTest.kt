// Checks that files opened with Emberr are found among the arguments it starts with.
package com.emberr.core.desktop

import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals

/** Tests which of the start arguments count as files. */
class LaunchFilesTest {

    /** File managers send either a path or a "file:" address, where a space is written as "%20". */
    @Test
    fun pathsAndFileAddressesLeadToTheSameFile() {
        val file = Path.of("my notes.md").toAbsolutePath()
        val arguments = arrayOf(file.toString(), file.toUri().toString(), "my notes.md", "--option", "")

        assertEquals(listOf(file, file, file), filesToOpenFrom(arguments))
    }
}
