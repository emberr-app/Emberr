// Desktop panel that shows a linked note beside the open note or in a full-window dialog.
package com.emberr.presentation.home.note

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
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
import com.emberr.presentation.shared.components.layout.AboveWindow
import com.emberr.presentation.shared.components.layout.EmberrTopHeaderBar
import com.emberr.presentation.shared.components.layout.LocalIsTitleShownInTab
import com.emberr.presentation.shared.components.layout.TabScreenHeaderTopPadding
import com.emberr.presentation.shared.components.layout.TopHeaderBarTopPadding
import com.emberr.presentation.shared.components.dialogs.EmberrWindowDialog
import com.emberr.presentation.shared.components.dialogs.OverlayDimAlpha
import com.emberr.presentation.shared.components.dialogs.rememberLiftedSurfaceColorScheme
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

private const val SidePanelWidthFraction = 0.5f
private const val SubNotePanelAnimationMillis = 200

private fun Painter.scaledDown(factor: Float): Painter = object : Painter() {
    override val intrinsicSize: Size = this@scaledDown.intrinsicSize
    override fun DrawScope.onDraw() {
        scale(factor) {
            with(this@scaledDown) { draw(size) }
        }
    }
}

/** Slides a linked note in from the right edge of the right pane, or opens it in a dialog above the whole window. */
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
    var visible by rememberSaveable { mutableStateOf(false) }
    // Starts the open animation once the panel is on screen.
    LaunchedEffect(noteId) { visible = true }

    var isExpanded by rememberSaveable(noteId) { mutableStateOf(openMode == SubNoteOpenMode.FULL_RIGHT_PANEL) }

    val isDialogMode = openMode == SubNoteOpenMode.CENTER_DIALOG

    // 0 is the compact size and 1 fills the pane or the window.
    val expandProgress by animateFloatAsState(
        targetValue = if (isExpanded) 1f else 0f,
        animationSpec = tween(durationMillis = SubNotePanelAnimationMillis, easing = FastOutSlowInEasing),
        label = "expandProgress"
    )

    val dismiss: () -> Unit = {
        visible = false
    }

    val noteContent: @Composable BoxScope.() -> Unit = {
        SubNotePanelContent(
            noteId = noteId,
            isExpanded = isExpanded,
            showsCloseArrows = !isDialogMode && !isExpanded,
            onToggleExpanded = { isExpanded = !isExpanded },
            onDismiss = dismiss,
            onExpand = onExpand,
            onPickImage = onPickImage,
            onTakePhoto = onTakePhoto,
            onPickDocument = onPickDocument,
            onOpenFile = onOpenFile,
            onExportMarkdown = onExportMarkdown,
            onExportPdf = onExportPdf,
            openMode = openMode
        )
    }

    if (isDialogMode) {
        AboveWindow {
            EmberrWindowDialog(
                isOpen = visible,
                onDismissRequest = dismiss,
                expandProgress = expandProgress,
                onClosed = onClose
            ) {
                MaterialTheme(colorScheme = rememberLiftedSurfaceColorScheme()) {
                    noteContent()
                }
            }
        }
    } else {
        SideSubNotePanelFrame(
            isVisible = visible,
            isExpanded = isExpanded,
            expandProgress = expandProgress,
            onDismiss = dismiss,
            onClosed = onClose,
            content = noteContent
        )
    }
}

/** Dims the pane and slides the panel in from its right edge; expandProgress 1 grows it to fill the pane. */
@Composable
private fun SideSubNotePanelFrame(
    isVisible: Boolean,
    isExpanded: Boolean,
    expandProgress: Float,
    onDismiss: () -> Unit,
    onClosed: () -> Unit,
    content: @Composable BoxScope.() -> Unit
) {
    // Keeps its width and slides in from the right edge, so the note never reflows mid-animation.
    val slideProgress by animateFloatAsState(
        targetValue = if (isVisible) 1f else 0f,
        animationSpec = tween(durationMillis = SubNotePanelAnimationMillis, easing = FastOutSlowInEasing),
        label = "sideSlideProgress",
        finishedListener = { finishedValue -> if (finishedValue == 0f) onClosed() }
    )
    val scrimAlpha by animateFloatAsState(
        targetValue = if (isVisible && !isExpanded) OverlayDimAlpha else 0f,
        animationSpec = tween(durationMillis = SubNotePanelAnimationMillis),
        label = "scrimAlpha"
    )
    val borderColor = emberrBorderColor
    val borderWidth = emberrBorderWidth

    Box(modifier = Modifier.fillMaxSize().clipToBounds()) {
        if (scrimAlpha > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = scrimAlpha))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismiss
                    )
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth(lerp(SidePanelWidthFraction, 1f, expandProgress))
                .fillMaxHeight()
                .align(Alignment.CenterEnd)
                .graphicsLayer {
                    translationX = size.width * (1f - slideProgress)
                    clip = true
                }
                .drawWithContent {
                    drawContent()
                    val showsLeftBorder = expandProgress < 1f
                    if (showsLeftBorder) {
                        drawEdgesInside(borderColor, wholePixelLineWidth(borderWidth), left = true)
                    }
                },
            content = content
        )
    }
}

/** The linked note itself, its nested linked note, and the expand button above its top bar. */
@Composable
private fun BoxScope.SubNotePanelContent(
    noteId: String,
    isExpanded: Boolean,
    showsCloseArrows: Boolean,
    onToggleExpanded: () -> Unit,
    onDismiss: () -> Unit,
    onExpand: (String) -> Unit,
    onPickImage: (onPathSelected: (String) -> Unit) -> Unit,
    onTakePhoto: (onPathSelected: (String) -> Unit) -> Unit,
    onPickDocument: (onPathSelected: (String) -> Unit) -> Unit,
    onOpenFile: (filePath: String, mimeType: String) -> Unit,
    onExportMarkdown: (MarkdownExport) -> Unit,
    onExportPdf: (fileName: String, title: String, blocks: List<NoteBlock>) -> Unit,
    openMode: SubNoteOpenMode
) {
    var showInnerPanel by rememberSaveable { mutableStateOf(false) }
    var innerPanelNoteId by rememberSaveable { mutableStateOf<String?>(null) }
    val hazeState = remember { HazeState() }

    val topBarContentColor = MaterialTheme.colorScheme.onSurface
    val topBarButtonHazeStyle = EmberrBlur.Regular
    val headerTopPadding = if (openMode == SubNoteOpenMode.CENTER_DIALOG) TopHeaderBarTopPadding else TabScreenHeaderTopPadding

    CompositionLocalProvider(LocalIsTitleShownInTab provides false) {
        NoteScreen(
            noteId = noteId,
            headerTopPadding = headerTopPadding,
            onNavigateBack = onDismiss,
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
        backIcon = (if (isExpanded) painterResource(Res.drawable.minimize_2) else painterResource(Res.drawable.maximize_2)).scaledDown(0.8f),
        backContentDescription = if (isExpanded) stringResource(Res.string.note_collapse_panel) else stringResource(Res.string.note_expand_panel),
        backTooltip = if (isExpanded) stringResource(Res.string.note_collapse_panel) else stringResource(Res.string.note_expand_panel),
        backButtonTint = MaterialTheme.colorScheme.primary,
        topEdgeFadeAlpha = 0f,
        hazeState = hazeState,
        applyStatusBarPadding = false,
        contentPadding = PaddingValues(top = headerTopPadding, start = 74.dp),
        onBackClick = onToggleExpanded
    )
}
