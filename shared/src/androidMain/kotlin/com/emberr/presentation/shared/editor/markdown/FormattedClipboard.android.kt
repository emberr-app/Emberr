package com.emberr.presentation.shared.editor.markdown

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.text.Html
import android.text.Spanned
import android.text.style.CharacterStyle
import android.text.style.ParagraphStyle
import com.emberr.domain.importer.html.PastedHtmlToMarkdown
import org.koin.mp.KoinPlatform

private const val CLIP_LABEL = "Emberr"

actual object FormattedClipboard {

    actual fun holdsText(): Boolean {
        val description = clipboardManager().primaryClipDescription ?: return false
        return description.hasMimeType(ClipDescription.MIMETYPE_TEXT_PLAIN) || description.hasMimeType(ClipDescription.MIMETYPE_TEXT_HTML)
    }

    actual fun plainText(): String? {
        val item = clipboardManager().primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0) ?: return null
        return item.coerceToText(context()).toString()
    }

    actual fun markdownOfFormattedText(): String? {
        val item = clipboardManager().primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0) ?: return null
        val html = item.htmlText ?: (item.text as? Spanned)?.takeIf { it.hasStyling() }?.let { styledText ->
            Html.toHtml(styledText, Html.TO_HTML_PARAGRAPH_LINES_INDIVIDUAL)
        } ?: return null
        return runCatching { PastedHtmlToMarkdown.markdownOf(html) }.getOrNull()
    }

    actual fun copy(plainText: String, html: String): Boolean = runCatching {
        clipboardManager().setPrimaryClip(ClipData.newHtmlText(CLIP_LABEL, plainText, html))
    }.isSuccess

    private fun Spanned.hasStyling(): Boolean =
        getSpans(0, length, CharacterStyle::class.java).isNotEmpty() || getSpans(0, length, ParagraphStyle::class.java).isNotEmpty()

    private fun context(): Context = KoinPlatform.getKoin().get()

    private fun clipboardManager(): ClipboardManager = context().getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
}
