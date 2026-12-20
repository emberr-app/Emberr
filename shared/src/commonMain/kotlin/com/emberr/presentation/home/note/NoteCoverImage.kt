// The note's cover image at the top of the editor, with Reposition, Save position and Cancel pills and a move icon while dragging.
package com.emberr.presentation.home.note

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import com.emberr.domain.cover.CoverPosition
import com.emberr.domain.cover.DeviceCoverPositionStore
import com.emberr.domain.util.media.MediaStorageHelper
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.shared.cover.CoverDragHint
import com.emberr.presentation.shared.cover.CoverPill
import com.emberr.presentation.shared.cover.canRepositionCover
import com.emberr.presentation.shared.cover.coverAlignmentFor
import com.emberr.presentation.shared.cover.draggedCoverPosition
import com.emberr.presentation.shared.cover.hiddenCoverSize
import com.emberr.presentation.shared.cover.rememberSavedCoverPosition
import com.emberr.presentation.shared.editor.blockViews.media.AnimatedGifLayer
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import org.koin.compose.koinInject
import java.io.File
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.common_cancel
import emberr.shared.generated.resources.note_cover_image
import emberr.shared.generated.resources.note_reposition
import emberr.shared.generated.resources.note_save_position
import org.jetbrains.compose.resources.stringResource

/** Shows the note's cover cropped at its saved position, with pills to drag it to a new position and save it. */
@Composable
internal fun NoteCoverImage(
    noteId: String,
    coverImagePath: String,
    isEditorFocused: Boolean,
    actionsEndPadding: Dp,
    modifier: Modifier = Modifier
) {
    val mediaStorageHelper = koinInject<MediaStorageHelper>()
    val coverPositionStore = koinInject<DeviceCoverPositionStore>()
    val absolutePath = remember(coverImagePath) { mediaStorageHelper.getAbsoluteMediaPath(coverImagePath) }
    val context = LocalPlatformContext.current
    val request = remember(absolutePath) {
        ImageRequest.Builder(context)
            .data(File(absolutePath))
            .memoryCacheKey(absolutePath)
            .diskCacheKey(absolutePath)
            .build()
    }

    val savedPosition by rememberSavedCoverPosition(noteId, coverImagePath)
    var draftPosition by remember(noteId, coverImagePath) { mutableStateOf<CoverPosition?>(null) }
    var imageSize by remember(absolutePath) { mutableStateOf(IntSize.Zero) }
    var coverSize by remember { mutableStateOf(IntSize.Zero) }
    var wasTapped by remember { mutableStateOf(false) }
    val hoverSource = remember { MutableInteractionSource() }
    val isHovered by hoverSource.collectIsHoveredAsState()
    val coverHazeState = remember { HazeState() }
    val focusManager = LocalFocusManager.current

    // Hides the tapped-open pills when the user starts typing in the note.
    LaunchedEffect(isEditorFocused) {
        if (isEditorFocused) wasTapped = false
    }

    val isRepositioning = draftPosition != null
    val hiddenSize = hiddenCoverSize(imageSize, coverSize)
    val canReposition = canRepositionCover(hiddenSize)
    val showsActions = isRepositioning || (canReposition && (if (isDesktopPlatform) isHovered else wasTapped))
    val alignment = coverAlignmentFor(draftPosition ?: savedPosition)

    /** Drops the unsaved position and hides the pills. */
    fun closeActions() {
        draftPosition = null
        wasTapped = false
    }

    Box(
        modifier = modifier
            .onSizeChanged { coverSize = it }
            .hoverable(hoverSource)
            .then(if (isRepositioning) Modifier.pointerHoverIcon(PointerIcon.Hand) else Modifier)
            .pointerInput(isRepositioning, hiddenSize) {
                if (isRepositioning) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        val currentPosition = draftPosition ?: savedPosition
                        draftPosition = draggedCoverPosition(currentPosition, dragAmount, hiddenSize)
                    }
                } else if (!isDesktopPlatform) {
                    detectTapGestures {
                        wasTapped = !wasTapped
                        if (wasTapped) focusManager.clearFocus()
                    }
                }
            }
    ) {
        Box(modifier = Modifier.fillMaxSize().hazeSource(state = coverHazeState)) {
            AsyncImage(
                model = request,
                contentDescription = stringResource(Res.string.note_cover_image),
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
                alignment = alignment,
                onSuccess = { successState ->
                    val loadedImage = successState.result.image
                    imageSize = IntSize(loadedImage.width, loadedImage.height)
                }
            )
            AnimatedGifLayer(absolutePath, ContentScale.Crop, Modifier.fillMaxSize(), alignment)
        }

        if (isRepositioning) {
            CoverDragHint(modifier = Modifier.align(Alignment.Center))
        }

        if (showsActions) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.align(Alignment.BottomEnd).padding(end = actionsEndPadding, bottom = 12.dp)
            ) {
                if (isRepositioning) {
                    CoverPill(text = stringResource(Res.string.note_save_position), hazeState = coverHazeState, onClick = {
                        draftPosition?.let { position -> coverPositionStore.savePosition(noteId, coverImagePath, position) }
                        closeActions()
                    })
                    CoverPill(text = stringResource(Res.string.common_cancel), hazeState = coverHazeState, onClick = { closeActions() })
                } else {
                    CoverPill(text = stringResource(Res.string.note_reposition), hazeState = coverHazeState, onClick = {
                        draftPosition = savedPosition
                        wasTapped = false
                    })
                }
            }
        }
    }
}

