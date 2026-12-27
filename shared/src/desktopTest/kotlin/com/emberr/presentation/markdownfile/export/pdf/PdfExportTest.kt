// Checks that a PDF of a Markdown file has all of its words and working links.
package com.emberr.presentation.markdownfile.export.pdf

import kotlinx.coroutines.runBlocking
import org.apache.pdfbox.Loader
import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.pdmodel.interactive.annotation.PDAnnotationLink
import org.apache.pdfbox.pdmodel.interactive.documentnavigation.destination.PDPageDestination
import org.apache.pdfbox.text.PDFTextStripper
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

/** Tests the PDF of Markdown. */
class PdfExportTest {

    /** Text that wraps, continues on other pages or isn't English must not lose any words. */
    @Test
    fun everyWordIsInThePdf() {
        val longParagraph = (1..900).joinToString(" ") { number -> "word$number" }
        val longCell = (1..700).joinToString(" ") { number -> "cell$number" }
        val markdown = """
            # Привет **café**
            $longParagraph
            > [!tip] Title
            > - [x] done
            > ```
            > quoted code
            > ```
            > | Left | Right |
            > |---|---|
            > | up | down |

            | Head | $longCell |
            |---|---|
            | last |
            ```kotlin
            val a = 1
            ```
        """.trimIndent()
        val expectedWords = "Привет café $longParagraph Title done quoted code Left Right up down Head $longCell last Kotlin val a = 1"

        val writtenWords = openPdfOf(markdown) { document -> PDFTextStripper().getText(document) }

        val wordSplitter = Regex("""\s+""")
        assertEquals(expectedWords.split(wordSplitter).sorted(), writtenWords.trim().split(wordSplitter).sorted())
    }

    /** Links to websites, headings and footnotes open, and links to files on this computer are left out. */
    @Test
    fun onlyLinksThatWorkElsewhereOpen() {
        val markdown = "# Plan\n[site](https://a.b), [up](#plan), note[^1], [file](other.md)\n[^1]: Note"
        val linkCount = openPdfOf(markdown) { document -> document.getPage(0).annotations.count { it is PDAnnotationLink } }
        assertEquals(3, linkCount)
    }

    /** A link to a heading on another page goes to that page. */
    @Test
    fun headingLinkGoesToItsPage() {
        val markdown = "[Go](#goal)\n" + "Line\n".repeat(100) + "# Goal"
        openPdfOf(markdown) { document ->
            val link = document.getPage(0).annotations.single() as PDAnnotationLink
            val destination = link.destination as PDPageDestination
            assertEquals(document.numberOfPages - 1, destination.retrievePageNumber())
        }
    }

    /** Makes a PDF and reads something from it. */
    private fun <Result> openPdfOf(markdown: String, read: (PDDocument) -> Result): Result {
        val pdf = runBlocking { pdfOf(markdown, isMarkdown = true, textFile = File("plan.md")) }
        return Loader.loadPDF(pdf).use { document -> read(document) }
    }
}
