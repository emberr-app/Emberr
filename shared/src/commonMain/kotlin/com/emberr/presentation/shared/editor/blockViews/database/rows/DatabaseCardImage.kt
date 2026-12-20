// The picture at the top of a Gallery or Board card, which the user can drag to pick the part that shows, and its save and cancel buttons.
package com.emberr.presentation.shared.editor.blockViews.database.rows

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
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
import com.emberr.presentation.shared.cover.CoverPill
import com.emberr.presentation.shared.cover.canRepositionCover
import com.emberr.presentation.shared.cover.coverAlignmentFor
import com.emberr.presentation.shared.cover.draggedCoverPosition
import com.emberr.presentation.shared.cover.hiddenCoverSize
import com.emberr.presentation.shared.cover.rememberSavedCoverPosition
import dev.chrisbanes.haze.HazeState
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.common_cancel
import emberr.shared.generated.resources.note_save_position
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

private const val EmptyImageTintAlpha = 0.05f
private val RepositionButtonGap = 4.dp

/** Whether a card's picture is cropped enough to move, whether the user is dragging it, and where it was dragged to. */
@Stable
internal class CardImageRepositionState {
    var imageSize by mutableStateOf(IntSize.Zero)
    var bandSize by mutableStateOf(IntSize.Zero)
    var draftPosition by mutableStateOf<CoverPosition?>(null)
    var isRepositioning by mutableStateOf(false)
        private set

    val hiddenSize: Size get() = hiddenCoverSize(imageSize, bandSize)

    val canReposition: Boolean get() = canRepositionCover(hiddenSize)

    /** Starts dragging the picture, when it is cropped enough to move. */
    fun start() {
        if (canReposition) isRepositioning = true
    }

    /** Stops dragging the picture and drops the unsaved position. */
    fun finish() {
        draftPosition = null
        isRepositioning = false
    }
}

/** Shows a card's picture band [height] tall: the image at [imagePath] at its saved position, or a light grey band when there is none. */
@Composable
internal fun DatabaseCardImage(
    noteId: String,
    imagePath: String?,
    height: Dp,
    repositionState: CardImageRepositionState,
    allowsReposition: Boolean
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(height)
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = EmptyImageTintAlpha))
    ) {
        if (imagePath != null) {
            RepositionableCardImage(
                noteId = noteId,
                imagePath = imagePath,
                repositionState = repositionState,
                allowsReposition = allowsReposition
            )
        }
    }
}

/** Shows an image cropped at its saved position, which follows a drag while the user is repositioning it. */
@Composable
private fun RepositionableCardImage(
    noteId: String,
    imagePath: String,
    repositionState: CardImageRepositionState,
    allowsReposition: Boolean
) {
    val mediaStorageHelper = koinInject<MediaStorageHelper>()
    val context = LocalPlatformContext.current
    val absolutePath = remember(imagePath) { mediaStorageHelper.getAbsoluteMediaPath(imagePath) }
    val request = remember(absolutePath) {
        ImageRequest.Builder(context)
            .data(absolutePath)
            .memoryCacheKey(absolutePath)
            .diskCacheKey(absolutePath)
            .build()
    }

    val savedPosition by rememberSavedCoverPosition(noteId, imagePath)
    val isRepositioning = repositionState.isRepositioning

    // Stops repositioning when it is no longer allowed, such as when selection mode starts.
    LaunchedEffect(allowsReposition) {
        if (!allowsReposition) repositionState.finish()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { repositionState.bandSize = it }
            .pointerHoverIcon(if (isRepositioning) PointerIcon.Hand else PointerIcon.Default)
            .pointerInput(isRepositioning) {
                if (isRepositioning) detectTapGestures { }
            }
            .pointerInput(isRepositioning) {
                if (isRepositioning) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        val currentPosition = repositionState.draftPosition ?: savedPosition
                        repositionState.draftPosition = draggedCoverPosition(currentPosition, dragAmount, repositionState.hiddenSize)
                    }
                }
            }
    ) {
        AsyncImage(
            model = request,
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
            alignment = coverAlignmentFor(repositionState.draftPosition ?: savedPosition),
            onSuccess = { successState ->
                val loadedImage = successState.result.image
                repositionState.imageSize = IntSize(loadedImage.width, loadedImage.height)
            }
        )
    }
}

/** Shows Save position and Cancel over a card while its picture is being repositioned, blurring the card behind them. */
@Composable
internal fun DatabaseCardRepositionButtons(
    noteId: String,
    imagePath: String,
    repositionState: CardImageRepositionState,
    hazeState: HazeState,
    modifier: Modifier = Modifier
) {
    val positionStore = koinInject<DeviceCoverPositionStore>()
    val savedPosition by rememberSavedCoverPosition(noteId, imagePath)

    Row(horizontalArrangement = Arrangement.spacedBy(RepositionButtonGap), modifier = modifier) {
        CoverPill(
            text = stringResource(Res.string.note_save_position),
            hazeState = hazeState,
            modifier = Modifier.weight(1f, fill = false),
            onClick = {
                positionStore.savePosition(noteId, imagePath, repositionState.draftPosition ?: savedPosition)
                repositionState.finish()
            }
        )
        CoverPill(
            text = stringResource(Res.string.common_cancel),
            hazeState = hazeState,
            modifier = Modifier.weight(1f, fill = false),
            onClick = { repositionState.finish() }
        )
    }
}
