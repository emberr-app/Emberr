// Keeps the preview of every section, so only the text that changed is read again.
package com.emberr.presentation.markdownfile.sections

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import com.emberr.presentation.markdownfile.editing.MarkdownEditRules
import com.emberr.presentation.markdownfile.links.LinkDefinitions
import com.emberr.presentation.markdownfile.pictures.PictureFiles
import com.emberr.presentation.markdownfile.preview.MarkdownPreview
import com.emberr.presentation.markdownfile.preview.boxSidePadding
import com.emberr.presentation.markdownfile.preview.markdownPreviewOf
import com.emberr.presentation.markdownfile.preview.plainTextPreviewOf
import com.emberr.presentation.markdownfile.preview.rememberListMarkerWidths
import com.emberr.presentation.markdownfile.preview.rememberMarkdownPreviewColors
import com.emberr.presentation.markdownfile.preview.rememberTableMeasurer
import com.emberr.presentation.markdownfile.preview.tableCellPreviewOf

/** Everything that decides what a preview looks like. */
data class PreviewSource(
    val text: String,
    val isStartOfFile: Boolean,
    val isBox: Boolean,
    val linkDefinitions: LinkDefinitions
)

/** Creates previews and remembers the ones that are still needed. */
class SectionPreviews(
    val isMarkdown: Boolean,
    private val currentLinkDefinitions: State<LinkDefinitions>,
    private val createCellPreview: (cellText: String, linkDefinitions: LinkDefinitions) -> MarkdownPreview,
    private val createPreview: (PreviewSource) -> MarkdownPreview
) {
    /** A preview with what it was made from. */
    private class KnownPreview(val source: PreviewSource, val preview: MarkdownPreview)

    private val previewBySectionId = mutableMapOf<String, KnownPreview>()
    private var latestWindowPreview: KnownPreview? = null

    /** Returns the preview of a section, with positions that count from the section's start. */
    fun previewOf(section: FileSection): MarkdownPreview =
        previewOf(section.id, section.text, isStartOfFile = section.start == 0, isBox = section.isBox)

    /** Returns the preview of a section that is known by its parts. */
    fun previewOf(sectionId: String, text: String, isStartOfFile: Boolean, isBox: Boolean): MarkdownPreview {
        val knownPreview = upToDatePreview(
            knownPreview = previewBySectionId[sectionId],
            source = PreviewSource(text, isStartOfFile, isBox, currentLinkDefinitions.value)
        )
        previewBySectionId[sectionId] = knownPreview
        return knownPreview.preview
    }

    /** Returns the preview of the text in an edit window. */
    fun previewOfWindow(text: String, isStartOfFile: Boolean): MarkdownPreview {
        val knownPreview = upToDatePreview(
            knownPreview = latestWindowPreview,
            source = PreviewSource(text, isStartOfFile, isBox = false, currentLinkDefinitions.value)
        )
        latestWindowPreview = knownPreview
        return knownPreview.preview
    }

    /** Returns the preview of one table cell's text. */
    fun previewOfCell(cellText: String): MarkdownPreview = createCellPreview(cellText, currentLinkDefinitions.value)

    /** Returns the rules for edits inside a window. */
    fun editRulesFor(window: EditWindow): MarkdownEditRules =
        MarkdownEditRules(holdsBlocks = isMarkdown) { text -> previewOfWindow(text, window.isStartOfFile) }

    /** Drops the previews of sections that are gone. */
    fun keepOnly(sections: List<FileSection>) {
        previewBySectionId.keys.retainAll(sections.mapTo(HashSet()) { section -> section.id })
    }

    /** Returns the known preview when it still fits, or else a new one. */
    private fun upToDatePreview(knownPreview: KnownPreview?, source: PreviewSource): KnownPreview {
        if (knownPreview != null && knownPreview.source == source) return knownPreview
        return KnownPreview(source, createPreview(source))
    }
}

/** Remembers the previews for the current theme, text size, page width and pictures. */
@Composable
fun rememberSectionPreviews(
    isMarkdown: Boolean,
    pictureFiles: PictureFiles,
    linkDefinitions: State<LinkDefinitions>,
    pageWidthPx: Int
): SectionPreviews {
    val previewColors = rememberMarkdownPreviewColors()
    val listMarkerWidths = rememberListMarkerWidths()
    val tableMeasurer = rememberTableMeasurer(previewColors)
    val density = LocalDensity.current
    val boxTextWidthPx = pageWidthPx - with(density) { boxSidePadding.roundToPx() * 2 }
    val shownPictures = pictureFiles.fittedTo(pageWidth = with(density) { pageWidthPx.toSp().value })
    val shownPicturesInBoxes = pictureFiles.fittedTo(pageWidth = with(density) { boxTextWidthPx.toSp().value })
    return remember(
        previewColors,
        listMarkerWidths,
        tableMeasurer,
        isMarkdown,
        shownPictures,
        shownPicturesInBoxes,
        linkDefinitions,
        pageWidthPx
    ) {
        SectionPreviews(
            isMarkdown = isMarkdown,
            currentLinkDefinitions = linkDefinitions,
            createCellPreview = { cellText, definitions -> tableCellPreviewOf(cellText, previewColors, definitions) }
        ) { source ->
            if (isMarkdown) {
                val fittingPictures = if (source.isBox) shownPicturesInBoxes else shownPictures
                val tableWidthPx = if (source.isBox) boxTextWidthPx else pageWidthPx
                markdownPreviewOf(
                    source = source.text,
                    colors = previewColors,
                    listMarkerWidthOf = listMarkerWidths::widthOf,
                    pictureAt = fittingPictures::pictureAt,
                    isStartOfFile = source.isStartOfFile,
                    linkDefinitions = source.linkDefinitions
                ) { rows -> tableMeasurer.layoutOf(rows, tableWidthPx, source.linkDefinitions) }
            } else {
                plainTextPreviewOf(source.text)
            }
        }
    }
}
