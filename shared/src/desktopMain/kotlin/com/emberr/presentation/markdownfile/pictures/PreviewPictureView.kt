// Shows a picture in the room left for it in the text.
package com.emberr.presentation.markdownfile.pictures

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import com.emberr.presentation.markdownfile.preview.CAPTION_GAP
import com.emberr.presentation.markdownfile.preview.CursorEdges
import com.emberr.presentation.markdownfile.preview.MarkdownPreview
import com.emberr.presentation.markdownfile.preview.PICTURE_GAP
import com.emberr.presentation.markdownfile.preview.PreviewPicture
import com.emberr.presentation.markdownfile.preview.cursorEdgesAt
import com.emberr.presentation.markdownfile.preview.lineAt
import com.emberr.presentation.shared.editor.DefaultBlockShape
import com.emberr.presentation.shared.editor.components.DesktopCursor
import com.emberr.presentation.shared.editor.components.desktopPointerCursor
import kotlin.math.roundToInt

/** Shows a found picture above the words of its line; a click opens it, starting from its place in the window. */
@Composable
fun PreviewPictureView(
    picture: PreviewPicture,
    shownPicture: ShownPicture,
    textLayout: State<TextLayoutResult?>,
    onOpen: (OpenedPicture) -> Unit
) {
    var boundsInRoot by remember { mutableStateOf<Rect?>(null) }
    val density = LocalDensity.current
    val width = with(density) { shownPicture.width.sp.toDp() }
    val height = with(density) { shownPicture.height.sp.toDp() }
    AsyncImage(
        model = rememberPictureRequest(shownPicture.pictureFile),
        contentDescription = null,
        contentScale = ContentScale.Fit,
        modifier = Modifier
            .inPictureRoom(textLayout, picture.shownOffset, hasCaption = picture.captionRange != null)
            .size(width, height)
            .onGloballyPositioned { coordinates -> boundsInRoot = coordinates.boundsInRoot() }
            .clip(DefaultBlockShape)
            .desktopPointerCursor(DesktopCursor.DEFAULT)
            .focusProperties { canFocus = false }
            .clickable(interactionSource = null, indication = null) { onOpen(OpenedPicture(picture, boundsInRoot)) }
    )
}

/** Remembers how to load a picture; its change time is part of the key, so a replaced picture is loaded again. */
@Composable
fun rememberPictureRequest(pictureFile: PictureFile): ImageRequest {
    val context = LocalPlatformContext.current
    return remember(context, pictureFile) {
        ImageRequest.Builder(context)
            .data(pictureFile.file)
            .memoryCacheKey("${pictureFile.file.path}-${pictureFile.changedAt}")
            .build()
    }
}

/** Scrolls to the cursor when it moves to the words under a picture, because the text field counts the picture as part of their line. */
@Composable
fun KeepCaptionInView(
    selection: TextRange,
    preview: MarkdownPreview,
    cursorEdges: CursorEdges?,
    scrollState: ScrollState,
    textTop: Dp
) {
    val textTopPx = with(LocalDensity.current) { textTop.toPx() }
    // Runs only when the cursor moves, so pictures that finish loading don't move the page.
    LaunchedEffect(selection) {
        if (!selection.collapsed || cursorEdges == null) return@LaunchedEffect
        val isUnderPicture = preview.pictures.any { picture ->
            picture.shownPicture != null && selection.start in picture.sourceRange.start..picture.sourceRange.end
        }
        if (!isUnderPicture) return@LaunchedEffect
        val hiddenBelow = textTopPx + cursorEdges.bottom - (scrollState.value + scrollState.viewportSize)
        if (hiddenBelow > 0) scrollState.animateScrollBy(hiddenBelow)
    }
}

/** Places a picture right above the letters of its caption, or at the top of its line when it can't have one. */
private fun Modifier.inPictureRoom(textLayout: State<TextLayoutResult?>, shownOffset: Int, hasCaption: Boolean): Modifier =
    layout { measurable, constraints ->
        val placeable = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
        layout(placeable.width, placeable.height) {
            val currentLayout = textLayout.value ?: return@layout
            val top = if (hasCaption) {
                currentLayout.cursorEdgesAt(shownOffset).top - CAPTION_GAP.sp.toPx() - placeable.height
            } else {
                currentLayout.getLineTop(currentLayout.lineAt(shownOffset)) + PICTURE_GAP.sp.toPx()
            }
            placeable.place(0, top.roundToInt())
        }
    }
