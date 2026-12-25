// Holds what the Markdown editor remembers: the text with its preview, and the state of the page around it.
package com.emberr.presentation.markdownfile

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.input.TextFieldValue
import com.emberr.presentation.markdownfile.editing.MarkdownEditRules
import com.emberr.presentation.markdownfile.editing.TextEditHistory
import com.emberr.presentation.markdownfile.pictures.OpenedPicture
import com.emberr.presentation.markdownfile.pictures.PictureFiles
import com.emberr.presentation.markdownfile.preview.MarkdownPreview
import com.emberr.presentation.markdownfile.preview.MarkdownPreviewColors
import com.emberr.presentation.markdownfile.preview.markdownPreviewOf
import com.emberr.presentation.markdownfile.preview.plainTextPreviewOf
import com.emberr.presentation.markdownfile.preview.rememberListMarkerWidths
import com.emberr.presentation.markdownfile.preview.rememberMarkdownPreviewColors
import com.emberr.presentation.markdownfile.preview.tableCellPreviewOf
import com.emberr.presentation.markdownfile.slash.WaitingFormat

/** What one editor remembers while its window is open. */
@Stable
class MarkdownEditorState(firstValue: TextFieldValue) {
    val history = TextEditHistory(firstValue)
    val textFieldFocus = FocusRequester()
    val textLayout = mutableStateOf<TextLayoutResult?>(null)
    var textFieldCoordinates by mutableStateOf<LayoutCoordinates?>(null)
    var pageWidthPx by mutableIntStateOf(0)

    /** The selection of the last change, which can be a moment ahead of the one on screen. */
    var newestSelection by mutableStateOf(firstValue.selection)

    /** The format that the next typed words get, or null when none waits. */
    var waitingFormat by mutableStateOf<WaitingFormat?>(null)

    /** The picture shown over the whole page, or null when none is. */
    var openedPicture by mutableStateOf<OpenedPicture?>(null)
}

/** The text on screen with its preview, and what is needed to edit it. */
data class EditorText(
    val value: TextFieldValue,
    val preview: MarkdownPreview,
    val editRules: MarkdownEditRules,
    val isMarkdown: Boolean,
    val isReadOnly: Boolean,
    private val latestPreview: LatestPreview,
    private val previewColors: MarkdownPreviewColors
) {
    /** Whether formatting, pictures and new lines can be added, which plain text and read-only files don't allow. */
    val canAddMarkdown: Boolean get() = isMarkdown && !isReadOnly

    /** Returns the preview that the whole file would have with this text. */
    fun previewOf(text: String): MarkdownPreview = latestPreview.previewOf(text)

    /** Returns the preview of one table cell's text. */
    fun cellPreviewOf(cellText: String): MarkdownPreview = tableCellPreviewOf(cellText, previewColors)
}

/** Prepares the text for the screen, reading its preview again only when something it shows is different. */
@Composable
fun rememberEditorText(
    value: TextFieldValue,
    isMarkdown: Boolean,
    isReadOnly: Boolean,
    pictureFiles: PictureFiles,
    pageWidthPx: Int
): EditorText {
    val previewColors = rememberMarkdownPreviewColors()
    val listMarkerWidths = rememberListMarkerWidths()
    val shownPictures = pictureFiles.fittedTo(pageWidth = with(LocalDensity.current) { pageWidthPx.toSp().value })
    val latestPreview = remember(previewColors, listMarkerWidths, isMarkdown, shownPictures) {
        LatestPreview { text ->
            if (isMarkdown) {
                markdownPreviewOf(text, previewColors, listMarkerWidths::widthOf, shownPictures::pictureAt)
            } else {
                plainTextPreviewOf(text)
            }
        }
    }
    val editRules = remember(latestPreview) { MarkdownEditRules(holdsBlocks = isMarkdown, previewOf = latestPreview::previewOf) }
    val preview = latestPreview.previewOf(value.text)
    return EditorText(value, preview, editRules, isMarkdown, isReadOnly, latestPreview, previewColors)
}

/** Keeps the preview of the last text, because the screen and the edit rules both need it. */
class LatestPreview(private val createPreview: (String) -> MarkdownPreview) {
    private var latestText: String? = null
    private var latestPreview: MarkdownPreview? = null

    /** Returns the preview of the text, building it only when the text is a different one. */
    fun previewOf(text: String): MarkdownPreview {
        val rememberedPreview = latestPreview
        if (rememberedPreview != null && latestText == text) return rememberedPreview
        val newPreview = createPreview(text)
        latestText = text
        latestPreview = newPreview
        return newPreview
    }
}
