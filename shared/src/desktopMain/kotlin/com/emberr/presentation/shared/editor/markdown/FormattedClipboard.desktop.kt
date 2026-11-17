package com.emberr.presentation.shared.editor.markdown

import com.emberr.domain.importer.html.PastedHtmlToMarkdown
import java.awt.Toolkit
import java.awt.datatransfer.Clipboard
import java.awt.datatransfer.ClipboardOwner
import java.awt.datatransfer.DataFlavor
import java.awt.datatransfer.Transferable
import java.awt.datatransfer.UnsupportedFlavorException

actual object FormattedClipboard {

    actual fun holdsText(): Boolean = runCatching {
        Toolkit.getDefaultToolkit().systemClipboard.isDataFlavorAvailable(DataFlavor.stringFlavor)
    }.getOrDefault(false)

    actual fun plainText(): String? = runCatching {
        Toolkit.getDefaultToolkit().systemClipboard.getData(DataFlavor.stringFlavor) as? String
    }.getOrNull()

    actual fun markdownOfFormattedText(): String? = runCatching {
        val clipboard = Toolkit.getDefaultToolkit().systemClipboard
        val htmlFlavor = listOf(DataFlavor.fragmentHtmlFlavor, DataFlavor.allHtmlFlavor)
            .firstOrNull { flavor -> clipboard.isDataFlavorAvailable(flavor) } ?: return@runCatching null
        val html = clipboard.getData(htmlFlavor) as? String ?: return@runCatching null
        PastedHtmlToMarkdown.markdownOf(html)
    }.getOrNull()

    actual fun copy(plainText: String, html: String): Boolean = runCatching {
        val formattedText = TextWithHtml(plainText, html)
        Toolkit.getDefaultToolkit().systemClipboard.setContents(formattedText, formattedText)
    }.isSuccess
}

private class TextWithHtml(private val plainText: String, private val html: String) : Transferable, ClipboardOwner {
    private val htmlFlavors = listOf(DataFlavor.allHtmlFlavor, DataFlavor.fragmentHtmlFlavor, DataFlavor.selectionHtmlFlavor)

    override fun getTransferDataFlavors(): Array<DataFlavor> = (listOf(DataFlavor.stringFlavor) + htmlFlavors).toTypedArray()

    override fun isDataFlavorSupported(flavor: DataFlavor): Boolean = flavor == DataFlavor.stringFlavor || flavor in htmlFlavors

    override fun getTransferData(flavor: DataFlavor): Any = when {
        flavor == DataFlavor.stringFlavor -> plainText
        flavor in htmlFlavors -> html
        else -> throw UnsupportedFlavorException(flavor)
    }

    override fun lostOwnership(clipboard: Clipboard, contents: Transferable) = Unit
}
