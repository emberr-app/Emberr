// Checks that links to added files lead back to the file, and that links to programs don't open.
package com.emberr.presentation.markdownfile.documents

import com.emberr.presentation.markdownfile.editing.textWithLinks
import com.emberr.presentation.markdownfile.links.localFileFor
import com.emberr.presentation.markdownfile.links.openableAddressOf
import com.emberr.presentation.markdownfile.preview.markdownPreviewOf
import com.emberr.presentation.markdownfile.preview.tableCellPreviewOf
import com.emberr.presentation.markdownfile.preview.testPreviewColors
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Tests the links to files that aren't text. */
class DocumentLinksTest {

    /** Names with spaces, brackets and other special characters still make a working link. */
    @Test
    fun linkLeadsBackToTheAddedFile() {
        val folder = File("notes").absoluteFile
        val fileName = "Report [final] (2) 50% #1.pdf"
        val link = documentLinkOf(fileName, fileName)

        assertEquals("Report (final) (2) 50% #1.pdf", tableCellPreviewOf(link, testPreviewColors).shownText.text)
        val address = openableAddressOf(link.substringAfter("](").removeSuffix(")"))
        assertEquals(File(folder, fileName), localFileFor(checkNotNull(address), folder))
    }

    /** Links dropped on words, list items, other links and boxes leave those as they were. */
    @Test
    fun droppedLinksKeepTheTextAroundThem() {
        assertEquals("one [a](a.pdf) two", afterDrop("o|ne two"))
        assertEquals("one [a](a.pdf) two", afterDrop("one |two"))
        assertEquals("- [a](a.pdf) one", afterDrop("|- one"))
        assertEquals("[my plan](b.md) [a](a.pdf) x", afterDrop("[my| plan](b.md) x"))
        assertEquals("```\nx\n```\n\n[a](a.pdf) ", afterDrop("```\n|x\n```"))
        assertEquals("![](b.png)\n[a](a.pdf) ", afterDrop("|![](b.png)"))
    }

    /** Drops a file at the "|" and returns the text. */
    private fun afterDrop(textWithPosition: String): String {
        val position = textWithPosition.indexOf('|')
        val text = textWithPosition.removeRange(position, position + 1)
        return textWithLinks(text, position, listOf("[a](a.pdf)"), markdownPreviewOf(text, testPreviewColors)).text
    }

    /** A downloaded file can't start a program through a link. */
    @Test
    fun linksToProgramsDoNotOpen() {
        for (address in listOf("setup.exe", "run.sh", "report.pdf.bat", "app.desktop", "page.html", "macro.docm", "folder/")) {
            assertNull(openableAddressOf(address), address)
        }
    }
}
