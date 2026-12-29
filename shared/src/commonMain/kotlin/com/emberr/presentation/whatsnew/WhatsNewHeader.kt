// The top of every What's New page: the progress bar, the Emberr name and the close button.
package com.emberr.presentation.whatsnew

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.shared.components.buttons.PlainIconButton
import com.emberr.presentation.shared.components.layout.LocalWindowButtonsHeight
import com.emberr.presentation.shared.stableStatusBarsPadding
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.common_close
import emberr.shared.generated.resources.emberr_logo
import emberr.shared.generated.resources.x
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private const val WORDMARK = "emberr"
private const val PAGE_AHEAD_ALPHA = 0.22f
private val HeaderTopPadding = if (isDesktopPlatform) 20.dp else 12.dp
private val SegmentHeight = 4.dp
private val SegmentGap = 6.dp
private val NameRowTopGap = 8.dp
private val NameRowHeight = 44.dp
private val LogoSize = 22.dp
private val LogoToNameGap = 8.dp
private val CloseIconSize = 22.dp

/** Moves the close icon to the edge, since its tap area is wider than the icon. */
private val CloseButtonShift = (NameRowHeight - CloseIconSize) / 2

internal val NarrowPageSidePadding = 20.dp
internal val WidePageSidePadding = 48.dp

/** How much room the header takes below the status bar. */
internal val WhatsNewHeaderHeight = HeaderTopPadding + SegmentHeight + NameRowTopGap + NameRowHeight

/** Shows how far along the pages are, whose news this is, and the button that closes it. */
@Composable
internal fun WhatsNewHeader(pager: WhatsNewPager, isWide: Boolean, onClose: () -> Unit) {
    val inkColor = whatsNewInkColor
    val closeLabel = stringResource(Res.string.common_close)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .whatsNewTopInsets()
            .padding(horizontal = pageSidePadding(isWide))
            .padding(top = HeaderTopPadding)
    ) {
        ProgressSegments(pager)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(top = NameRowTopGap).height(NameRowHeight)
        ) {
            Icon(
                painter = painterResource(Res.drawable.emberr_logo),
                contentDescription = null,
                tint = inkColor,
                modifier = Modifier.size(LogoSize)
            )
            Text(
                text = WORDMARK,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Bold,
                color = inkColor,
                modifier = Modifier.padding(start = LogoToNameGap)
            )
            Spacer(modifier = Modifier.weight(1f))
            Box(modifier = Modifier.offset(x = CloseButtonShift)) {
                PlainIconButton(
                    icon = painterResource(Res.drawable.x),
                    contentDescription = closeLabel,
                    tint = inkColor,
                    iconSize = CloseIconSize,
                    tooltip = closeLabel,
                    onClick = onClose
                )
            }
        }
    }
}

/** One short line per page, filled up to the open one. */
@Composable
private fun ProgressSegments(pager: WhatsNewPager) {
    val inkColor = whatsNewInkColor
    Row(
        horizontalArrangement = Arrangement.spacedBy(SegmentGap),
        modifier = Modifier
            .fillMaxWidth()
            .semantics {
                progressBarRangeInfo = ProgressBarRangeInfo(
                    current = (pager.pageIndex + 1).toFloat(),
                    range = 0f..pager.pageCount.toFloat()
                )
            }
    ) {
        repeat(pager.pageCount) { pageIndex ->
            val segmentColor by animateColorAsState(
                if (pageIndex <= pager.pageIndex) inkColor else inkColor.copy(alpha = PAGE_AHEAD_ALPHA)
            )
            Box(modifier = Modifier.weight(1f).height(SegmentHeight).background(segmentColor, CircleShape))
        }
    }
}

/** The space between a page's content and the sides of the screen. */
internal fun pageSidePadding(isWide: Boolean): Dp = if (isWide) WidePageSidePadding else NarrowPageSidePadding

/** Keeps content below the status bar on phones and below the window buttons on desktop. */
@Composable
internal fun Modifier.whatsNewTopInsets(): Modifier =
    if (isDesktopPlatform) padding(top = LocalWindowButtonsHeight.current) else stableStatusBarsPadding()
