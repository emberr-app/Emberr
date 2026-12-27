// The zoom between an open note or canvas and its card on the Tabs screen.
package com.emberr.presentation.notetabs

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Transition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import androidx.navigation.NavBackStackEntry
import com.emberr.presentation.BOTTOM_BAR_MORPH_MILLIS
import com.emberr.presentation.navigation.Screen
import com.emberr.presentation.shared.rememberStableStatusBarsPadding

private const val PICTURE_CLEAR_MILLIS = 150
private val NoteTopBarHeight = 64.dp
private const val NOTE_FADE_SPEED = 4f
private val TopLeftOrigin = TransformOrigin(0f, 0f)

/** Remembers which note zooms, its pictures, and where the small page in its card is on the Tabs screen. */
class NoteTabZoom {
    var zoomedNoteId: String? = null
    internal var cardPicture: NoteTabPicture? = null
    var fullSizePicture: ImageBitmap? by mutableStateOf(null)
    internal var isRunning = false
    internal var isNoteOpening = false
    internal var isNoteOnTop = false
    internal var screenPlace: LayoutCoordinates? = null
    internal val pagePlaces = mutableMapOf<String, LayoutCoordinates>()
    private var openTabsScreen: Any? = null

    /** Remembers which Tabs screen the places belong to. */
    internal fun startPlacesOf(tabsScreen: Any) {
        openTabsScreen = tabsScreen
    }

    /** Forgets the places of an Tabs screen that closed, unless another one has already taken over. */
    internal fun forgetPlacesOf(tabsScreen: Any) {
        if (openTabsScreen !== tabsScreen) return
        openTabsScreen = null
        screenPlace = null
        pagePlaces.clear()
    }

    /** Returns true while a note is growing from its card and its picture is shown in its place. */
    internal fun showsPictureOfOpeningNote(screenTransition: Transition<EnterExitState>): Boolean =
        isRunning && isNoteOpening && cardPicture != null && screenTransition.currentState != EnterExitState.Visible

    /** Returns where the small page in the zooming note's card is on the Tabs screen, or null while it is not laid out. */
    private fun pageBounds(): Rect? {
        val screen = screenPlace ?: return null
        val page = pagePlaces[zoomedNoteId] ?: return null
        if (!screen.isAttached || !page.isAttached) return null
        val bounds = screen.localBoundingBoxOf(page, clipBounds = false)
        return if (bounds.isEmpty) null else bounds
    }

    /** Returns the part of the screen the note covers: its small page at progress 0, the full screen at progress 1. */
    internal fun noteBounds(screenSize: Size, progress: Float): Rect? {
        val page = pageBounds() ?: return null
        return lerp(page, Rect(Offset.Zero, screenSize), progress)
    }
}

/** Returns true, and gets the zoom ready, when the app is switching between a note and the Tabs screen. */
internal fun AnimatedContentTransitionScope<NavBackStackEntry>.prepareNoteTabZoom(
    zoom: NoteTabZoom,
    isGoingBack: Boolean = false
): Boolean {
    val routes = setOf(initialState.destination.route, targetState.destination.route)
    zoom.isRunning = routes == setOf(Screen.Note.route, Screen.NoteTabs.route)
    zoom.isNoteOpening = targetState.destination.route == Screen.Note.route
    // The screen being opened is drawn on top, except when going back
    zoom.isNoteOnTop = zoom.isNoteOpening && !isGoingBack
    return zoom.isRunning
}

/** Tells the zoom which tab the note on screen belongs to; a note opened from inside another note stays in that note's tab. */
@Composable
internal fun RememberZoomedNote(noteId: String, isOpenedFromNote: Boolean, zoom: NoteTabZoom) {
    // Points the zoom at this note's card when the note comes on screen
    LaunchedEffect(noteId, isOpenedFromNote) {
        if (!isOpenedFromNote) zoom.zoomedNoteId = noteId
    }
}

/** Returns the height of the empty strip at the top of a note, behind its top bar. */
@Composable
internal fun noteTopStripHeight(): Dp =
    rememberStableStatusBarsPadding().calculateTopPadding() + NoteTopBarHeight

/** Runs from one value to the other while a screen opens, and back while it closes, at the zoom's speed. */
@Composable
private fun Transition<EnterExitState>.animateZoom(whileOpen: Float, whileClosed: Float): State<Float> =
    animateFloat(
        transitionSpec = { tween(BOTTOM_BAR_MORPH_MILLIS, easing = FastOutSlowInEasing) },
        label = "note_tab_zoom"
    ) { state -> if (state == EnterExitState.Visible) whileOpen else whileClosed }

/** Grows a note from the small page in its card while it opens, and shrinks it onto that page while it closes. */
@Composable
internal fun Modifier.zoomsOutOfTabCard(zoom: NoteTabZoom, screenTransition: Transition<EnterExitState>): Modifier {
    val pageColor = MaterialTheme.colorScheme.background
    val topStripPx = with(LocalDensity.current) { noteTopStripHeight().toPx() }
    val openProgress by screenTransition.animateZoom(whileOpen = 1f, whileClosed = 0f)
    // Goes back to the live note when the note stays or returns, for example when Back is pressed during the zoom
    LaunchedEffect(screenTransition.targetState) {
        if (screenTransition.targetState == EnterExitState.Visible) zoom.fullSizePicture = null
    }
    // Lets go of the full-size picture once the note has left the screen
    DisposableEffect(zoom) {
        onDispose { zoom.fullSizePicture = null }
    }

    return this
        .graphicsLayer {
            val progress = openProgress
            if (!zoom.isRunning || progress == 1f) return@graphicsLayer
            val looksLikeCard = zoom.cardPicture != null
            if (zoom.isNoteOnTop && !looksLikeCard) alpha = (progress * NOTE_FADE_SPEED).coerceAtMost(1f)
            val noteBounds = zoom.noteBounds(size, progress) ?: return@graphicsLayer
            val scale = noteBounds.width / size.width
            val hiddenTop = (zoom.cardPicture?.hiddenTop ?: topStripPx) * (1f - progress)
            transformOrigin = TopLeftOrigin
            scaleX = scale
            scaleY = scale
            translationX = noteBounds.left
            translationY = noteBounds.top - hiddenTop * scale
            clip = true
            shape = PagePartShape(
                hiddenTop = hiddenTop,
                visibleHeight = noteBounds.height / scale,
                cornerRadius = noteCornerRadiusAt(progress) / scale
            )
        }
        .drawBehind { if (zoom.isRunning) drawRect(pageColor) }
}

/** Draws one picture in place of the live note while it zooms, so the phone doesn't draw the whole note on every frame. */
@Composable
internal fun Modifier.standsStillWhileZooming(zoom: NoteTabZoom, screenTransition: Transition<EnterExitState>): Modifier =
    this.drawWithContent {
        val fullSizePicture = zoom.fullSizePicture
        when {
            fullSizePicture != null -> drawImage(fullSizePicture)
            zoom.showsPictureOfOpeningNote(screenTransition) -> Unit
            else -> drawContent()
        }
    }

/** Shows the picture from the card while a note opens, and clears it away once the note itself is on screen. */
@Composable
internal fun OpeningNotePicture(zoom: NoteTabZoom, screenTransition: Transition<EnterExitState>, isNoteShown: Boolean) {
    val picture = remember { if (zoom.showsPictureOfOpeningNote(screenTransition)) zoom.cardPicture else null }
    val isOpen = screenTransition.currentState == EnterExitState.Visible
    val pictureAlpha by animateFloatAsState(
        targetValue = if (isOpen && isNoteShown) 0f else 1f,
        animationSpec = tween(PICTURE_CLEAR_MILLIS)
    )
    val isClosing = screenTransition.targetState != EnterExitState.Visible
    if (picture == null || isClosing || pictureAlpha == 0f) return
    Image(
        bitmap = picture.image,
        contentDescription = null,
        contentScale = ContentScale.FillWidth,
        alignment = Alignment.TopCenter,
        modifier = Modifier.fillMaxSize().graphicsLayer { alpha = pictureAlpha }
    )
}

/** Keeps the Tabs screen still while a note zooms, leaving a hole for the note when the note is drawn below it. */
@Composable
internal fun Modifier.leavesRoomForZoomingNote(zoom: NoteTabZoom, screenTransition: Transition<EnterExitState>): Modifier {
    val noteOpenProgress by screenTransition.animateZoom(whileOpen = 0f, whileClosed = 1f)
    // Forgets where the cards were once this screen has closed
    DisposableEffect(zoom) {
        val tabsScreen = Any()
        zoom.startPlacesOf(tabsScreen)
        onDispose { zoom.forgetPlacesOf(tabsScreen) }
    }

    return this
        .graphicsLayer {
            val progress = noteOpenProgress
            if (!zoom.isRunning || zoom.isNoteOnTop || progress == 0f) return@graphicsLayer
            val noteBounds = zoom.noteBounds(size, progress)
            if (noteBounds == null || zoom.cardPicture == null) {
                alpha = 1f - progress
                return@graphicsLayer
            }
            clip = true
            shape = ScreenWithHole(pageOutline(noteBounds, noteCornerRadiusAt(progress)))
        }
        .onPlaced { coordinates -> zoom.screenPlace = coordinates }
}

/** Tells the zoom where the small page in the card of a note is. */
internal fun Modifier.noteTabZoomPage(zoom: NoteTabZoom, noteId: String): Modifier =
    this.onPlaced { coordinates -> zoom.pagePlaces[noteId] = coordinates }

/** Returns the note's bottom corner radius on screen: the card's at first, square when the note is fully open. */
private fun Density.noteCornerRadiusAt(progress: Float): Float = lerp(NoteTabCardCornerRadius.toPx(), 0f, progress)

/** Returns the outline of a page: square at the top, under the card's title, and rounded at the bottom like the card. */
private fun pageOutline(bounds: Rect, bottomCornerRadius: Float): RoundRect =
    RoundRect(
        rect = bounds,
        bottomRight = CornerRadius(bottomCornerRadius),
        bottomLeft = CornerRadius(bottomCornerRadius)
    )

/** Shows only the part of a page that its card shows: from its first block down, and as much as fits. */
private class PagePartShape(
    private val hiddenTop: Float,
    private val visibleHeight: Float,
    private val cornerRadius: Float
) : Shape {
    /** Returns the outline of the visible part. */
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline =
        Outline.Rounded(pageOutline(Rect(0f, hiddenTop, size.width, hiddenTop + visibleHeight), cornerRadius))
}

/** Shows a whole screen except the part covered by the note. */
private class ScreenWithHole(private val hole: RoundRect) : Shape {
    /** Returns the outline of the screen with the hole cut out. */
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline =
        Outline.Generic(
            Path().apply {
                fillType = PathFillType.EvenOdd
                addRect(size.toRect())
                addRoundRect(hole)
            }
        )
}
