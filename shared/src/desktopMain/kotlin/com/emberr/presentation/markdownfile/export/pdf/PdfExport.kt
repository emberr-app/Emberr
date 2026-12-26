// Turns the text of an open file into a PDF: Markdown looks like its preview, and other text stays as it is written.
package com.emberr.presentation.markdownfile.export.pdf

import androidx.compose.ui.text.AnnotatedString
import com.emberr.presentation.markdownfile.export.pdf.fonts.PdfFonts
import com.emberr.presentation.markdownfile.export.pdf.markdown.MarkdownPdfWriter
import com.emberr.presentation.markdownfile.export.pdf.markdown.paperColors
import com.emberr.presentation.markdownfile.export.pdf.markdown.paperTextStyle
import com.emberr.presentation.markdownfile.export.pdf.markdown.withoutTabs
import com.emberr.presentation.markdownfile.export.pdf.page.PdfLinks
import com.emberr.presentation.markdownfile.export.pdf.page.PdfPages
import com.emberr.presentation.markdownfile.export.pdf.page.PdfRow
import com.emberr.presentation.markdownfile.export.pdf.page.PdfRowList
import com.emberr.presentation.markdownfile.export.pdf.pictures.PdfIcons
import com.emberr.presentation.markdownfile.export.pdf.pictures.PdfPictures
import com.emberr.presentation.markdownfile.export.pdf.text.PdfTextLayout
import com.emberr.presentation.markdownfile.links.LinkTargets
import com.emberr.presentation.markdownfile.links.footnotePositionFor
import com.emberr.presentation.markdownfile.links.headingPositionFor
import com.emberr.presentation.markdownfile.links.isFootnoteAddress
import com.emberr.presentation.markdownfile.links.isHeadingAddress
import com.emberr.presentation.markdownfile.links.linkTargetsIn
import com.emberr.presentation.markdownfile.preview.tableCellPreviewOf
import com.emberr.presentation.markdownfile.sections.fileSectionsOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.apache.pdfbox.pdmodel.PDDocument
import java.io.ByteArrayOutputStream
import java.io.File

/** Returns a finished PDF; the file's name becomes its title, and its folder is where pictures are looked up. */
internal suspend fun pdfOf(text: String, isMarkdown: Boolean, textFile: File): ByteArray = withContext(Dispatchers.Default) {
    PDDocument().use { document ->
        val fonts = PdfFonts.load(document)
        val linkTargets = if (isMarkdown) linkTargetsIn(fileSectionsOf(text, isMarkdown = true).all) else LinkTargets()
        val rows = if (isMarkdown) markdownRowsOf(text, textFile, document, fonts, linkTargets) else plainRowsOf(text, fonts)
        val links = PdfLinks { address -> linkedLineStartFor(address, text, linkTargets) }
        PdfPages(document, links).write(rows)
        fonts.finish()
        document.documentInformation.title = textFile.nameWithoutExtension
        val output = ByteArrayOutputStream()
        document.save(output)
        output.toByteArray()
    }
}

/** Returns the rows of a Markdown file. */
private suspend fun markdownRowsOf(
    markdown: String,
    textFile: File,
    document: PDDocument,
    fonts: PdfFonts,
    linkTargets: LinkTargets
): List<PdfRow> {
    val textLayout = PdfTextLayout(fonts)
    val rowList = PdfRowList(textLayout)
    val pictures = PdfPictures(document, textFile.absoluteFile.parentFile)
    MarkdownPdfWriter(markdown, rowList, textLayout, linkTargets, pictures, PdfIcons.load(fonts.outlines)).write()
    return rowList.rows
}

/** Returns the rows of a file whose text has no formatting. */
private fun plainRowsOf(text: String, fonts: PdfFonts): List<PdfRow> {
    val rowList = PdfRowList(PdfTextLayout(fonts))
    for (line in withoutTabs(text).lineSequence()) rowList.addText(AnnotatedString(line), paperTextStyle)
    return rowList.rows
}

/** Finds where the line of a linked heading or footnote starts in the file. */
private fun linkedLineStartFor(address: String, text: String, linkTargets: LinkTargets): Int? = when {
    isFootnoteAddress(address) -> footnotePositionFor(address, text)
    isHeadingAddress(address) -> headingPositionFor(address, text) { headingText ->
        tableCellPreviewOf(headingText, paperColors, linkTargets).shownText.text
    }
    else -> null
}
