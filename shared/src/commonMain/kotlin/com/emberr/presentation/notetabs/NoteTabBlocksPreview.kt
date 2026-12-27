// A small drawing of a note's first blocks, for the cards of notes that have no picture.
package com.emberr.presentation.notetabs

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.emberr.data.local.room.entity.NoteMetadataEntity
import com.emberr.domain.model.BulletedListBlock
import com.emberr.domain.model.CheckboxBlock
import com.emberr.domain.model.CodeBlock
import com.emberr.domain.model.ImageBlock
import com.emberr.domain.model.NoteBlock
import com.emberr.domain.model.NumberedListBlock
import com.emberr.domain.model.SolidDividerBlock
import com.emberr.domain.model.ThreeDotDividerBlock
import com.emberr.domain.model.ToggleBlock
import com.emberr.domain.model.editableTextOrNull
import com.emberr.domain.model.inlineSpansOrEmpty
import com.emberr.domain.util.media.MediaStorageHelper
import com.emberr.presentation.home.noteCardSnippet
import com.emberr.presentation.shared.components.tasks.TaskStatusCheckbox
import com.emberr.presentation.shared.components.tasks.showsInProgressMark
import com.emberr.presentation.shared.editor.blockViews.SolidDividerBlockView
import com.emberr.presentation.shared.editor.blockViews.ThreeDotDividerBlockView
import com.emberr.presentation.shared.editor.text.NoteLinkRegex
import com.emberr.presentation.shared.editor.text.RichTextVisualTransformation
import com.emberr.presentation.shared.editor.text.blockContentModifier
import com.emberr.presentation.shared.editor.text.blockEndPadding
import com.emberr.presentation.shared.editor.text.blockStartPadding
import com.emberr.presentation.shared.editor.text.blockTextStyle
import com.emberr.presentation.shared.editor.text.blockVerticalPadding
import com.emberr.ui.theme.LocalAppIsDark
import com.emberr.ui.theme.LocalAutomaticLinksEnabled
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.chevron_right
import emberr.shared.generated.resources.common_untitled
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

private val SnippetSidePadding = 12.dp
private val SnippetTopPadding = 10.dp
private val MarkerSize = 24.dp
private val BulletSize = 6.dp
private val ImageShape = RoundedCornerShape(12.dp)
private const val OPEN_TOGGLE_DEGREES = 90f
private const val FIRST_WORDS_ALPHA = 0.6f
private const val MISSING_LINK_ALPHA = 0.4f

/** Shows a note's first blocks the way the note itself looks, shrunk to the card; a note with nothing to draw shows its first words. */
@Composable
internal fun NoteTabBlocksPreview(
    note: NoteMetadataEntity,
    currentNoteTitleOf: (noteId: String) -> String?,
    loadFirstBlocks: suspend (noteId: String) -> List<NoteBlock>,
    modifier: Modifier = Modifier
) {
    val firstBlocks by produceState<List<NoteBlock>?>(initialValue = null, note.noteId, note.updatedAt) {
        value = loadFirstBlocks(note.noteId)
    }
    val loadedBlocks = firstBlocks ?: return
    if (loadedBlocks.none { block -> block.canBeDrawnOnCard() }) {
        FirstWordsPreview(note, currentNoteTitleOf, modifier)
        return
    }
    ShrunkPage(modifier) {
        loadedBlocks.filter { block -> block.takesSpaceOnCard() }.forEach { block -> SmallBlock(block, currentNoteTitleOf) }
    }
}

/** Shows the first words of a note as plain text, or that it is empty. */
@Composable
private fun FirstWordsPreview(note: NoteMetadataEntity, currentNoteTitleOf: (noteId: String) -> String?, modifier: Modifier) {
    Text(
        text = noteCardSnippet(note, isCanvas = false, currentNoteTitleOf),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = FIRST_WORDS_ALPHA),
        overflow = TextOverflow.Ellipsis,
        modifier = modifier.padding(horizontal = SnippetSidePadding, vertical = SnippetTopPadding)
    )
}

/** Lays its content out as wide as the phone's screen, but drawn small enough to fit the card. */
@Composable
private fun ShrunkPage(modifier: Modifier, content: @Composable () -> Unit) {
    val screenWidth = LocalWindowInfo.current.containerSize.width.coerceAtLeast(1)
    val density = LocalDensity.current
    BoxWithConstraints(modifier) {
        val pageScale = constraints.maxWidth.toFloat() / screenWidth
        CompositionLocalProvider(LocalDensity provides Density(density.density * pageScale, density.fontScale)) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .wrapContentHeight(align = Alignment.Top, unbounded = true)
                    .padding(top = SpaceAboveFirstBlock)
            ) {
                content()
            }
        }
    }
}

/** Returns true for blocks with words to show, images and dividers; tables, files and other blocks are left out. */
private fun NoteBlock.canBeDrawnOnCard(): Boolean = when (this) {
    is ImageBlock -> localFilePath != null
    is SolidDividerBlock, is ThreeDotDividerBlock -> true
    else -> !textOnCard().isNullOrBlank()
}

/** Returns true for blocks that can be drawn, and for blank lines, which keep their space between the others. */
private fun NoteBlock.takesSpaceOnCard(): Boolean = canBeDrawnOnCard() || textOnCard() != null

/** Returns the words of a block, or null for blocks without text of their own. */
private fun NoteBlock.textOnCard(): String? = if (this is CodeBlock) code else editableTextOrNull()

/** Shows one block with the indent and spacing it has in the note. */
@Composable
private fun SmallBlock(block: NoteBlock, currentNoteTitleOf: (noteId: String) -> String?) {
    val text = block.textOnCard()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = blockStartPadding(block, block.indentationLevel, desktopExtraPadding = 0.dp),
                end = blockEndPadding(block, desktopExtraPadding = 0.dp)
            )
            .padding(vertical = blockVerticalPadding(block))
    ) {
        when {
            block is ImageBlock -> SmallImage(block)
            block is SolidDividerBlock -> SolidDividerBlockView()
            block is ThreeDotDividerBlock -> ThreeDotDividerBlockView()
            text != null -> {
                val textStyle = blockTextStyle(block, LocalAppIsDark.current)
                SmallBlockMarker(block, textStyle)
                Text(
                    text = formattedText(block, text, currentNoteTitleOf),
                    style = textStyle,
                    modifier = blockContentModifier(block)
                )
            }
        }
    }
}

/** Shows the checkbox, bullet, number or toggle arrow in front of a block, or nothing for other blocks. */
@Composable
private fun SmallBlockMarker(block: NoteBlock, textStyle: TextStyle) {
    val hasMarker = block is CheckboxBlock || block is BulletedListBlock || block is NumberedListBlock || block is ToggleBlock
    if (!hasMarker) return
    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(MarkerSize)) {
        when (block) {
            is CheckboxBlock -> TaskStatusCheckbox(
                isChecked = block.isChecked,
                isInProgress = showsInProgressMark(block.countsAsInProgress),
                priority = block.priority,
                canChangeStatus = false,
                onCheckedChange = null,
                onInProgressChange = null
            )
            is BulletedListBlock -> Box(Modifier.size(BulletSize).clip(CircleShape).background(textStyle.color))
            is NumberedListBlock -> Text(text = "${block.number}.", style = textStyle)
            is ToggleBlock -> Icon(
                painter = painterResource(Res.drawable.chevron_right),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.rotate(if (block.isExpanded) OPEN_TOGGLE_DEGREES else 0f)
            )
            else -> Unit
        }
    }
}

/** Shows the image of a block as wide as the page. */
@Composable
private fun SmallImage(block: ImageBlock) {
    val savedPath = block.localFilePath ?: return
    val mediaStorageHelper = koinInject<MediaStorageHelper>()
    AsyncImage(
        model = remember(savedPath) { mediaStorageHelper.getAbsoluteMediaPath(savedPath) },
        contentDescription = null,
        contentScale = ContentScale.FillWidth,
        modifier = Modifier.fillMaxWidth().clip(ImageShape)
    )
}

/** Returns a block's text with its bold words, colors and links, and mentions as the notes' current titles. */
@Composable
private fun formattedText(block: NoteBlock, text: String, currentNoteTitleOf: (noteId: String) -> String?): AnnotatedString {
    if (block is CodeBlock) return AnnotatedString(text)
    val mentionedTitles = mutableMapOf<String, String>()
    NoteLinkRegex.findAll(text).forEach { mention ->
        val noteId = mention.groupValues[2]
        val title = currentNoteTitleOf(noteId)
        if (title != null) mentionedTitles[noteId] = title
    }
    val textFormatter = RichTextVisualTransformation(
        linkColor = MaterialTheme.colorScheme.primary,
        fadedColor = MaterialTheme.colorScheme.onSurface.copy(alpha = MISSING_LINK_ALPHA),
        isDarkTheme = LocalAppIsDark.current,
        validNoteIds = mentionedTitles.keys,
        inlineSpans = block.inlineSpansOrEmpty(),
        noteTitlesById = mentionedTitles,
        untitledNoteTitle = stringResource(Res.string.common_untitled),
        automaticLinksEnabled = LocalAutomaticLinksEnabled.current
    )
    return textFormatter.filter(AnnotatedString(text)).text
}
