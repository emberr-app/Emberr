// The What's New page: a note-like page listing what the current update brings.
package com.emberr.presentation.whatsnew

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.emberr.domain.update.LATEST_RELEASE_PAGE_URL
import com.emberr.domain.util.system.appVersionName
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.shared.components.visuals.EmberrBlur
import com.emberr.presentation.shared.components.layout.EmberrTopHeaderBar
import com.emberr.presentation.shared.components.layout.PageHeaderTopPadding
import com.emberr.presentation.shared.components.layout.pageHasBackButton
import com.emberr.presentation.shared.components.visuals.emberrBorderColor
import com.emberr.presentation.shared.components.text.textWithBoldMarkedParts
import com.emberr.presentation.shared.components.layout.topHeaderBarPadding
import com.emberr.presentation.shared.components.layout.titleUnlessShownInTab
import com.emberr.presentation.shared.editor.centeredWithMaxWidth
import com.emberr.presentation.shared.editor.move.DesktopDragHandleGutter
import com.emberr.presentation.shared.icons.NoteIconView
import com.emberr.ui.theme.NotePaperTextureBox
import com.emberr.ui.theme.PaperTextureArea
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.common_back
import emberr.shared.generated.resources.square_arrow_out_up_right
import emberr.shared.generated.resources.whatsnew_in_this_update
import emberr.shared.generated.resources.whatsnew_new
import emberr.shared.generated.resources.whatsnew_title
import emberr.shared.generated.resources.whatsnew_update_devices_description
import emberr.shared.generated.resources.whatsnew_update_devices_heading
import emberr.shared.generated.resources.whatsnew_version
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private const val WHATS_NEW_ICON = "🎉"
private const val TITLE_ITEM_INDEX = 1
private const val ITEMS_BEFORE_FIRST_SECTION = 4
private const val UPDATE_NEW_LABEL_SEPARATOR = "  ·  "
private const val PHONE_COVER_NUMBER_SIZE_TIMES_TITLE = 5.6f
private const val DESKTOP_COVER_NUMBER_SIZE_TIMES_TITLE = 9f
private const val COVER_NUMBER_SHARE_BELOW_EDGE = 0.2f
private val PhoneCoverHeight = 210.dp
private val DesktopCoverHeight = 260.dp
private val WhatsNewTextMaxWidth = 900.dp
private val PhoneTextInset = 19.dp
private val DesktopTextInset = DesktopDragHandleGutter + 35.dp
private val PhoneIconShiftLeft = 2.dp
private val DesktopIconShiftLeft = 5.dp
private val NoteIconSize = 58.dp
private val TopBarSidePadding = if (isDesktopPlatform) 22.dp else 16.dp
private val SectionRowShape = RoundedCornerShape(8.dp)
private val CalloutShape = RoundedCornerShape(12.dp)
private val PageBottomSpace = 64.dp
private val SectionNumberWidth = 28.dp
private val BulletWidth = 20.dp

private val textInset: Dp get() = if (isDesktopPlatform) DesktopTextInset else PhoneTextInset

private val whatsNewContentMaxWidth: Dp get() = WhatsNewTextMaxWidth + textInset * 2

private val shortAppVersion: String?
    get() = appVersionName?.split('.')?.take(3)?.joinToString(".")

/** Shows the update notes with their cover, contents list and sections. */
@Composable
fun WhatsNewScreen(onClose: () -> Unit) {
    val hazeState = remember { HazeState() }
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    val density = LocalDensity.current
    var topBarHeightPx by remember { mutableIntStateOf(0) }
    val topEdgeFadeInPx = with(density) { 48.dp.toPx() }
    val topEdgeFadeAlpha by remember {
        derivedStateOf {
            if (listState.firstVisibleItemIndex > 0) 1f
            else (listState.firstVisibleItemScrollOffset / topEdgeFadeInPx).coerceIn(0f, 1f)
        }
    }
    val titleVisibility by remember { derivedStateOf { titleScrolledAwayShare(listState) } }
    val bottomSpace = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + PageBottomSpace

    fun showSection(sectionIndex: Int) {
        coroutineScope.launch {
            listState.animateScrollToItem(
                index = ITEMS_BEFORE_FIRST_SECTION + sectionIndex,
                scrollOffset = -topBarHeightPx
            )
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        NotePaperTextureBox(area = PaperTextureArea.NOTES, modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(bottom = bottomSpace),
                modifier = Modifier
                    .fillMaxSize()
                    .hazeSource(state = hazeState)
            ) {
                item(key = "cover") { WhatsNewCover() }
                item(key = "title") { WhatsNewTitle() }
                item(key = "update_devices") { UpdateAllDevicesCallout() }
                item(key = "contents") { WhatsNewContents(onOpenSection = ::showSection) }
                itemsIndexed(CurrentUpdateNotes) { sectionIndex, section ->
                    UpdateNotesSectionView(
                        sectionIndex = sectionIndex,
                        section = section,
                        modifier = Modifier
                            .centeredWithMaxWidth(whatsNewContentMaxWidth)
                            .padding(horizontal = textInset)
                    )
                }
            }
        }

        EmberrTopHeaderBar(
            title = titleUnlessShownInTab(stringResource(Res.string.whatsnew_title)),
            titleVisibility = titleVisibility,
            onTitleClick = {
                // Scrolls back to the top of the page.
                coroutineScope.launch { listState.animateScrollToItem(0) }
            },
            topEdgeFadeAlpha = topEdgeFadeAlpha,
            hazeState = hazeState,
            hazeStyle = EmberrBlur.Regular,
            contentPadding = topHeaderBarPadding(
                top = PageHeaderTopPadding,
                horizontal = TopBarSidePadding
            ),
            showBackButton = pageHasBackButton(),
            reserveBackButtonSpace = false,
            backTooltip = stringResource(Res.string.common_back),
            onBackClick = onClose,
            onPositioned = { coordinates -> topBarHeightPx = coordinates.size.height }
        )
    }
}

private fun titleScrolledAwayShare(listState: LazyListState): Float {
    return when {
        listState.firstVisibleItemIndex > TITLE_ITEM_INDEX -> 1f
        listState.firstVisibleItemIndex < TITLE_ITEM_INDEX -> 0f
        else -> {
            val titleHeight = listState.layoutInfo.visibleItemsInfo.firstOrNull()?.size ?: return 0f
            if (titleHeight == 0) 0f else (listState.firstVisibleItemScrollOffset.toFloat() / titleHeight).coerceIn(0f, 1f)
        }
    }
}

@Composable
private fun WhatsNewCover() {
    val coverHeight = if (isDesktopPlatform) DesktopCoverHeight else PhoneCoverHeight
    val iconShiftLeft = if (isDesktopPlatform) DesktopIconShiftLeft else PhoneIconShiftLeft

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(coverHeight)
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(MaterialTheme.colorScheme.surface)
                .clipToBounds()
        ) {
            shortAppVersion?.let { version -> CoverVersionNumber(version, modifier = Modifier.align(Alignment.BottomCenter)) }
        }

        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .centeredWithMaxWidth(whatsNewContentMaxWidth)
                .fillMaxWidth()
                .padding(horizontal = textInset)
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .offset(x = -iconShiftLeft)
                    .graphicsLayer { translationY = 36.dp.toPx() }
                    .height(80.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                NoteIconView(savedIcon = WHATS_NEW_ICON, iconSize = NoteIconSize, modifier = Modifier.padding(bottom = 4.dp)) { emoji ->
                    Text(
                        text = emoji,
                        style = TextStyle(fontSize = 58.sp, textAlign = TextAlign.Center, lineHeight = 58.sp)
                    )
                }
            }
        }
    }
}

@Composable
private fun CoverVersionNumber(version: String, modifier: Modifier = Modifier) {
    val sizeTimesTitle = if (isDesktopPlatform) DESKTOP_COVER_NUMBER_SIZE_TIMES_TITLE else PHONE_COVER_NUMBER_SIZE_TIMES_TITLE
    val numberStyle = MaterialTheme.typography.titleLarge.let { titleStyle ->
        val numberSize = titleStyle.fontSize * sizeTimesTitle
        titleStyle.copy(fontSize = numberSize, lineHeight = numberSize, letterSpacing = (-0.04).em)
    }
    val shareBelowEdge = with(LocalDensity.current) { (numberStyle.fontSize * COVER_NUMBER_SHARE_BELOW_EDGE).toDp() }

    Box(
        modifier = modifier
            .centeredWithMaxWidth(whatsNewContentMaxWidth)
            .fillMaxWidth()
            .padding(horizontal = textInset)
    ) {
        Text(
            text = version,
            style = numberStyle,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .offset(y = shareBelowEdge)
        )
    }
}

@Composable
private fun WhatsNewTitle() {
    val titleStyle = MaterialTheme.typography.titleLarge.let {
        it.copy(fontSize = it.fontSize * 1.5f, lineHeight = it.lineHeight * 1.2f)
    }
    Column(
        modifier = Modifier
            .centeredWithMaxWidth(whatsNewContentMaxWidth)
            .fillMaxWidth()
            .padding(horizontal = textInset)
            .padding(top = 48.dp)
    ) {
        Text(
            text = stringResource(Res.string.whatsnew_title),
            style = titleStyle,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
        appVersionName?.let { version ->
            Text(
                text = stringResource(Res.string.whatsnew_version, version),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.outline,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
    }
}

@Composable
private fun UpdateAllDevicesCallout() {
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .centeredWithMaxWidth(whatsNewContentMaxWidth)
            .fillMaxWidth()
            .padding(horizontal = textInset)
            .padding(top = 32.dp)
            .background(MaterialTheme.colorScheme.surface, CalloutShape)
            .padding(16.dp)
    ) {
        Text(
            text = stringResource(Res.string.whatsnew_update_devices_heading),
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = stringResource(Res.string.whatsnew_update_devices_description),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
        UpdateNotesLink(url = LATEST_RELEASE_PAGE_URL)
    }
}

@Composable
private fun WhatsNewContents(onOpenSection: (Int) -> Unit) {
    Column(
        modifier = Modifier
            .centeredWithMaxWidth(whatsNewContentMaxWidth)
            .fillMaxWidth()
            .padding(horizontal = textInset)
            .padding(top = 32.dp)
    ) {
        Text(
            text = stringResource(Res.string.whatsnew_in_this_update),
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(bottom = 8.dp)
        )
        CurrentUpdateNotes.forEachIndexed { index, section ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(SectionRowShape)
                    .clickable { onOpenSection(index) }
                    .heightIn(min = 44.dp)
                    .padding(vertical = 10.dp)
            ) {
                Text(
                    text = sectionNumberLabel(index),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.outline,
                    modifier = Modifier.widthIn(min = SectionNumberWidth)
                )
                Text(
                    text = stringResource(section.heading),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                if (section.isNew) {
                    Text(
                        text = stringResource(Res.string.whatsnew_new),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.outline,
                        modifier = Modifier.padding(start = 12.dp)
                    )
                }
            }
        }
    }
}

private fun sectionNumberLabel(sectionIndex: Int): String = "${sectionIndex + 1}."

@Composable
private fun UpdateNotesSectionView(sectionIndex: Int, section: UpdateNotesSection, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Box(
            modifier = Modifier
                .padding(top = 40.dp, bottom = 32.dp)
                .fillMaxWidth()
                .height(1.dp)
                .background(emberrBorderColor)
        )

        UpdateNotesSectionHeading(sectionIndex, section)

        section.preview?.let { preview ->
            Box(modifier = Modifier.padding(top = 16.dp)) { preview() }
        }

        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(top = 20.dp)
        ) {
            section.items.forEach { item ->
                Row {
                    Text(
                        text = "•",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.outline,
                        modifier = Modifier.widthIn(min = BulletWidth)
                    )
                    Text(
                        text = textWithBoldMarkedParts(stringResource(item)),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@Composable
private fun UpdateNotesLink(url: String) {
    val uriHandler = LocalUriHandler.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .clip(SectionRowShape)
            .clickable { uriHandler.openUri(url) }
            .padding(vertical = 4.dp)
    ) {
        Text(
            text = url.removePrefix("https://"),
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Bold,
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
private fun UpdateNotesSectionHeading(sectionIndex: Int, section: UpdateNotesSection) {
    Column {
        Text(
            text = buildAnnotatedString {
                withStyle(SpanStyle(color = MaterialTheme.colorScheme.outline)) {
                    append(sectionNumberLabel(sectionIndex))
                    append(" ")
                }
                append(stringResource(section.heading))
            },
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
                        withStyle(SpanStyle(fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurface)) {
                            append(newLabel)
                        }
                        if (whereToFind != null) append(UPDATE_NEW_LABEL_SEPARATOR)
                    }
                    whereToFind?.let { append(it) }
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.outline,
                modifier = Modifier.padding(top = 6.dp)
            )
        }
    }
}
