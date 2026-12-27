// Pictures of open notes and canvases, shown in their cards on the open notes screen. They are kept in memory only.
package com.emberr.presentation.notetabs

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
import com.emberr.data.local.room.entity.NoteMetadataEntity
import com.emberr.domain.notetabs.MAX_NOTE_TABS
import com.emberr.domain.notetabs.isPictureOutdated
import com.emberr.ui.theme.LocalAppIsDark
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.roundToInt
import kotlin.time.Clock

private const val CARD_PICTURE_SCALE = 0.5f
private const val PICTURE_TIME_LIMIT_MILLIS = 300L

/** One picture of a note, with when and in which theme it was taken. */
private class NoteTabPicture(val image: ImageBitmap, val takenAt: Long, val isDark: Boolean)

/** The same page twice: sharp for shrinking it on screen, and small for its card. */
internal class TakenPictures(val sharp: ImageBitmap, val small: ImageBitmap)

/** The note on screen, ready to be drawn into a picture. */
internal class NoteOnScreen(
    val fullLayer: GraphicsLayer,
    val smallLayer: GraphicsLayer,
    val density: Density,
    val isDark: Boolean
)

/** Takes and keeps the pictures of the open notes. */
class NoteTabPictures {
    private val pictures = mutableStateMapOf<String, NoteTabPicture>()
    private var noteOnScreen: NoteOnScreen? = null

    /** Returns the note's picture, or null when there is none or it no longer matches the note or the theme. */
    fun pictureOf(note: NoteMetadataEntity, isDark: Boolean): ImageBitmap? {
        val picture = pictures[note.noteId] ?: return null
        val isOutdated = isPictureOutdated(noteSavedAt = note.updatedAt, pictureTakenAt = picture.takenAt)
        if (isOutdated || picture.isDark != isDark) return null
        return picture.image
    }

    /** Takes pictures of the note on screen and keeps the small one for the given tab; returns null when that isn't possible. */
    internal suspend fun takePictures(tabNoteId: String): TakenPictures? {
        pictures.remove(tabNoteId)
        val note = noteOnScreen ?: return null
        val takenAt = Clock.System.now().toEpochMilliseconds()
        val taken = note.drawPicturesInTime() ?: return null
        removeOldestPictures()
        pictures[tabNoteId] = NoteTabPicture(taken.small, takenAt, note.isDark)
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
internal fun Modifier.canBePictured(pictures: NoteTabPictures): Modifier {
    val fullLayer = rememberGraphicsLayer()
    val smallLayer = rememberGraphicsLayer()
    val density = LocalDensity.current
    val isDark = LocalAppIsDark.current
    // Offers this note for pictures for as long as it is on screen
    DisposableEffect(pictures, fullLayer, smallLayer, density, isDark) {
        val note = NoteOnScreen(fullLayer, smallLayer, density, isDark)
        pictures.setNoteOnScreen(note)
        onDispose { pictures.forgetNoteOnScreen(note) }
    }
    return this.drawWithContent {
        fullLayer.record { this@drawWithContent.drawContent() }
        drawLayer(fullLayer)
    }
}

/** Draws the pictures, or returns null when that fails or takes too long, so the open notes screen always opens. */
private suspend fun NoteOnScreen.drawPicturesInTime(): TakenPictures? =
    try {
        withTimeoutOrNull(PICTURE_TIME_LIMIT_MILLIS) { drawPictures() }
    } catch (cause: CancellationException) {
        throw cause
    } catch (cause: Exception) {
        cause.printStackTrace()
        null
    }

/** Draws the note at full size, and at a smaller size that is enough for a card and keeps memory use low. */
private suspend fun NoteOnScreen.drawPictures(): TakenPictures? {
    val pictureSize = IntSize(
        width = (fullLayer.size.width * CARD_PICTURE_SCALE).roundToInt(),
        height = (fullLayer.size.height * CARD_PICTURE_SCALE).roundToInt()
    )
    if (pictureSize.width == 0 || pictureSize.height == 0) return null
    smallLayer.record(density, LayoutDirection.Ltr, pictureSize) {
        scale(CARD_PICTURE_SCALE, pivot = Offset.Zero) { drawLayer(fullLayer) }
    }
    return TakenPictures(sharp = fullLayer.toImageBitmap(), small = smallLayer.toImageBitmap())
}
