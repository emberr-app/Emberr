package com.emberr.presentation.whatsnew

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.round
import com.emberr.presentation.shared.components.menus.EmberrMenuIcon
import com.emberr.presentation.shared.components.menus.EmberrMobileMenuDivider
import com.emberr.presentation.shared.components.menus.EmberrMobileMenuOption
import com.emberr.presentation.shared.components.menus.LocalShowsSubmenuChevron
import com.emberr.presentation.shared.components.buttons.NotificationPin
import com.emberr.presentation.shared.components.buttons.NotificationPinMenuOption
import com.emberr.presentation.shared.components.menus.SquareFrameMenuIconSize
import com.emberr.presentation.shared.components.visuals.emberrBorder
import com.emberr.ui.theme.PaperTextureBox
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.ghost_smile
import emberr.shared.generated.resources.image
import emberr.shared.generated.resources.note_alignment
import emberr.shared.generated.resources.note_choose_icon
import emberr.shared.generated.resources.note_cover_options
import emberr.shared.generated.resources.note_export_note
import emberr.shared.generated.resources.note_favorite
import emberr.shared.generated.resources.note_move_to_trash
import emberr.shared.generated.resources.note_show_word_count
import emberr.shared.generated.resources.note_word_count
import emberr.shared.generated.resources.share
import emberr.shared.generated.resources.star_outline
import emberr.shared.generated.resources.textalign_left2
import emberr.shared.generated.resources.trash
import emberr.shared.generated.resources.whatsnew_preview_menus_note_line_1
import emberr.shared.generated.resources.whatsnew_preview_menus_note_line_2
import emberr.shared.generated.resources.whatsnew_preview_menus_note_line_3
import emberr.shared.generated.resources.whatsnew_preview_menus_note_title
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Duration.Companion.milliseconds

private const val NOTE_OPTIONS_SCENE_DRAWING_SCALE = 0.9f
private const val NOTE_OPTIONS_MENU_APPEAR_MILLIS = 120
private const val NOTE_OPTIONS_HIGHLIGHT_ALPHA = 0.08f
private const val NOTE_OPTIONS_HIGHLIGHT_FADE_MILLIS = 90
private const val PREVIEW_FINGER_PRESSED_SCALE = 0.86f
private const val SAMPLE_NOTE_WORD_COUNT = 126
private val NoteOptionsButtonSize = 44.dp
private val NoteOptionsButtonSidePadding = 16.dp
private val NoteOptionsMenuGapBelowButton = 6.dp
private val NoteOptionsMenuInnerPadding = 6.dp
private val NoteOptionsHighlightInset = 2.dp
private val NoteOptionsHighlightCornerRadius = 12.dp
private val NoteOptionsHighlightSpring = spring<Float>(stiffness = Spring.StiffnessMedium)
private val WordCountPillShape = RoundedCornerShape(20.dp)

internal enum class NoteOptionsPreviewOption { ChooseIcon, Cover, WordCount, Alignment, Favorite, PinNotification, Export, Trash }

@Stable
internal class NoteOptionsPreviewState {
    var isMenuShown by mutableStateOf(false)
    var isFingerShown by mutableStateOf(false)
    var isFingerPressed by mutableStateOf(false)
    val fingerPosition = Animatable(Offset.Zero, Offset.VectorConverter)
    var sceneCoordinates: LayoutCoordinates? = null
    var optionsButtonCoordinates: LayoutCoordinates? = null
    var menuPlacementCoordinates: LayoutCoordinates? = null
    var menuSurfaceCoordinates: LayoutCoordinates? = null
    val optionCoordinates = mutableMapOf<NoteOptionsPreviewOption, LayoutCoordinates>()

    fun reset() {
        isMenuShown = false
        isFingerShown = false
        isFingerPressed = false
    }

    fun centerInScene(coordinates: LayoutCoordinates?): Offset? {
        val scene = sceneCoordinates?.takeIf { it.isAttached } ?: return null
        val shownCoordinates = coordinates?.takeIf { it.isAttached } ?: return null
        return scene.localBoundingBoxOf(shownCoordinates, clipBounds = false).center
    }

    fun optionBoundsInMenu(option: NoteOptionsPreviewOption): Rect? {
        val surface = menuSurfaceCoordinates?.takeIf { it.isAttached } ?: return null
        val optionLayout = optionCoordinates[option]?.takeIf { it.isAttached } ?: return null
        return surface.localBoundingBoxOf(optionLayout, clipBounds = false)
    }

    private fun menuOriginInScene(): Offset? {
        val scene = sceneCoordinates?.takeIf { it.isAttached } ?: return null
        val placement = menuPlacementCoordinates?.takeIf { it.isAttached } ?: return null
        return scene.localPositionOf(placement, Offset.Zero)
    }

    fun optionUnderFinger(): NoteOptionsPreviewOption? {
        if (!isMenuShown || !isFingerPressed) return null
        val menuOrigin = menuOriginInScene() ?: return null
        val finger = fingerPosition.value
        return NoteOptionsPreviewOption.entries.firstOrNull { option ->
            optionBoundsInMenu(option)?.translate(menuOrigin)?.contains(finger) == true
        }
    }

    suspend fun placeFingerOn(coordinates: LayoutCoordinates?) {
        val center = centerInScene(coordinates) ?: return
        fingerPosition.snapTo(center)
        isFingerShown = true
    }

    suspend fun moveFingerTo(option: NoteOptionsPreviewOption, durationMillis: Int) {
        val menuOrigin = menuOriginInScene() ?: return
        val bounds = optionBoundsInMenu(option) ?: return
        fingerPosition.animateTo(menuOrigin + bounds.center, tween(durationMillis))
    }
}

@Composable
internal fun QuickMenusUpdatePreview() {
    val noteOptions = remember { NoteOptionsPreviewState() }
    var isWordCountShown by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        while (true) {
            noteOptions.reset()
            isWordCountShown = false
            delay(1000.milliseconds)
            noteOptions.placeFingerOn(noteOptions.optionsButtonCoordinates)
            delay(250.milliseconds)
            noteOptions.isFingerPressed = true
            delay(350.milliseconds)
            noteOptions.isMenuShown = true
            delay(450.milliseconds)
            noteOptions.moveFingerTo(NoteOptionsPreviewOption.Favorite, durationMillis = 900)
            delay(300.milliseconds)
            noteOptions.moveFingerTo(NoteOptionsPreviewOption.WordCount, durationMillis = 650)
            delay(400.milliseconds)
            noteOptions.isFingerPressed = false
            noteOptions.isMenuShown = false
            noteOptions.isFingerShown = false
            delay(200.milliseconds)
            isWordCountShown = true
            delay(2600.milliseconds)
        }
    }

    UpdatePreviewFrame {
        NoteOptionsPreviewScene(
            state = noteOptions,
            noteTitle = stringResource(Res.string.whatsnew_preview_menus_note_title),
            noteLines = listOf(
                stringResource(Res.string.whatsnew_preview_menus_note_line_1),
                stringResource(Res.string.whatsnew_preview_menus_note_line_2),
                stringResource(Res.string.whatsnew_preview_menus_note_line_3)
            ),
            isWordCountShown = isWordCountShown
        )
    }
}

@Composable
internal fun NoteOptionsPreviewScene(
    state: NoteOptionsPreviewState,
    noteTitle: String,
    noteLines: List<String>,
    isWordCountShown: Boolean = false,
    overlay: @Composable BoxScope.() -> Unit = {}
) {
    val frameDensity = LocalDensity.current
    val sceneDensity = remember(frameDensity) {
        Density(frameDensity.density * NOTE_OPTIONS_SCENE_DRAWING_SCALE, frameDensity.fontScale)
    }

    CompositionLocalProvider(LocalDensity provides sceneDensity) {
        Box(modifier = Modifier.fillMaxSize().onGloballyPositioned { state.sceneCoordinates = it }) {
            UpdatePreviewNote(title = noteTitle) {
                noteLines.forEach { line -> UpdatePreviewNoteLine(AnnotatedString(line)) }
            }

            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = UpdatePreviewNoteTopPadding, end = NoteOptionsButtonSidePadding)
                    .size(NoteOptionsButtonSize)
                    .onGloballyPositioned { state.optionsButtonCoordinates = it }
            )

            AnimatedVisibility(
                visible = isWordCountShown,
                enter = fadeIn(tween(220)),
                exit = fadeOut(tween(220)),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 16.dp, bottom = 15.dp)
            ) {
                Box(
                    modifier = Modifier
                        .emberrBorder(WordCountPillShape)
                        .clip(WordCountPillShape)
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = pluralStringResource(Res.plurals.note_word_count, SAMPLE_NOTE_WORD_COUNT, SAMPLE_NOTE_WORD_COUNT),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1
                    )
                }
            }

            NoteOptionsPreviewMenu(
                state = state,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(
                        top = UpdatePreviewNoteTopPadding + NoteOptionsButtonSize + NoteOptionsMenuGapBelowButton,
                        end = NoteOptionsButtonSidePadding
                    )
            )

            overlay()

            PreviewFinger(state = state)
        }
    }
}

@Composable
private fun NoteOptionsPreviewMenu(state: NoteOptionsPreviewState, modifier: Modifier = Modifier) {
    val appearProgress by animateFloatAsState(
        targetValue = if (state.isMenuShown) 1f else 0f,
        animationSpec = tween(NOTE_OPTIONS_MENU_APPEAR_MILLIS),
        label = "note_options_menu_appear"
    )
    val highlightedOption by remember(state) { derivedStateOf { state.optionUnderFinger() } }
    val highlightOpacity by animateFloatAsState(
        targetValue = if (highlightedOption != null) 1f else 0f,
        animationSpec = tween(NOTE_OPTIONS_HIGHLIGHT_FADE_MILLIS),
        label = "note_options_highlight_opacity"
    )
    val highlightTop = remember { Animatable(0f) }
    val highlightBottom = remember { Animatable(0f) }
    val highlightColor = MaterialTheme.colorScheme.onSurface.copy(alpha = NOTE_OPTIONS_HIGHLIGHT_ALPHA)

    LaunchedEffect(highlightedOption) {
        val bounds = highlightedOption?.let(state::optionBoundsInMenu) ?: return@LaunchedEffect
        if (highlightOpacity == 0f) {
            highlightTop.snapTo(bounds.top)
            highlightBottom.snapTo(bounds.bottom)
        } else {
            coroutineScope {
                launch { highlightTop.animateTo(bounds.top, NoteOptionsHighlightSpring) }
                launch { highlightBottom.animateTo(bounds.bottom, NoteOptionsHighlightSpring) }
            }
        }
    }

    Box(modifier = modifier.onGloballyPositioned { state.menuPlacementCoordinates = it }) {
        PaperTextureBox(
            modifier = Modifier
                .updatePreviewMobileMenuSurface(appearProgress)
                .onGloballyPositioned { state.menuSurfaceCoordinates = it }
                .drawBehind {
                    val rowBounds = state.optionBoundsInMenu(NoteOptionsPreviewOption.ChooseIcon) ?: return@drawBehind
                    if (highlightOpacity > 0f) {
                        val inset = NoteOptionsHighlightInset.toPx()
                        drawRoundRect(
                            color = highlightColor.copy(alpha = highlightColor.alpha * highlightOpacity),
                            topLeft = Offset(rowBounds.left + inset, highlightTop.value + inset),
                            size = Size(rowBounds.width - inset * 2, highlightBottom.value - highlightTop.value - inset * 2),
                            cornerRadius = CornerRadius(NoteOptionsHighlightCornerRadius.toPx())
                        )
                    }
                }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(NoteOptionsMenuInnerPadding)
            ) {
                NoteOptionsPreviewMenuRows(state = state)
            }
        }
    }
}

@Composable
private fun NoteOptionsPreviewMenuRows(state: NoteOptionsPreviewState) {
    MeasuredMenuOption(state, NoteOptionsPreviewOption.ChooseIcon) {
        EmberrMobileMenuOption(
            label = stringResource(Res.string.note_choose_icon),
            icon = { EmberrMenuIcon(Res.drawable.ghost_smile) },
            onClick = {}
        )
    }
    MeasuredMenuOption(state, NoteOptionsPreviewOption.Cover) {
        EmberrMobileMenuOption(
            label = stringResource(Res.string.note_cover_options),
            icon = { EmberrMenuIcon(Res.drawable.image) },
            onClick = {}
        )
    }
    EmberrMobileMenuDivider()
    MeasuredMenuOption(state, NoteOptionsPreviewOption.WordCount) {
        EmberrMobileMenuOption(
            label = stringResource(Res.string.note_show_word_count),
            icon = { EmberrMenuIcon(rememberVectorPainter(Icons.Default.FormatSize)) },
            onClick = {}
        )
    }
    MeasuredMenuOption(state, NoteOptionsPreviewOption.Alignment) {
        CompositionLocalProvider(LocalShowsSubmenuChevron provides true) {
            EmberrMobileMenuOption(
                label = stringResource(Res.string.note_alignment),
                icon = { EmberrMenuIcon(Res.drawable.textalign_left2) },
                onClick = {}
            )
        }
    }
    EmberrMobileMenuDivider()
    MeasuredMenuOption(state, NoteOptionsPreviewOption.Favorite) {
        EmberrMobileMenuOption(
            label = stringResource(Res.string.note_favorite),
            icon = { EmberrMenuIcon(Res.drawable.star_outline) },
            onClick = {}
        )
    }
    MeasuredMenuOption(state, NoteOptionsPreviewOption.PinNotification) {
        NotificationPinMenuOption(notificationPin = NotificationPin(isPinned = false, toggle = {}), onClick = {})
    }
    MeasuredMenuOption(state, NoteOptionsPreviewOption.Export) {
        CompositionLocalProvider(LocalShowsSubmenuChevron provides true) {
            EmberrMobileMenuOption(
                label = stringResource(Res.string.note_export_note),
                icon = { EmberrMenuIcon(Res.drawable.share, iconSize = SquareFrameMenuIconSize) },
                onClick = {}
            )
        }
    }
    EmberrMobileMenuDivider()
    MeasuredMenuOption(state, NoteOptionsPreviewOption.Trash) {
        EmberrMobileMenuOption(
            label = stringResource(Res.string.note_move_to_trash),
            icon = { EmberrMenuIcon(Res.drawable.trash, tint = MaterialTheme.colorScheme.error) },
            labelColor = MaterialTheme.colorScheme.error,
            onClick = {}
        )
    }
}

@Composable
private fun MeasuredMenuOption(
    state: NoteOptionsPreviewState,
    option: NoteOptionsPreviewOption,
    content: @Composable () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .onGloballyPositioned { state.optionCoordinates[option] = it }
    ) {
        content()
    }
}

@Composable
private fun PreviewFinger(state: NoteOptionsPreviewState) {
    val fingerAlpha by animateFloatAsState(
        targetValue = if (state.isFingerShown) 1f else 0f,
        animationSpec = tween(180),
        label = "preview_finger_alpha"
    )
    val fingerScale by animateFloatAsState(
        targetValue = if (state.isFingerPressed) PREVIEW_FINGER_PRESSED_SCALE else 1f,
        animationSpec = tween(140),
        label = "preview_finger_scale"
    )

    UpdatePreviewTouchDot(
        modifier = Modifier
            .offset {
                val halfFinger = UpdatePreviewTouchDotSize.toPx() / 2f
                (state.fingerPosition.value - Offset(halfFinger, halfFinger)).round()
            }
            .graphicsLayer {
                alpha = fingerAlpha
                scaleX = fingerScale
                scaleY = fingerScale
            }
    )
}
