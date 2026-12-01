package com.emberr.presentation.whatsnew

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import com.emberr.domain.util.system.appVersionName
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.shared.components.EmberrBlur
import com.emberr.presentation.shared.components.EmberrPeekingLogo
import com.emberr.presentation.shared.components.EmberrTopHeaderBar
import com.emberr.presentation.shared.components.IconTooltipPosition
import com.emberr.presentation.shared.components.LocalDialogWindowTitleBar
import com.emberr.presentation.shared.components.TopBarIconButton
import com.emberr.presentation.shared.components.TopHeaderTitlePlacement
import com.emberr.presentation.shared.components.textWithBoldMarkedParts
import com.emberr.presentation.shared.components.customEmberrShadow
import com.emberr.presentation.shared.components.desktopDialogSize
import com.emberr.presentation.shared.components.emberrBlur
import com.emberr.presentation.shared.components.emberrBorder
import com.emberr.presentation.shared.components.fullScreenDialogProperties
import com.emberr.presentation.shared.components.mobileDialogSize
import com.emberr.presentation.shared.components.topHeaderBarPadding
import com.emberr.presentation.shared.editor.components.FullScreenImageScreen
import com.emberr.ui.theme.LocalAppIsDark
import com.emberr.ui.theme.PaperTextureBox
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeSource
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.check
import emberr.shared.generated.resources.chevron_left
import emberr.shared.generated.resources.chevron_right
import emberr.shared.generated.resources.square_arrow_out_up_right
import emberr.shared.generated.resources.x
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.painterResource
import kotlin.time.Duration.Companion.milliseconds
import emberr.shared.generated.resources.common_close
import emberr.shared.generated.resources.common_back
import emberr.shared.generated.resources.whatsnew_new
import emberr.shared.generated.resources.whatsnew_next
import emberr.shared.generated.resources.whatsnew_see_you_later
import emberr.shared.generated.resources.whatsnew_done
import emberr.shared.generated.resources.whatsnew_title
import emberr.shared.generated.resources.whatsnew_version
import emberr.shared.generated.resources.whatsnew_whats_new_question
import org.jetbrains.compose.resources.stringResource

private val UpdatePeekLogoSize = 56.dp
private val UpdatePeekVisibleHeight = 32.dp
private val UpdatePeekDelayAfterLaunch = 800.milliseconds
private val UpdatePeekGoodbyeDuration = 1500.milliseconds
private val UpdatePillGrowsFromBottom = TransformOrigin(pivotFractionX = 0.5f, pivotFractionY = 1f)
private val UpdateDialogShape = RoundedCornerShape(22.dp)
private val UpdateDialogPadding = 24.dp
private val UpdateDialogHeaderBlurHeight = 110.dp
private val UpdateDialogHeaderGradientHeight = 130.dp
private val UpdateScreenshotShape = RoundedCornerShape(12.dp)
private val DesktopSectionListWidth = 230.dp
private val UpdateSectionListItemShape = RoundedCornerShape(10.dp)
private val UpdateTourBottomPadding = 96.dp
private const val UPDATE_FLOATING_BUTTON_TINT_ALPHA = 0.65f
private const val MOBILE_PREVIEW_SHARE_OF_PAGE_HEIGHT = 0.55f
private const val UPDATE_NEW_LABEL_SEPARATOR = "  ·  "
private val UpdateScreenshotWidthToHeightRatio = if (isDesktopPlatform) 1834f / 1019f else 407f / 858f
private val UpdateScreenshotMaxHeight = if (isDesktopPlatform) 400.dp else 360.dp

@Composable
fun EmberrUpdatePeek(
    isDue: Boolean,
    canShow: Boolean,
    hazeState: HazeState?,
    modifier: Modifier = Modifier,
    onPeekingChange: (Boolean) -> Unit = {}
) {
    var hasWaitedAfterLaunch by remember { mutableStateOf(false) }
    var isDialogOpen by remember { mutableStateOf(false) }
    var isSayingGoodbye by remember { mutableStateOf(false) }
    var isGone by remember { mutableStateOf(false) }

    LaunchedEffect(isDue) {
        if (isDue) {
            delay(UpdatePeekDelayAfterLaunch)
            hasWaitedAfterLaunch = true
        }
    }

    LaunchedEffect(isSayingGoodbye) {
        if (isSayingGoodbye) {
            delay(UpdatePeekGoodbyeDuration)
            isGone = true
        }
    }

    val isPeeking = isDue && hasWaitedAfterLaunch && canShow && !isGone

    LaunchedEffect(isPeeking) {
        onPeekingChange(isPeeking)
    }

    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        AnimatedVisibility(
            visible = isPeeking,
            enter = fadeIn(tween(250, delayMillis = 300)) + scaleIn(
                animationSpec = tween(250, delayMillis = 300, easing = FastOutSlowInEasing),
                initialScale = 0.8f,
                transformOrigin = UpdatePillGrowsFromBottom
            ),
            exit = fadeOut(tween(300)) + scaleOut(
                animationSpec = tween(300),
                targetScale = 0.8f,
                transformOrigin = UpdatePillGrowsFromBottom
            )
        ) {
            UpdatePeekPill(
                label = stringResource(if (isSayingGoodbye) Res.string.whatsnew_see_you_later else Res.string.whatsnew_whats_new_question),
                hazeState = hazeState,
                isClickable = !isSayingGoodbye,
                onClick = { isDialogOpen = true }
            )
        }

        Spacer(Modifier.height(6.dp))

        PeekingLogo(isPeeking = isPeeking)
    }

    if (isDialogOpen) {
        EmberrUpdateDialog(
            onDismissRequest = {
                isDialogOpen = false
                isSayingGoodbye = true
            }
        )
    }
}

@Composable
private fun PeekingLogo(isPeeking: Boolean) {
    Box(
        modifier = Modifier
            .size(width = UpdatePeekLogoSize, height = UpdatePeekVisibleHeight)
            .clipToBounds()
    ) {
        AnimatedVisibility(
            visible = isPeeking,
            modifier = Modifier.wrapContentHeight(align = Alignment.Top, unbounded = true),
            enter = slideInVertically(tween(450, easing = FastOutSlowInEasing)) { fullHeight -> fullHeight },
            exit = slideOutVertically(tween(800, easing = FastOutSlowInEasing)) { fullHeight -> fullHeight }
        ) {
            EmberrPeekingLogo(modifier = Modifier.size(UpdatePeekLogoSize))
        }
    }
}

@Composable
private fun UpdatePeekPill(
    label: String,
    hazeState: HazeState?,
    isClickable: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .emberrBorder(CircleShape)
            .customEmberrShadow(CircleShape)
            .clip(CircleShape)
            .emberrBlur(hazeState, EmberrBlur.Regular)
            .clickable(enabled = isClickable, onClick = onClick)
    ) {
        AnimatedContent(
            targetState = label,
            transitionSpec = { fadeIn(tween(220, delayMillis = 90)) togetherWith fadeOut(tween(90)) },
            label = "update-peek-pill-label"
        ) { visibleLabel ->
            Text(
                text = visibleLabel,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
            )
        }
    }
}

@Composable
fun EmberrUpdateDialog(onDismissRequest: () -> Unit) {
    val dialogColor = if (LocalAppIsDark.current) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.background
    val dialogWindowTitleBar = LocalDialogWindowTitleBar.current

    Dialog(
        onDismissRequest = onDismissRequest,
        properties = fullScreenDialogProperties()
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismissRequest
                ),
            contentAlignment = Alignment.Center
        ) {
            dialogWindowTitleBar?.invoke()
            PaperTextureBox(
                modifier = Modifier
                    .then(
                        if (isDesktopPlatform) {
                            Modifier.desktopDialogSize()
                        } else {
                            Modifier
                                .mobileDialogSize()
                                .safeDrawingPadding()
                        }
                    )
                    .clip(UpdateDialogShape)
                    .background(dialogColor)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
            ) {
                UpdateTour(dialogColor = dialogColor, onClose = onDismissRequest)
            }
        }
    }
}

@Composable
private fun UpdateTour(dialogColor: Color, onClose: () -> Unit) {
    val lastIndex = CurrentUpdateNotes.lastIndex
    val dialogHazeState = remember { HazeState() }
    val sectionScrollStates = remember { List(CurrentUpdateNotes.size) { ScrollState(initial = 0) } }
    val sectionListScrollState = rememberScrollState()
    val pagerState = rememberPagerState { CurrentUpdateNotes.size }
    val coroutineScope = rememberCoroutineScope()
    var desktopSelectedIndex by remember { mutableIntStateOf(0) }
    val currentIndex = if (isDesktopPlatform) desktopSelectedIndex else pagerState.currentPage
    var headerHeightPx by remember { mutableFloatStateOf(0f) }
    val headerHeight = with(LocalDensity.current) { headerHeightPx.toDp() }
    val headerFadeAlpha by remember(currentIndex) {
        derivedStateOf {
            val isScrolled = sectionScrollStates[currentIndex].value > 0 || (isDesktopPlatform && sectionListScrollState.value > 0)
            if (isScrolled) 1f else 0f
        }
    }
    val headerBlurStyle = EmberrBlur.Regular.copy(
        backgroundColor = dialogColor,
        tints = listOf(HazeTint(dialogColor.copy(alpha = 0.45f))),
        fallbackTint = HazeTint(dialogColor)
    )
    val contentPadding = PaddingValues(top = headerHeight + 16.dp, bottom = UpdateTourBottomPadding)

    fun showSection(index: Int) {
        val clampedIndex = index.coerceIn(0, lastIndex)
        if (isDesktopPlatform) {
            desktopSelectedIndex = clampedIndex
        } else {
            coroutineScope.launch { pagerState.animateScrollToPage(clampedIndex) }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .hazeSource(state = dialogHazeState)
        ) {
            if (isDesktopPlatform) {
                DesktopUpdateTour(
                    selectedIndex = desktopSelectedIndex,
                    onSelect = ::showSection,
                    sectionScrollStates = sectionScrollStates,
                    sectionListScrollState = sectionListScrollState,
                    contentPadding = contentPadding
                )
            } else {
                MobileUpdateTour(
                    pagerState = pagerState,
                    sectionScrollStates = sectionScrollStates,
                    contentPadding = contentPadding
                )
            }
        }

        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .onGloballyPositioned { coordinates -> headerHeightPx = coordinates.size.height.toFloat() }
        ) {
            EmberrTopHeaderBar(
                titlePlacement = TopHeaderTitlePlacement.Start,
                showBackButton = false,
                reserveBackButtonSpace = false,
                showsSidebarToggle = false,
                topEdgeFadeAlpha = headerFadeAlpha,
                topEdgeColor = dialogColor,
                topEdgeBlurHeight = UpdateDialogHeaderBlurHeight,
                topEdgeGradientHeight = UpdateDialogHeaderGradientHeight,
                flatFadeHeight = headerHeight + 4.dp,
                hazeState = dialogHazeState,
                hazeStyle = headerBlurStyle,
                applyStatusBarPadding = false,
                contentPadding = topHeaderBarPadding(
                    top = UpdateDialogPadding,
                    horizontal = UpdateDialogPadding,
                    bottom = 8.dp
                ),
                leadingContent = {
                    Column {
                        Text(
                            text = stringResource(Res.string.whatsnew_title),
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        appVersionName?.let { version ->
                            Text(
                                text = stringResource(Res.string.whatsnew_version, version),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.outline
                            )
                        }
                    }
                },
                actions = {
                    TopBarIconButton(
                        icon = painterResource(Res.drawable.x),
                        contentDescription = stringResource(Res.string.common_close),
                        bgColor = Color.Transparent,
                        tint = MaterialTheme.colorScheme.primary,
                        hazeState = dialogHazeState,
                        hazeStyle = updateFloatingButtonBlurStyle(),
                        tooltip = stringResource(Res.string.common_close),
                        onClick = onClose
                    )
                }
            )
        }

        UpdateTourArrows(
            currentIndex = currentIndex,
            lastIndex = lastIndex,
            hazeState = dialogHazeState,
            onBack = { showSection(currentIndex - 1) },
            onNext = { if (currentIndex == lastIndex) onClose() else showSection(currentIndex + 1) },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(UpdateDialogPadding)
        )
    }
}

@Composable
private fun updateFloatingButtonBlurStyle(): HazeStyle =
    EmberrBlur.headerFadeTint(fadeProgress = 1f, fullTintAlpha = UPDATE_FLOATING_BUTTON_TINT_ALPHA)

@Composable
private fun UpdateTourArrows(
    currentIndex: Int,
    lastIndex: Int,
    hazeState: HazeState,
    onBack: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isLastSection = currentIndex == lastIndex
    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        AnimatedVisibility(
            visible = currentIndex > 0,
            enter = fadeIn(tween(180)) + scaleIn(tween(180), initialScale = 0.8f),
            exit = fadeOut(tween(140)) + scaleOut(tween(140), targetScale = 0.8f)
        ) {
            TopBarIconButton(
                icon = painterResource(Res.drawable.chevron_left),
                contentDescription = stringResource(Res.string.common_back),
                bgColor = Color.Transparent,
                tint = MaterialTheme.colorScheme.primary,
                hazeState = hazeState,
                hazeStyle = updateFloatingButtonBlurStyle(),
                tooltip = stringResource(Res.string.common_back),
                tooltipPosition = IconTooltipPosition.Above,
                onClick = onBack
            )
        }
        TopBarIconButton(
            icon = painterResource(if (isLastSection) Res.drawable.check else Res.drawable.chevron_right),
            contentDescription = stringResource(if (isLastSection) Res.string.whatsnew_done else Res.string.whatsnew_next),
            bgColor = Color.Transparent,
            tint = MaterialTheme.colorScheme.primary,
            hazeState = hazeState,
            hazeStyle = updateFloatingButtonBlurStyle(),
            tooltip = stringResource(if (isLastSection) Res.string.whatsnew_done else Res.string.whatsnew_next),
            tooltipPosition = IconTooltipPosition.Above,
            onClick = onNext
        )
    }
}

@Composable
private fun DesktopUpdateTour(
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    sectionScrollStates: List<ScrollState>,
    sectionListScrollState: ScrollState,
    contentPadding: PaddingValues
) {
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) { focusRequester.requestFocus() }

    Row(
        modifier = Modifier
            .fillMaxSize()
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (event.key) {
                    Key.DirectionDown, Key.DirectionRight -> {
                        onSelect(selectedIndex + 1)
                        true
                    }
                    Key.DirectionUp, Key.DirectionLeft -> {
                        onSelect(selectedIndex - 1)
                        true
                    }
                    else -> false
                }
            }
            .focusRequester(focusRequester)
            .focusable()
            .padding(start = 12.dp, end = UpdateDialogPadding)
    ) {
        UpdateSectionList(
            selectedIndex = selectedIndex,
            onSelect = onSelect,
            scrollState = sectionListScrollState,
            contentPadding = contentPadding,
            modifier = Modifier
                .width(DesktopSectionListWidth)
                .fillMaxHeight()
        )
        Spacer(modifier = Modifier.width(20.dp))
        AnimatedContent(
            targetState = selectedIndex,
            transitionSpec = { fadeIn(tween(220, delayMillis = 60)) togetherWith fadeOut(tween(120)) },
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
            label = "update-tour-section"
        ) { index ->
            UpdateNotesSectionView(
                section = CurrentUpdateNotes[index],
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(sectionScrollStates[index])
                    .padding(contentPadding)
            )
        }
    }
}

@Composable
private fun UpdateSectionList(
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    scrollState: ScrollState,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .verticalScroll(scrollState)
            .padding(contentPadding),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        CurrentUpdateNotes.forEachIndexed { index, section ->
            val isSelected = index == selectedIndex
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(UpdateSectionListItemShape)
                    .background(if (isSelected) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.07f) else Color.Transparent)
                    .clickable { onSelect(index) }
                    .padding(horizontal = 12.dp, vertical = 9.dp)
            ) {
                Text(
                    text = stringResource(section.heading),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (isSelected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (section.isNew) {
                    Box(
                        modifier = Modifier
                            .size(5.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.outline)
                    )
                }
            }
        }
    }
}

@Composable
private fun MobileUpdateTour(
    pagerState: PagerState,
    sectionScrollStates: List<ScrollState>,
    contentPadding: PaddingValues
) {
    HorizontalPager(
        state = pagerState,
        pageSpacing = UpdateDialogPadding,
        verticalAlignment = Alignment.Top,
        modifier = Modifier.fillMaxSize()
    ) { page ->
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val previewMaxWidth = maxHeight * MOBILE_PREVIEW_SHARE_OF_PAGE_HEIGHT * MOBILE_PREVIEW_WIDTH_TO_HEIGHT_RATIO
            UpdateNotesSectionView(
                section = CurrentUpdateNotes[page],
                previewMaxWidth = previewMaxWidth,
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(sectionScrollStates[page])
                    .padding(contentPadding)
                    .padding(horizontal = UpdateDialogPadding)
            )
        }
    }
}

@Composable
private fun UpdateNotesSectionView(
    section: UpdateNotesSection,
    modifier: Modifier = Modifier,
    previewMaxWidth: Dp = Dp.Unspecified
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (section.screenshotPaths.isNotEmpty()) {
            UpdateScreenshotCarousel(section.screenshotPaths)
        }

        section.preview?.let { preview ->
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                contentAlignment = Alignment.TopCenter
            ) {
                Box(modifier = Modifier.widthIn(max = previewMaxWidth)) { preview() }
            }
        }

        UpdateNotesSectionHeading(section)

        section.description?.let { description ->
            Text(
                text = textWithBoldMarkedParts(stringResource(description)),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        section.items.forEach { item ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "•",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.outline
                )
                Text(
                    text = textWithBoldMarkedParts(stringResource(item)),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        section.linkUrl?.let { url -> UpdateNotesLink(url = url) }
    }
}

@Composable
private fun UpdateNotesLink(url: String) {
    val uriHandler = LocalUriHandler.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .clip(UpdateSectionListItemShape)
            .clickable { uriHandler.openUri(url) }
            .padding(vertical = 4.dp)
    ) {
        Text(
            text = url.removePrefix("https://"),
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            textDecoration = TextDecoration.Underline
        )
        Icon(
            painter = painterResource(Res.drawable.square_arrow_out_up_right),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(16.dp)
        )
    }
}

@Composable
private fun UpdateNotesSectionHeading(section: UpdateNotesSection) {
    Column {
        Text(
            text = stringResource(section.heading),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
        val newLabel = stringResource(Res.string.whatsnew_new)
        val whereToFind = section.whereToFind?.let { stringResource(it) }
        if (section.isNew || whereToFind != null) {
            Text(
                text = buildAnnotatedString {
                    if (section.isNew) {
                        withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)) {
                            append(newLabel)
                        }
                        if (whereToFind != null) append(UPDATE_NEW_LABEL_SEPARATOR)
                    }
                    whereToFind?.let { append(it) }
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.outline,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
    }
}

@Composable
private fun UpdateScreenshotCarousel(screenshotPaths: List<String>) {
    val pagerState = rememberPagerState { screenshotPaths.size }
    val coroutineScope = rememberCoroutineScope()
    var fullScreenScreenshotPath by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier.padding(bottom = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val pageWidth = minOf(maxWidth, UpdateScreenshotMaxHeight * UpdateScreenshotWidthToHeightRatio)
            val sidePadding = (maxWidth - pageWidth) / 2

            HorizontalPager(
                state = pagerState,
                pageSize = PageSize.Fixed(pageWidth),
                pageSpacing = 12.dp,
                contentPadding = PaddingValues(horizontal = sidePadding),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(pageWidth / UpdateScreenshotWidthToHeightRatio)
            ) { page ->
                UpdateScreenshot(
                    path = screenshotPaths[page],
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(UpdateScreenshotShape)
                        .clickable { fullScreenScreenshotPath = screenshotPaths[page] }
                )
            }
        }

        UpdatePageDots(
            pageCount = screenshotPaths.size,
            currentPage = pagerState.currentPage,
            onPageClick = { page -> coroutineScope.launch { pagerState.animateScrollToPage(page) } }
        )
    }

    fullScreenScreenshotPath?.let { path ->
        FullScreenUpdateScreenshot(path = path, onBack = { fullScreenScreenshotPath = null })
    }
}

@Composable
private fun UpdatePageDots(
    pageCount: Int,
    currentPage: Int,
    onPageClick: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(modifier = modifier) {
        repeat(pageCount) { page ->
            val dotColor = if (currentPage == page) {
                MaterialTheme.colorScheme.onSurface
            } else {
                MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
            }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(16.dp)
                    .clip(CircleShape)
                    .clickable { onPageClick(page) }
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
            }
        }
    }
}

@Composable
private fun UpdateScreenshot(path: String, modifier: Modifier) {
    val request = rememberUpdateScreenshotRequest(path) ?: return

    AsyncImage(
        model = request,
        contentDescription = null,
        contentScale = ContentScale.Fit,
        modifier = modifier
    )
}

@Composable
private fun FullScreenUpdateScreenshot(path: String, onBack: () -> Unit) {
    Dialog(onDismissRequest = onBack, properties = fullScreenDialogProperties()) {
        FullScreenImageScreen(
            request = rememberUpdateScreenshotRequest(path),
            localImagePath = null,
            hasLocalFile = false,
            thumbnailBoundsInRoot = null,
            imageWidthToHeightRatio = UpdateScreenshotWidthToHeightRatio,
            onBack = onBack,
            onDownload = {},
            onCopy = {},
            onDelete = {},
            showsActionBar = false
        )
    }
}

@Composable
private fun rememberUpdateScreenshotRequest(path: String): ImageRequest? {
    val screenshotBytes by produceState<ByteArray?>(initialValue = null, path) {
        value = withContext(Dispatchers.IO) { runCatching { Res.readBytes(path) }.getOrNull() }
    }
    val context = LocalPlatformContext.current
    return remember(screenshotBytes, context) {
        screenshotBytes?.let { bytes ->
            ImageRequest.Builder(context)
                .data(bytes)
                .memoryCacheKey(path)
                .build()
        }
    }
}
