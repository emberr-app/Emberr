// Desktop panel that shows a linked note beside the open note or in a center dialog.
package com.emberr.presentation.home.note

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.emberr.domain.model.NoteBlock
import com.emberr.domain.util.export.MarkdownExport
import com.emberr.presentation.shared.SubNoteOpenMode
import com.emberr.presentation.shared.components.visuals.EmberrBlur
import com.emberr.presentation.shared.components.visuals.drawEdgesInside
import com.emberr.presentation.shared.components.visuals.emberrBorderColor
import com.emberr.presentation.shared.components.visuals.emberrBorderWidth
import com.emberr.presentation.shared.components.visuals.wholePixelLineWidth
import com.emberr.presentation.shared.components.layout.EmberrTopHeaderBar
import com.emberr.presentation.shared.components.layout.LocalDesktopSidebarToggle
import com.emberr.presentation.shared.components.layout.TopHeaderBarTopPadding
import com.emberr.ui.theme.LocalAppIsDark
import dev.chrisbanes.haze.HazeState
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.arrows_right
import emberr.shared.generated.resources.common_close
import emberr.shared.generated.resources.maximize_2
import emberr.shared.generated.resources.minimize_2
import org.jetbrains.compose.resources.painterResource
import emberr.shared.generated.resources.note_collapse_panel
import emberr.shared.generated.resources.note_expand_panel
import org.jetbrains.compose.resources.stringResource

private val DialogCornerRadius = 18.dp
private const val DialogWidthFraction = 0.8f
private const val DialogHeightFraction = 0.92f
private const val SidePanelWidthFraction = 0.5f

/** How far the dark-theme dialog color moves from the page background toward the surface color. */
private const val DarkDialogSurfaceShare = 0.7f

private fun Painter.scaledDown(factor: Float): Painter = object : Painter() {
    override val intrinsicSize: Size = this@scaledDown.intrinsicSize
    override fun DrawScope.onDraw() {
        scale(factor) {
            with(this@scaledDown) { draw(size) }
        }
    }
}

/** Slides a linked note in from the right edge of the right pane, or opens it as a center dialog. */
@Composable
fun SubNotePanel(
    noteId: String,
    onClose: () -> Unit,
    onExpand: (String) -> Unit,
    onPickImage: (onPathSelected: (String) -> Unit) -> Unit = {},
    onPickDocument: (onPathSelected: (String) -> Unit) -> Unit = {},
    onOpenFile: (filePath: String, mimeType: String) -> Unit = { _, _ -> },
    onTakePhoto: (onPathSelected: (String) -> Unit) -> Unit = {},
    onExportMarkdown: (MarkdownExport) -> Unit = {},
    onExportPdf: (fileName: String, title: String, blocks: List<NoteBlock>) -> Unit = { _, _, _ -> },
    openMode: SubNoteOpenMode = SubNoteOpenMode.SIDE_PANEL,
) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(noteId) { visible = true }

    var isExpanded by remember(noteId) { mutableStateOf(openMode == SubNoteOpenMode.FULL_RIGHT_PANEL) }

    val isDialogMode = openMode == SubNoteOpenMode.CENTER_DIALOG

    val animationDurationMillis = 200

    // 0 is the compact size and 1 fills the pane.
    val expandProgress by animateFloatAsState(
        targetValue = if (isExpanded) 1f else 0f,
        animationSpec = tween(durationMillis = animationDurationMillis, easing = FastOutSlowInEasing),
        label = "expandProgress"
    )
    val compactWidthFraction = if (isDialogMode) DialogWidthFraction else SidePanelWidthFraction
    val compactHeightFraction = if (isDialogMode) DialogHeightFraction else 1f
    val widthFraction = lerp(compactWidthFraction, 1f, expandProgress)
    val heightFraction = lerp(compactHeightFraction, 1f, expandProgress)

    // Side panel: keeps its width and slides in from the right edge, so the note never reflows mid-animation.
    val sideSlideProgress by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(durationMillis = animationDurationMillis, easing = FastOutSlowInEasing),
        label = "sideSlideProgress",
        finishedListener = { finishedValue -> if (!isDialogMode && finishedValue == 0f) onClose() }
    )

    // Center dialog: stays at its target size and instead scales + fades in/out,
    // so the note content underneath never has to reflow mid-animation.
    val dialogScale by animateFloatAsState(
        targetValue = if (visible) 1f else 0.94f,
        animationSpec = tween(durationMillis = animationDurationMillis, easing = FastOutSlowInEasing),
        label = "dialogScale"
    )
    val dialogAlpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(durationMillis = animationDurationMillis),
        label = "dialogAlpha",
        finishedListener = { finishedValue -> if (isDialogMode && finishedValue == 0f) onClose() }
    )

    val scrimAlpha by animateFloatAsState(
        targetValue = if (visible && !isExpanded) 0.3f else 0f,
        animationSpec = tween(durationMillis = animationDurationMillis),
        label = "scrimAlpha"
    )

    val dismiss: () -> Unit = {
        visible = false
    }

    val borderColor = emberrBorderColor
    val borderWidth = emberrBorderWidth
    val showsCloseArrows = !isDialogMode && !isExpanded

    val usesRaisedBackground = isDialogMode && LocalAppIsDark.current
    val baseColorScheme = MaterialTheme.colorScheme
    val panelColorScheme = remember(baseColorScheme, usesRaisedBackground) {
        if (usesRaisedBackground) {
            val raisedBackground = lerp(baseColorScheme.background, baseColorScheme.surface, DarkDialogSurfaceShare)
            baseColorScheme.copy(background = raisedBackground)
        } else {
            baseColorScheme
        }
    }

    Box(modifier = Modifier.fillMaxSize().clipToBounds()) {

        // Scrim — tap to close.
        if (scrimAlpha > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = scrimAlpha))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = dismiss
                    )
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth(widthFraction)
                .fillMaxHeight(heightFraction)
                .align(if (isDialogMode) Alignment.Center else Alignment.CenterEnd)
                .then(
                    if (isDialogMode) {
                        Modifier.graphicsLayer {
                            scaleX = dialogScale
                            scaleY = dialogScale
                            alpha = dialogAlpha
                            shape = RoundedCornerShape(DialogCornerRadius * (1f - expandProgress))
                            clip = true
                        }
                    } else {
                        Modifier.graphicsLayer {
                            translationX = size.width * (1f - sideSlideProgress)
                            clip = true
                        }
                    }
                )
                .drawWithContent {
                    drawContent()
                    val showsLeftBorder = !isDialogMode && expandProgress < 1f
                    if (showsLeftBorder) {
                        drawEdgesInside(borderColor, wholePixelLineWidth(borderWidth), left = true)
                    }
                }
        ) {
            var showInnerPanel by remember { mutableStateOf(false) }
            var innerPanelNoteId by remember { mutableStateOf<String?>(null) }
            val hazeState = remember { HazeState() }

            MaterialTheme(colorScheme = panelColorScheme) {
                val topBarContentColor = MaterialTheme.colorScheme.onSurface
                val topBarButtonHazeStyle = EmberrBlur.Regular

                CompositionLocalProvider(LocalDesktopSidebarToggle provides null) {
                    NoteScreen(
                        noteId = noteId,
                        onNavigateBack = dismiss,
                        backIcon = if (showsCloseArrows) painterResource(Res.drawable.arrows_right) else null,
                        backLabel = if (showsCloseArrows) stringResource(Res.string.common_close) else null,
                        onPickImage = onPickImage,
                        onTakePhoto = onTakePhoto,
                        onPickDocument = onPickDocument,
                        onOpenFile = onOpenFile,
                        onExportMarkdown = onExportMarkdown,
                        onExportPdf = onExportPdf,
                        externalHazeState = hazeState,
                        topBarContentColor = topBarContentColor,
                        topBarButtonHazeStyle = topBarButtonHazeStyle,
                        onNavigateToEditor = { nestedId ->
                            innerPanelNoteId = nestedId
                            showInnerPanel = true
                        }
                    )
                }

                if (showInnerPanel && innerPanelNoteId != null) {
                    SubNotePanel(
                        noteId = innerPanelNoteId!!,
                        onClose = { showInnerPanel = false; innerPanelNoteId = null },
                        onExpand = onExpand,
                        onPickImage = onPickImage,
                        onTakePhoto = onTakePhoto,
                        onPickDocument = onPickDocument,
                        onOpenFile = onOpenFile,
                        onExportMarkdown = onExportMarkdown,
                        onExportPdf = onExportPdf,
                        openMode = openMode,
                    )
                }

                EmberrTopHeaderBar(
                    modifier = Modifier.align(Alignment.TopStart),
                    showsSidebarToggle = false,
                    backIcon = (if (isExpanded) painterResource(Res.drawable.minimize_2) else painterResource(Res.drawable.maximize_2)).scaledDown(0.8f),
                    backContentDescription = if (isExpanded) stringResource(Res.string.note_collapse_panel) else stringResource(Res.string.note_expand_panel),
                    backTooltip = if (isExpanded) stringResource(Res.string.note_collapse_panel) else stringResource(Res.string.note_expand_panel),
                    backButtonTint = MaterialTheme.colorScheme.primary,
                    topEdgeFadeAlpha = 0f,
                    hazeState = hazeState,
                    applyStatusBarPadding = false,
                    contentPadding = PaddingValues(top = TopHeaderBarTopPadding, start = 74.dp),
                    onBackClick = { isExpanded = !isExpanded }
                )
            }
        }
    }
}
