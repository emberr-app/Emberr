package com.emberr.presentation.whatsnew

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.emberr.domain.icons.NoteIconValue
import com.emberr.domain.icons.PackIconWeight
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.home.note.CoverLinkField
import com.emberr.presentation.home.note.DesktopIconMenuWidth
import com.emberr.presentation.home.note.DesktopIconOptionsContent
import com.emberr.presentation.home.note.DesktopMenuItem
import com.emberr.presentation.home.note.FloatingCoverLinkBar
import com.emberr.presentation.home.note.FloatingUploadButton
import com.emberr.presentation.home.note.PhoneIconSheetBody
import com.emberr.presentation.home.note.PrebuiltCoverGrid
import com.emberr.presentation.shared.components.customEmberrShadow
import com.emberr.presentation.shared.components.emberrBorderWidth
import com.emberr.presentation.shared.components.emberrSoftBorderColor
import com.emberr.presentation.shared.components.orHighContrastLine
import com.emberr.presentation.shared.icons.NoteIconView
import com.emberr.ui.theme.LocalAppIsDark
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.image
import emberr.shared.generated.resources.note_cover_options
import emberr.shared.generated.resources.note_icon_options
import emberr.shared.generated.resources.note_upload_cover
import emberr.shared.generated.resources.whatsnew_preview_icons_text
import emberr.shared.generated.resources.whatsnew_preview_icons_title
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Duration.Companion.milliseconds

private const val PICKED_ICON_NAME = "Leaf"
private const val PICKED_COVER_PATH = "files/covers/gradient_forest.png"
private const val PICKED_COVER_INDEX = 15
private const val DESKTOP_COVERS_PER_ROW = 4
private const val MOBILE_COVERS_PER_ROW = 2
private const val SCRIM_ALPHA = 0.32f
private val PreviewMenuShape = RoundedCornerShape(18.dp)
private val PreviewSheetShape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)
private val PreviewCoverCellShapeRadius = 10.dp
private val PreviewCoverCellGap = 8.dp
private val PickRingWidth = 2.dp
private val PickRingOutset = 2.dp
private val DesktopCoverHeight = 150.dp
private val MobileCoverHeight = 130.dp
private val HeaderHeightWithIconOnly = 104.dp
private val HeaderHeightWithNothing = 64.dp
private val NoteIconSize = 58.dp
private val NoteIconOverlap = 36.dp
private val MobileSheetBodyHeight = 248.dp
private val MobileSheetBarSpace = 78.dp
private val MobileSheetSidePadding = 20.dp
private val DesktopMenuTopPadding = 60.dp
private val MenuGrowsFromTopEnd = TransformOrigin(pivotFractionX = 1f, pivotFractionY = 0f)

@Composable
internal fun NoteIconsUpdatePreview() {
    val pickedIcon = remember { NoteIconValue.PackIcon(PICKED_ICON_NAME, PackIconWeight.OUTLINE).savedText }
    var isIconMenuOpen by remember { mutableStateOf(false) }
    var highlightedIcon by remember { mutableStateOf<String?>(null) }
    var noteIcon by remember { mutableStateOf<String?>(null) }
    var isCoverMenuOpen by remember { mutableStateOf(false) }
    var isCoverRingShown by remember { mutableStateOf(false) }
    var noteCover by remember { mutableStateOf<String?>(null) }
    val contentAlpha = remember { Animatable(0f) }
    val coverScrollState = rememberScrollState()

    LaunchedEffect(Unit) {
        while (true) {
            isIconMenuOpen = false
            highlightedIcon = null
            noteIcon = null
            isCoverMenuOpen = false
            isCoverRingShown = false
            noteCover = null
            coverScrollState.scrollTo(0)
            contentAlpha.animateTo(1f, tween(350))
            delay(800.milliseconds)
            isIconMenuOpen = true
            delay(1400.milliseconds)
            highlightedIcon = pickedIcon
            delay(450.milliseconds)
            noteIcon = pickedIcon
            isIconMenuOpen = false
            delay(1200.milliseconds)
            isCoverMenuOpen = true
            delay(800.milliseconds)
            if (!isDesktopPlatform) {
                coverScrollState.animateScrollTo(coverScrollState.maxValue, tween(900))
                delay(300.milliseconds)
            } else {
                delay(600.milliseconds)
            }
            isCoverRingShown = true
            delay(450.milliseconds)
            noteCover = PICKED_COVER_PATH
            isCoverMenuOpen = false
            delay(2600.milliseconds)
            contentAlpha.animateTo(0f, tween(350))
        }
    }

    UpdatePreviewFrame {
        Box(modifier = Modifier.fillMaxSize().graphicsLayer { alpha = contentAlpha.value }) {
            PreviewNoteHeader(noteIcon = noteIcon, coverPath = noteCover)
            UpdatePreviewNoteTopButtons(
                modifier = Modifier
                    .padding(top = UpdatePreviewNoteTopPadding)
                    .padding(horizontal = 16.dp)
            )
            if (isDesktopPlatform) {
                DesktopPickerMenus(
                    isIconMenuOpen = isIconMenuOpen,
                    highlightedIcon = highlightedIcon,
                    isCoverMenuOpen = isCoverMenuOpen,
                    isCoverRingShown = isCoverRingShown,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = DesktopMenuTopPadding, end = 16.dp)
                )
            } else {
                MobilePickerSheets(
                    isIconSheetOpen = isIconMenuOpen,
                    highlightedIcon = highlightedIcon,
                    isCoverSheetOpen = isCoverMenuOpen,
                    isCoverRingShown = isCoverRingShown,
                    coverScrollState = coverScrollState
                )
            }
        }
    }
}

@Composable
private fun PreviewNoteHeader(noteIcon: String?, coverPath: String?) {
    val coverHeight = if (isDesktopPlatform) DesktopCoverHeight else MobileCoverHeight
    val headerHeight by animateDpAsState(
        targetValue = when {
            coverPath != null -> coverHeight
            noteIcon != null -> HeaderHeightWithIconOnly
            else -> HeaderHeightWithNothing
        },
        animationSpec = tween(450),
        label = "note_icons_preview_header_height"
    )
    val titleTopPadding by animateDpAsState(
        targetValue = if (noteIcon != null) 48.dp else 16.dp,
        animationSpec = tween(450),
        label = "note_icons_preview_title_top_padding"
    )
    val iconAlpha by animateFloatAsState(
        targetValue = if (noteIcon != null) 1f else 0f,
        animationSpec = tween(350),
        label = "note_icons_preview_icon_alpha"
    )
    val coverAlpha by animateFloatAsState(
        targetValue = if (coverPath != null) 1f else 0f,
        animationSpec = tween(450),
        label = "note_icons_preview_cover_alpha"
    )
    val sidePadding = if (isDesktopPlatform) 35.dp else 19.dp
    val titleStyle = MaterialTheme.typography.titleLarge.let {
        it.copy(fontSize = it.fontSize * 1.5f, lineHeight = it.lineHeight * 1.2f)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Box(modifier = Modifier.fillMaxWidth().height(headerHeight)) {
            if (coverPath != null) {
                AsyncImage(
                    model = remember(coverPath) { Res.getUri(coverPath) },
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize().graphicsLayer { alpha = coverAlpha }
                )
            }
            if (noteIcon != null) {
                Box(
                    contentAlignment = Alignment.CenterStart,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = if (isDesktopPlatform) 30.dp else 17.dp)
                        .graphicsLayer {
                            translationY = NoteIconOverlap.toPx()
                            alpha = iconAlpha
                        }
                        .height(80.dp)
                ) {
                    NoteIconView(savedIcon = noteIcon, iconSize = NoteIconSize, modifier = Modifier.padding(bottom = 4.dp)) {}
                }
            }
        }
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = sidePadding)) {
            Spacer(modifier = Modifier.height(titleTopPadding))
            Text(
                text = stringResource(Res.string.whatsnew_preview_icons_title),
                style = titleStyle,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = stringResource(Res.string.whatsnew_preview_icons_text),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
        }
    }
}

@Composable
private fun DesktopPickerMenus(
    isIconMenuOpen: Boolean,
    highlightedIcon: String?,
    isCoverMenuOpen: Boolean,
    isCoverRingShown: Boolean,
    modifier: Modifier = Modifier
) {
    var iconMenuHeightPx by remember { mutableIntStateOf(0) }
    val iconMenuHeight = with(LocalDensity.current) { iconMenuHeightPx.toDp() }

    Box(modifier = modifier) {
        PreviewMenuPopIn(isShown = isIconMenuOpen) {
            PreviewMenuCard(width = DesktopIconMenuWidth) {
                Column(
                    modifier = Modifier
                        .then(
                            if (highlightedIcon != null && iconMenuHeightPx > 0) {
                                Modifier.height(iconMenuHeight)
                            } else {
                                Modifier.onSizeChanged { size -> iconMenuHeightPx = size.height }
                            }
                        )
                        .clipToBounds()
                ) {
                    DesktopIconOptionsContent(
                        noteIcon = highlightedIcon,
                        onIconPicked = {},
                        onUploadIcon = {},
                        onRemoveIcon = {},
                        onDismiss = {}
                    )
                }
            }
        }
        PreviewMenuPopIn(isShown = isCoverMenuOpen) {
            PreviewMenuCard(width = DesktopIconMenuWidth) {
                CoverGridWithPickRing(
                    coversPerRow = DESKTOP_COVERS_PER_ROW,
                    isRingShown = isCoverRingShown,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                )
                CoverLinkField(
                    coverLinkFetch = null,
                    onCoverLinkSubmitted = {},
                    onCoverLinkApplied = {},
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                )
                DesktopMenuItem(painterResource(Res.drawable.image), stringResource(Res.string.note_upload_cover)) {}
            }
        }
    }
}

@Composable
private fun PreviewMenuPopIn(isShown: Boolean, content: @Composable () -> Unit) {
    AnimatedVisibility(
        visible = isShown,
        enter = fadeIn(tween(160)) + scaleIn(tween(160), initialScale = 0.96f, transformOrigin = MenuGrowsFromTopEnd),
        exit = fadeOut(tween(160)) + scaleOut(tween(160), targetScale = 0.96f, transformOrigin = MenuGrowsFromTopEnd)
    ) {
        content()
    }
}

@Composable
private fun PreviewMenuCard(width: Dp, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .width(width)
            .customEmberrShadow(PreviewMenuShape)
            .clip(PreviewMenuShape)
            .background(MaterialTheme.colorScheme.surface)
            .border(emberrBorderWidth, emberrSoftBorderColor, PreviewMenuShape)
            .padding(horizontal = 6.dp, vertical = 4.dp),
        content = content
    )
}

@Composable
private fun MobilePickerSheets(
    isIconSheetOpen: Boolean,
    highlightedIcon: String?,
    isCoverSheetOpen: Boolean,
    isCoverRingShown: Boolean,
    coverScrollState: ScrollState
) {
    val scrimAlpha by animateFloatAsState(
        targetValue = if (isIconSheetOpen || isCoverSheetOpen) SCRIM_ALPHA else 0f,
        animationSpec = tween(300),
        label = "note_icons_preview_scrim"
    )

    Box(modifier = Modifier.fillMaxSize().consumeWindowInsets(WindowInsets.navigationBars)) {
        Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = scrimAlpha)))
        PreviewSheetSlideIn(isShown = isIconSheetOpen, modifier = Modifier.align(Alignment.BottomCenter)) {
            PreviewSheetCard(title = stringResource(Res.string.note_icon_options)) {
                Box(modifier = Modifier.fillMaxWidth().height(MobileSheetBodyHeight)) {
                    PhoneIconSheetBody(
                        currentIcon = highlightedIcon,
                        onPackIconPicked = {},
                        onEmojiClick = {},
                        onUploadClick = {}
                    )
                }
            }
        }
        PreviewSheetSlideIn(isShown = isCoverSheetOpen, modifier = Modifier.align(Alignment.BottomCenter)) {
            PreviewSheetCard(title = stringResource(Res.string.note_cover_options)) {
                MobileCoverSheetBody(isCoverRingShown = isCoverRingShown, coverScrollState = coverScrollState)
            }
        }
    }
}

@Composable
private fun PreviewSheetSlideIn(isShown: Boolean, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    AnimatedVisibility(
        visible = isShown,
        enter = slideInVertically(tween(320)) { fullHeight -> fullHeight } + fadeIn(tween(200)),
        exit = slideOutVertically(tween(280)) { fullHeight -> fullHeight } + fadeOut(tween(280)),
        modifier = modifier
    ) {
        content()
    }
}

@Composable
private fun PreviewSheetCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    val sheetColor = if (LocalAppIsDark.current) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.background

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(PreviewSheetShape)
            .background(sheetColor)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(start = MobileSheetSidePadding, top = 28.dp, end = MobileSheetSidePadding, bottom = 20.dp)
        )
        HorizontalDivider(
            modifier = Modifier.padding(horizontal = MobileSheetSidePadding).padding(bottom = 12.dp),
            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f).orHighContrastLine()
        )
        content()
    }
}

@Composable
private fun MobileCoverSheetBody(isCoverRingShown: Boolean, coverScrollState: ScrollState) {
    val gridHazeState = remember { HazeState() }

    Box(modifier = Modifier.fillMaxWidth().height(MobileSheetBodyHeight)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .hazeSource(gridHazeState)
                .verticalScroll(coverScrollState)
                .padding(top = 8.dp, bottom = MobileSheetBarSpace)
        ) {
            CoverGridWithPickRing(
                coversPerRow = MOBILE_COVERS_PER_ROW,
                isRingShown = isCoverRingShown,
                modifier = Modifier.padding(horizontal = MobileSheetSidePadding, vertical = 8.dp)
            )
        }
        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = MobileSheetSidePadding, vertical = 14.dp)
        ) {
            FloatingCoverLinkBar(
                coverLinkFetch = null,
                onCoverLinkSubmitted = {},
                onCoverLinkApplied = {},
                hazeState = gridHazeState,
                modifier = Modifier.weight(1f)
            )
            FloatingUploadButton(hazeState = gridHazeState, onClick = {})
        }
    }
}

@Composable
private fun CoverGridWithPickRing(coversPerRow: Int, isRingShown: Boolean, modifier: Modifier = Modifier) {
    val ringColor = MaterialTheme.colorScheme.primary
    val ringAlpha by animateFloatAsState(
        targetValue = if (isRingShown) 1f else 0f,
        animationSpec = tween(200),
        label = "note_icons_preview_cover_ring"
    )

    PrebuiltCoverGrid(
        coversPerRow = coversPerRow,
        onCoverPicked = {},
        modifier = modifier.drawWithContent {
            drawContent()
            if (ringAlpha > 0f) {
                val gap = PreviewCoverCellGap.toPx()
                val cellWidth = (size.width - gap * (coversPerRow - 1)) / coversPerRow
                val cellHeight = cellWidth / 2f
                val column = PICKED_COVER_INDEX % coversPerRow
                val row = PICKED_COVER_INDEX / coversPerRow
                val cell = Rect(
                    offset = Offset(column * (cellWidth + gap), row * (cellHeight + gap)),
                    size = Size(cellWidth, cellHeight)
                ).inflate(PickRingOutset.toPx())
                drawRoundRect(
                    color = ringColor,
                    topLeft = cell.topLeft,
                    size = cell.size,
                    cornerRadius = CornerRadius(PreviewCoverCellShapeRadius.toPx()),
                    alpha = ringAlpha,
                    style = Stroke(width = PickRingWidth.toPx())
                )
            }
        }
    )
}
