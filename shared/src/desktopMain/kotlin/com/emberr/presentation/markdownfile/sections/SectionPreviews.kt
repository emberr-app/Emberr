// Keeps the preview of every section, so only the text that changed is read again.
package com.emberr.presentation.markdownfile.sections

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import com.emberr.presentation.markdownfile.editing.MarkdownEditRules
import com.emberr.presentation.markdownfile.links.LinkTargets
import com.emberr.presentation.markdownfile.pictures.PictureFiles
import com.emberr.presentation.markdownfile.preview.MarkdownPreview
import com.emberr.presentation.markdownfile.preview.boxSidePadding
import com.emberr.presentation.markdownfile.preview.markdownPreviewOf
import com.emberr.presentation.markdownfile.preview.plainTextPreviewOf
import com.emberr.presentation.markdownfile.preview.rememberListMarkerWidths
import com.emberr.presentation.markdownfile.preview.rememberMarkdownPreviewColors
import com.emberr.presentation.markdownfile.preview.rememberTableMeasurer
import com.emberr.presentation.markdownfile.preview.roomBesideQuotedTable
import com.emberr.presentation.markdownfile.preview.tableCellPreviewOf
import com.emberr.presentation.markdownfile.preview.writtenMarkdownPreviewOf

/** Everything that decides what a preview looks like. */
data class PreviewSource(
    val text: String,
    val isStartOfFile: Boolean,
    val isBox: Boolean,
    val linkTargets: LinkTargets
)

/** Creates previews and remembers the ones that are still needed. */
class SectionPreviews(
    val showsPreview: Boolean,
    private val currentLinkTargets: State<LinkTargets>,
    private val createCellPreview: (cellText: String, linkTargets: LinkTargets) -> MarkdownPreview,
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
            source = PreviewSource(text, isStartOfFile, isBox, currentLinkTargets.value)
        )
        previewBySectionId[sectionId] = knownPreview
        return knownPreview.preview
    }

    /** Returns the preview of the text in an edit window. */
    fun previewOfWindow(text: String, isStartOfFile: Boolean): MarkdownPreview {
        val knownPreview = upToDatePreview(
            knownPreview = latestWindowPreview,
            source = PreviewSource(text, isStartOfFile, isBox = false, currentLinkTargets.value)
        )
        latestWindowPreview = knownPreview
        return knownPreview.preview
    }

    /** Returns the preview of one table cell's text. */
    fun previewOfCell(cellText: String): MarkdownPreview = createCellPreview(cellText, currentLinkTargets.value)

    /** Returns the rules for edits inside a window. */
    fun editRulesFor(window: EditWindow): MarkdownEditRules =
        MarkdownEditRules(holdsBlocks = showsPreview) { text -> previewOfWindow(text, window.isStartOfFile) }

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

/** Remembers the previews, or the text as written, for the current theme, text size, page width and pictures. */
@Composable
fun rememberSectionPreviews(
    showsPreview: Boolean,
    isMarkdownFile: Boolean,
    pictureFiles: PictureFiles,
    linkTargets: State<LinkTargets>,
    pageWidthPx: Int
): SectionPreviews {
    val previewColors = rememberMarkdownPreviewColors()
    val listMarkerWidths = rememberListMarkerWidths()
    val tableMeasurer = rememberTableMeasurer(previewColors)
    val density = LocalDensity.current
    val boxTextWidthPx = pageWidthPx - with(density) { boxSidePadding.roundToPx() * 2 }
    val roomBesideQuotedTablePx = with(density) { roomBesideQuotedTable.roundToPx() }
    val shownPictures = pictureFiles.fittedTo(pageWidth = with(density) { pageWidthPx.toSp().value })
    val shownPicturesInBoxes = pictureFiles.fittedTo(pageWidth = with(density) { boxTextWidthPx.toSp().value })
    return remember(
        previewColors,
        listMarkerWidths,
        tableMeasurer,
        showsPreview,
        isMarkdownFile,
        shownPictures,
        shownPicturesInBoxes,
        linkTargets,
        pageWidthPx,
        roomBesideQuotedTablePx
    ) {
        SectionPreviews(
            showsPreview = showsPreview,
            currentLinkTargets = linkTargets,
            createCellPreview = { cellText, targets -> tableCellPreviewOf(cellText, previewColors, targets) }
        ) { source ->
            if (showsPreview) {
                val fittingPictures = if (source.isBox) shownPicturesInBoxes else shownPictures
                val tableWidthPx = if (source.isBox) boxTextWidthPx else pageWidthPx
                markdownPreviewOf(
                    source = source.text,
                    colors = previewColors,
                    listMarkerWidthOf = listMarkerWidths::widthOf,
                    pictureAt = fittingPictures::pictureAt,
                    isStartOfFile = source.isStartOfFile,
                    linkTargets = source.linkTargets
                ) { rows, isInQuote ->
                    val roomBesideTable = if (isInQuote) roomBesideQuotedTablePx else 0
                    tableMeasurer.layoutOf(rows, tableWidthPx - roomBesideTable, source.linkTargets)
                }
            } else if (isMarkdownFile) {
                writtenMarkdownPreviewOf(source.text, previewColors, source.linkTargets)
            } else {
                plainTextPreviewOf(source.text)
            }
        }
    }
}
