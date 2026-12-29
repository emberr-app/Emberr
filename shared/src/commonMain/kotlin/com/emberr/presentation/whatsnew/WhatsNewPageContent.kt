// Lays out the What's New pages: text above the preview on phones, text beside it on wide screens.
package com.emberr.presentation.whatsnew

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.emberr.domain.util.system.appVersionName
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.shared.components.buttons.EmberrButtonPrimary
import com.emberr.presentation.shared.components.buttons.EmberrButtonSecondary
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.common_back
import emberr.shared.generated.resources.emberr_logo
import emberr.shared.generated.resources.onboarding_continue
import emberr.shared.generated.resources.whatsnew_done
import emberr.shared.generated.resources.whatsnew_intro_description
import emberr.shared.generated.resources.whatsnew_next_page
import emberr.shared.generated.resources.whatsnew_previous_page
import emberr.shared.generated.resources.whatsnew_title
import emberr.shared.generated.resources.whatsnew_version
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private const val SOFT_INK_ALPHA = 0.78f
private const val HEADING_LINE_HEIGHT_TIMES_SIZE = 1.2f
private val IntroLogoSize = 96.dp
private val IntroTextMaxWidth = 360.dp
private val IntroLinesGap = 12.dp
private val IntroLogoToVersionGap = 28.dp
private val NarrowIntroTitleSize = 42.sp
private val WideIntroTitleSize = 52.sp
internal val NarrowHeadingSize = 28.sp
internal val WideHeadingSize = 36.sp
private val HeadingToDescriptionGap = 10.dp
private val NarrowTextTopGap = 12.dp
private val NarrowTextToPreviewGap = 24.dp
private val NarrowTextMaxWidth = 420.dp
private val WideTextWidth = 336.dp
private val WideTextToPreviewGap = 48.dp
private val WidePreviewTopGap = 12.dp
private val WidePreviewBottomGap = 40.dp
private val ButtonGap = 12.dp
private val ButtonMinWidth = 128.dp
private val NarrowButtonBottomGap = 32.dp
private val WideButtonBottomGap = 40.dp
private val ContentToButtonsGap = 16.dp

/** Shows the page's own layout; screen readers can turn the page from its text. */
@Composable
internal fun WhatsNewPageContent(page: WhatsNewPage, isWide: Boolean, pager: WhatsNewPager, onClose: () -> Unit) {
    val topModifier = Modifier.fillMaxSize().whatsNewTopInsets().padding(top = WhatsNewHeaderHeight)
    when (page) {
        is WhatsNewPage.Intro -> CenteredPage(isWide, pager, onClose, topModifier) { IntroText(isWide, pager) }
        is WhatsNewPage.SmallerChanges -> CenteredPage(isWide, pager, onClose, topModifier) { SmallerChangesList(isWide) }
        is WhatsNewPage.Feature ->
            if (isWide) WideFeaturePage(page, pager, onClose, topModifier) else NarrowFeaturePage(page, pager, onClose, topModifier)
    }
}

/** Centers the first and last page's content, which scrolls when it is too tall, above the button. */
@Composable
private fun CenteredPage(
    isWide: Boolean,
    pager: WhatsNewPager,
    onClose: () -> Unit,
    modifier: Modifier,
    content: @Composable () -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = modifier.navigationBarsPadding()) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.weight(1f).fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = pageSidePadding(isWide), vertical = ContentToButtonsGap)
            ) {
                content()
            }
        }
        PageButtons(
            pager = pager,
            onClose = onClose,
            fillsWidth = !isWide,
            modifier = Modifier
                .padding(horizontal = pageSidePadding(isWide))
                .padding(top = ContentToButtonsGap, bottom = if (isWide) WideButtonBottomGap else NarrowButtonBottomGap)
        )
    }
}

/** The logo, the version and a line about what this update brings. */
@Composable
private fun IntroText(isWide: Boolean, pager: WhatsNewPager) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.turnsPagesForScreenReaders(pager)) {
        Icon(
            painter = painterResource(Res.drawable.emberr_logo),
            contentDescription = null,
            tint = whatsNewInkColor,
            modifier = Modifier.size(IntroLogoSize)
        )
        Spacer(modifier = Modifier.height(IntroLogoToVersionGap))
        appVersionName?.let { version ->
            DescriptionText(text = stringResource(Res.string.whatsnew_version, version), textAlign = TextAlign.Center)
            Spacer(modifier = Modifier.height(IntroLinesGap))
        }
        HeadingText(
            text = stringResource(Res.string.whatsnew_title),
            fontSize = if (isWide) WideIntroTitleSize else NarrowIntroTitleSize,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(IntroLinesGap))
        DescriptionText(
            text = stringResource(Res.string.whatsnew_intro_description),
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = IntroTextMaxWidth)
        )
    }
}

/** The text at the top and the preview below it, running off the bottom of the screen on phones. */
@Composable
private fun NarrowFeaturePage(page: WhatsNewPage.Feature, pager: WhatsNewPager, onClose: () -> Unit, modifier: Modifier) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = modifier) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .padding(horizontal = NarrowPageSidePadding)
                .padding(top = NarrowTextTopGap)
                .widthIn(max = NarrowTextMaxWidth)
                .turnsPagesForScreenReaders(pager)
        ) {
            HeadingText(text = stringResource(page.heading), fontSize = NarrowHeadingSize, textAlign = TextAlign.Center)
            Spacer(modifier = Modifier.height(HeadingToDescriptionGap))
            DescriptionText(text = page.description(), textAlign = TextAlign.Center)
        }
        Spacer(modifier = Modifier.height(NarrowTextToPreviewGap))
        Box(modifier = Modifier.weight(1f).fillMaxWidth().clipToBounds()) { page.preview() }
        if (isDesktopPlatform) {
            PageButtons(
                pager = pager,
                onClose = onClose,
                fillsWidth = true,
                modifier = Modifier.padding(horizontal = NarrowPageSidePadding, vertical = ContentToButtonsGap)
            )
        }
    }
}

/** The text and buttons on the left, and the preview filling the rest of the page. */
@Composable
private fun WideFeaturePage(page: WhatsNewPage.Feature, pager: WhatsNewPager, onClose: () -> Unit, modifier: Modifier) {
    Row(modifier = modifier.padding(start = WidePageSidePadding)) {
        Column(modifier = Modifier.width(WideTextWidth).fillMaxHeight().navigationBarsPadding()) {
            Box(contentAlignment = Alignment.CenterStart, modifier = Modifier.weight(1f)) {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()).turnsPagesForScreenReaders(pager)) {
                    HeadingText(text = stringResource(page.heading), fontSize = WideHeadingSize, textAlign = TextAlign.Start)
                    Spacer(modifier = Modifier.height(HeadingToDescriptionGap))
                    DescriptionText(text = page.description(), textAlign = TextAlign.Start)
                }
            }
            PageButtons(
                pager = pager,
                onClose = onClose,
                fillsWidth = false,
                modifier = Modifier.padding(top = ContentToButtonsGap, bottom = WideButtonBottomGap)
            )
        }
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .padding(start = WideTextToPreviewGap, top = WidePreviewTopGap, bottom = if (isDesktopPlatform) WidePreviewBottomGap else 0.dp)
        ) {
            page.preview()
        }
    }
}

/** Back and Continue, or Done on the last page; phones only show the one that moves on. */
@Composable
private fun PageButtons(pager: WhatsNewPager, onClose: () -> Unit, fillsWidth: Boolean, modifier: Modifier = Modifier) {
    val showsBackButton = isDesktopPlatform && !pager.isOnFirstPage
    Row(horizontalArrangement = Arrangement.spacedBy(ButtonGap), modifier = modifier) {
        val buttonModifier = if (fillsWidth) Modifier.weight(1f) else Modifier.widthIn(min = ButtonMinWidth)
        if (showsBackButton) {
            EmberrButtonSecondary(text = stringResource(Res.string.common_back), onClick = pager::goBack, modifier = buttonModifier)
        }
        if (pager.isOnLastPage) {
            EmberrButtonPrimary(text = stringResource(Res.string.whatsnew_done), onClick = onClose, modifier = buttonModifier)
        } else {
            EmberrButtonPrimary(text = stringResource(Res.string.onboarding_continue), onClick = pager::goForward, modifier = buttonModifier)
        }
    }
}

/** The big bold text of a page. */
@Composable
internal fun HeadingText(text: String, fontSize: TextUnit, textAlign: TextAlign) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleLarge.withHeadingSize(fontSize),
        fontWeight = FontWeight.Bold,
        color = whatsNewInkColor,
        textAlign = textAlign
    )
}

/** Makes the title style as big as a page heading, with lines to match. */
private fun TextStyle.withHeadingSize(headingSize: TextUnit): TextStyle =
    copy(fontSize = headingSize, lineHeight = headingSize * HEADING_LINE_HEIGHT_TIMES_SIZE)

/** The softer text under a heading. */
@Composable
internal fun DescriptionText(text: String, textAlign: TextAlign, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyLarge,
        color = whatsNewInkColor.copy(alpha = SOFT_INK_ALPHA),
        textAlign = textAlign,
        modifier = modifier
    )
}

/** Reads a page's text as one item that offers the next and previous page. */
@Composable
private fun Modifier.turnsPagesForScreenReaders(pager: WhatsNewPager): Modifier {
    val nextPageLabel = stringResource(Res.string.whatsnew_next_page)
    val previousPageLabel = stringResource(Res.string.whatsnew_previous_page)
    return semantics(mergeDescendants = true) {
        customActions = listOfNotNull(
            if (pager.isOnLastPage) null else pageTurnAction(nextPageLabel, pager::goForward),
            if (pager.isOnFirstPage) null else pageTurnAction(previousPageLabel, pager::goBack)
        )
    }
}

/** An action screen readers list by its label. */
private fun pageTurnAction(label: String, turnPage: () -> Unit): CustomAccessibilityAction =
    CustomAccessibilityAction(label) {
        turnPage()
        true
    }
