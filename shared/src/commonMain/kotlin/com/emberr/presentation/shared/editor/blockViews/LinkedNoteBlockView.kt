// The link block that points at another note: its icon, title and optional cover.
package com.emberr.presentation.shared.editor.blockViews

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import com.emberr.data.local.room.entity.NoteMetadataEntity
import com.emberr.domain.model.LinkedNoteBlock
import com.emberr.domain.util.media.MediaStorageHelper
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.shared.components.text.shownNoteTitle
import com.emberr.presentation.shared.editor.DefaultBlockShape
import com.emberr.presentation.shared.editor.blockViews.callout.outlinedInsideCallout
import com.emberr.presentation.shared.editor.links.opensNewTabOnPress
import com.emberr.presentation.shared.editor.move.marksBlockGutterLine
import com.emberr.presentation.shared.editor.text.BlockCardContentPadding
import com.emberr.presentation.shared.icons.NoteIconView
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.file_text
import org.jetbrains.compose.resources.painterResource
import org.koin.compose.koinInject
import java.io.File
import emberr.shared.generated.resources.editor_loading
import emberr.shared.generated.resources.editor_note_not_found
import org.jetbrains.compose.resources.stringResource
import emberr.shared.generated.resources.editor_cover_image

/** Shows a link block to another note with its icon, title and cover; a gone or trashed note is greyed out and doesn't open. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LinkedNoteBlockView(
    block: LinkedNoteBlock,
    inSelectionMode: Boolean,
    onToggleSelection: () -> Unit,
    onOpenNote: () -> Unit,
    getNoteMetadata: suspend (String) -> NoteMetadataEntity?,
    tapsOnlyWhenNoteIsLive: Boolean = true,
    onOpenInNewTab: (() -> Unit)? = null
) {
    var metadata by remember(block.linkedNoteId) { mutableStateOf<NoteMetadataEntity?>(null) }
    var isLoading by remember(block.linkedNoteId) { mutableStateOf(true) }

    // Loads the linked note's details whenever the block points at a different note.
    LaunchedEffect(block.linkedNoteId) {
        isLoading = true
        metadata = getNoteMetadata(block.linkedNoteId)
        isLoading = false
    }

    val mediaStorageHelper: MediaStorageHelper = koinInject()
    val coverImagePath = metadata?.coverImagePath
    val isMissing = !isLoading && metadata == null
    val isTrashed = metadata?.trashedAt != null
    val isNoteLive = !isLoading && !isMissing && !isTrashed
    val canTap = isNoteLive || !tapsOnlyWhenNoteIsLive

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clip(DefaultBlockShape)
            .background(MaterialTheme.colorScheme.surface)
            .outlinedInsideCallout(DefaultBlockShape)
            .opensNewTabOnPress(isEnabled = onOpenInNewTab != null && isNoteLive && !inSelectionMode) { onOpenInNewTab?.invoke() }
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {
                    if (inSelectionMode) onToggleSelection() else if (canTap) onOpenNote()
                },
                onLongClick = if (isDesktopPlatform) null else onToggleSelection
            )
    ) {
        AnimatedVisibility(
            visible = block.showCoverImage,
            enter = expandVertically(animationSpec = tween(220)) + fadeIn(tween(220)),
            exit = shrinkVertically(animationSpec = tween(220)) + fadeOut(tween(220))
        ) {
            Box(modifier = Modifier.fillMaxWidth().height(160.dp)) {
                if (coverImagePath != null) {
                    val absolutePath = remember(coverImagePath) { mediaStorageHelper.getAbsoluteMediaPath(coverImagePath) }
                    val context = LocalPlatformContext.current
                    val request = remember(absolutePath) {
                        ImageRequest.Builder(context)
                            .data(File(absolutePath))
                            .memoryCacheKey(absolutePath)
                            .diskCacheKey(absolutePath)
                            .build()
                    }
                    AsyncImage(
                        model = request,
                        contentDescription = stringResource(Res.string.editor_cover_image),
                        modifier = Modifier.fillMaxWidth().fillMaxHeight(),
                        contentScale = ContentScale.Crop
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(BlockCardContentPadding)
                .then(if (!block.showCoverImage) Modifier.marksBlockGutterLine() else Modifier),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (block.showIcon) {
                val icon = metadata?.icon
                if (icon != null) {
                    NoteIconView(savedIcon = icon, iconSize = 22.dp) { emoji ->
                        Text(text = emoji, style = MaterialTheme.typography.titleLarge)
                    }
                } else {
                    Icon(
                        painterResource(Res.drawable.file_text),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
            }

            val titleText = when {
                isLoading -> stringResource(Res.string.editor_loading)
                metadata == null -> stringResource(Res.string.editor_note_not_found)
                else -> shownNoteTitle(metadata?.title.orEmpty())
            }
            Text(
                text = titleText,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = if (isMissing || isTrashed) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.onSurface,
                textDecoration = if (isTrashed) TextDecoration.LineThrough else TextDecoration.None,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
