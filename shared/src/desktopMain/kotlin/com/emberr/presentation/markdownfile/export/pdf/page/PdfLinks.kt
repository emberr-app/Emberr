// Makes the links of a PDF open websites, emails, and headings and footnotes in the same PDF.
package com.emberr.presentation.markdownfile.export.pdf.page

import com.emberr.domain.importer.markdown.webAddressOf
import org.apache.pdfbox.pdmodel.interactive.action.PDActionURI
import org.apache.pdfbox.pdmodel.interactive.annotation.PDAnnotationLink
import org.apache.pdfbox.pdmodel.interactive.annotation.PDBorderStyleDictionary
import org.apache.pdfbox.pdmodel.interactive.documentnavigation.destination.PDPageXYZDestination
import java.net.URLEncoder

private const val EMAIL_ADDRESS_START = "mailto:"
private val charactersOutsideAscii = Regex("[^\\x00-\\x7F]+")

/** The links of one PDF; lineStartFor finds the line of the file that a link to a heading or footnote leads to. */
internal class PdfLinks(private val lineStartFor: (address: String) -> Int?) {

    /** A place on a page that links can go to. */
    private class PagePlace(val page: PdfPage, val top: Float)

    private val placeByLineStart = mutableMapOf<Int, PagePlace>()
    private val placeByAddress = mutableMapOf<String, PagePlace?>()

    /** Remembers where a line of the file is, so links can go there. */
    fun rememberPlace(lineStart: Int, page: PdfPage, top: Float) {
        placeByLineStart[lineStart] = PagePlace(page, top)
    }

    /** Makes the links of a page open; links to other files are left out, because the PDF can be opened somewhere else. */
    fun addTo(page: PdfPage) {
        for (link in page.links) {
            val annotation = PDAnnotationLink()
            annotation.rectangle = link.area
            annotation.borderStyle = PDBorderStyleDictionary().apply { width = 0f }
            val outsideAddress = outsideAddressOf(link.address)
            val place = if (outsideAddress == null) placeInFileFor(link.address) else null
            when {
                outsideAddress != null -> annotation.action = PDActionURI().apply { uri = outsideAddress }
                place != null -> annotation.destination = destinationOf(place)
                else -> continue
            }
            page.page.annotations.add(annotation)
        }
    }

    /** Returns where a heading or footnote is; each address is only looked up once, because that reads the whole file. */
    private fun placeInFileFor(address: String): PagePlace? {
        if (address !in placeByAddress) placeByAddress[address] = lineStartFor(address)?.let { lineStart -> placeByLineStart[lineStart] }
        return placeByAddress[address]
    }

    /** Returns the website or email address of a link in the plain letters PDF needs, or null for any other link. */
    private fun outsideAddressOf(address: String): String? {
        val isEmail = address.startsWith(EMAIL_ADDRESS_START, ignoreCase = true)
        val outsideAddress = if (isEmail) address else webAddressOf(address)
        return outsideAddress?.replace(charactersOutsideAscii) { match -> URLEncoder.encode(match.value, Charsets.UTF_8) }
    }

    /** Returns the PDF's way to say where a place is. */
    private fun destinationOf(place: PagePlace): PDPageXYZDestination {
        val destination = PDPageXYZDestination()
        destination.page = place.page.page
        destination.left = 0
        destination.top = place.page.fromBottom(place.top).toInt()
        return destination
    }
}
