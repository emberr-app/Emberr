// Pictures of open notes and canvases, shown in their cards on the Tabs screen. They are kept in memory only.
package com.emberr.presentation.notetabs

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.emberr.data.local.room.entity.NoteMetadataEntity
import com.emberr.domain.notetabs.MAX_NOTE_TABS
import com.emberr.domain.notetabs.isPictureOutdated
import com.emberr.presentation.shared.editor.EDITOR_HEADER_KEY
import com.emberr.presentation.shared.editor.EDITOR_TASK_COUNTS_KEY
import com.emberr.ui.theme.LocalAppIsDark
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.roundToInt
import kotlin.time.Clock

private const val CARD_PICTURE_SCALE = 0.5f
private const val PICTURE_TIME_LIMIT_MILLIS = 300L
private const val MAX_HIDDEN_PART = 0.5f
internal val SpaceAboveFirstBlock = 12.dp

/** One small picture of a whole page, with how much of its top the card leaves out, and when and in which theme it was taken. */
internal class NoteTabPicture(val image: ImageBitmap, val hiddenTop: Float, val takenAt: Long, val isDark: Boolean) {
    /** The part the card leaves out, measured in the pixels of the small picture. */
    val hiddenTopInImage: Int = (hiddenTop * CARD_PICTURE_SCALE).roundToInt()
}

/** The same page twice: sharp for shrinking it on screen, and small for its card. */
internal class TakenPictures(val sharp: ImageBitmap, val small: NoteTabPicture)

/** The note on screen, ready to be drawn into a picture. */
internal class NoteOnScreen(
    val fullLayer: GraphicsLayer,
    val smallLayer: GraphicsLayer,
    val density: Density,
    val topStripPx: Float,
    val listState: LazyListState,
    val isDark: Boolean
)

/** Takes and keeps the pictures of the open notes. */
class NoteTabPictures {
    private val pictures = mutableStateMapOf<String, NoteTabPicture>()
    private var noteOnScreen: NoteOnScreen? = null

    /** Returns the note's picture, or null when there is none or it no longer matches the note or the theme. */
    internal fun pictureOf(note: NoteMetadataEntity, isDark: Boolean): NoteTabPicture? {
        val picture = pictures[note.noteId] ?: return null
        val isOutdated = isPictureOutdated(noteSavedAt = note.updatedAt, pictureTakenAt = picture.takenAt)
        if (isOutdated || picture.isDark != isDark) return null
        return picture
    }

    /** Takes pictures of the note on screen and keeps the small one for the given tab; returns null when that isn't possible. */
    internal suspend fun takePictures(tabNoteId: String): TakenPictures? {
        pictures.remove(tabNoteId)
        val note = noteOnScreen ?: return null
        val takenAt = Clock.System.now().toEpochMilliseconds()
        val taken = note.drawPicturesInTime(takenAt) ?: return null
        removeOldestPictures()
        pictures[tabNoteId] = taken.small
        return taken
    }

    /** Removes the picture of a note whose tab was closed. */
    internal fun forgetPictureOf(noteId: String) {
        pictures.remove(noteId)
    }

    /** Makes room for one more picture, so there are never more pictures than tabs. */
    private fun removeOldestPictures() {
        val oldestFirst = pictures.entries.sortedBy { entry -> entry.value.takenAt }.map { entry -> entry.key }
        oldestFirst.dropLast(MAX_NOTE_TABS - 1).forEach { noteId -> pictures.remove(noteId) }
    }

    /** Sets the note that the next picture is taken of. */
    internal fun setNoteOnScreen(note: NoteOnScreen) {
        noteOnScreen = note
    }

    /** Forgets a note that left the screen, unless another note has already taken its place. */
    internal fun forgetNoteOnScreen(note: NoteOnScreen) {
        if (noteOnScreen === note) noteOnScreen = null
    }
}

/** Draws the note through a layer, so a picture of it can be taken at any time. */
@Composable
internal fun Modifier.canBePictured(pictures: NoteTabPictures, listState: LazyListState): Modifier {
    val fullLayer = rememberGraphicsLayer()
    val smallLayer = rememberGraphicsLayer()
    val density = LocalDensity.current
    val topStripPx = with(density) { noteTopStripHeight().toPx() }
    val isDark = LocalAppIsDark.current
    // Offers this note for pictures for as long as it is on screen
    DisposableEffect(pictures, fullLayer, smallLayer, density, topStripPx, listState, isDark) {
        val note = NoteOnScreen(fullLayer, smallLayer, density, topStripPx, listState, isDark)
        pictures.setNoteOnScreen(note)
        onDispose { pictures.forgetNoteOnScreen(note) }
    }
    return this.drawWithContent {
        fullLayer.record { this@drawWithContent.drawContent() }
        drawLayer(fullLayer)
    }
}

/** Draws the pictures, or returns null when that fails or takes too long, so the Tabs screen always opens. */
private suspend fun NoteOnScreen.drawPicturesInTime(takenAt: Long): TakenPictures? =
    try {
        withTimeoutOrNull(PICTURE_TIME_LIMIT_MILLIS) { drawPictures(takenAt) }
    } catch (cause: CancellationException) {
        throw cause
    } catch (cause: Exception) {
        cause.printStackTrace()
        null
    }

/** Draws the note at full size, and at a smaller size that is enough for a card and keeps memory use low. */
private suspend fun NoteOnScreen.drawPictures(takenAt: Long): TakenPictures? {
    val pictureSize = IntSize(
        width = (fullLayer.size.width * CARD_PICTURE_SCALE).roundToInt(),
        height = (fullLayer.size.height * CARD_PICTURE_SCALE).roundToInt()
    )
    if (pictureSize.width == 0 || pictureSize.height == 0) return null
    val hiddenTop = topAboveFirstBlock()
    smallLayer.record(density, LayoutDirection.Ltr, pictureSize) {
        scale(CARD_PICTURE_SCALE, pivot = Offset.Zero) { drawLayer(fullLayer) }
    }
    val small = NoteTabPicture(
        image = smallLayer.toImageBitmap(),
        hiddenTop = hiddenTop,
        takenAt = takenAt,
        isDark = isDark
    )
    return TakenPictures(sharp = fullLayer.toImageBitmap(), small = small)
}

/** Returns how much of the page is above its first block: the top bar, cover and title, or only the top bar once the note is scrolled. */
private fun NoteOnScreen.topAboveFirstBlock(): Float {
    val layout = listState.layoutInfo
    val firstBlock = layout.visibleItemsInfo.firstOrNull { item ->
        item.key != EDITOR_HEADER_KEY && item.key != EDITOR_TASK_COUNTS_KEY
    }
    val spaceAbove = with(density) { SpaceAboveFirstBlock.toPx() }
    val firstBlockTop = if (firstBlock == null) 0f else firstBlock.offset - layout.viewportStartOffset - spaceAbove
    val mostThatCanBeHidden = fullLayer.size.height * MAX_HIDDEN_PART
    return maxOf(firstBlockTop, topStripPx).coerceAtMost(mostThatCanBeHidden)
}
