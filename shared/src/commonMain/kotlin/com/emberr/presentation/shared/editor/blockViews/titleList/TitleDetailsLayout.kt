// The scrolling details of a movie or book, with the bar of statuses floating over the bottom.
package com.emberr.presentation.shared.editor.blockViews.titleList

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.shared.components.text.shrinkToFitOneLine
import com.emberr.presentation.shared.components.visuals.EmberrBlur
import com.emberr.presentation.shared.components.visuals.customEmberrShadow
import com.emberr.presentation.shared.components.visuals.emberrBlur
import com.emberr.presentation.shared.components.visuals.emberrBorder
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource

private val DesktopDetailsPadding = 32.dp
private val PhoneDetailsPadding = 20.dp
private val DetailsPartGap = 24.dp
private val StatusBarHeight = 50.dp
private val StatusBarOuterPadding = 14.dp
private val StatusBarInnerPadding = 6.dp
private val StatusBarMaxWidth = 520.dp
private val StatusGap = 4.dp
private val StatusHorizontalPadding = 8.dp
private val StatusDotSize = 8.dp
private val StatusDotToNameGap = 6.dp

/** One status in the bar: its name, its color, and what choosing it does. */
internal class StatusChoice(val name: String, val dotColor: Color, val isSelected: Boolean, val onChoose: (() -> Unit)?)

/** Scrolls the details with the same gap on every side, and keeps the status bar in view; without statuses there is no bar. */
@Composable
internal fun TitleDetailsLayout(statusChoices: List<StatusChoice>, modifier: Modifier, content: @Composable ColumnScope.() -> Unit) {
    val contentHazeState = remember { HazeState() }
    var statusBarHeightPx by remember { mutableIntStateOf(0) }
    val statusBarHeight = with(LocalDensity.current) { statusBarHeightPx.toDp() }
    val sidePadding = if (isDesktopPlatform) DesktopDetailsPadding else PhoneDetailsPadding

    Box(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .hazeSource(contentHazeState)
                .verticalScroll(rememberScrollState())
                .padding(start = sidePadding, end = sidePadding, top = sidePadding, bottom = statusBarHeight + sidePadding)
                .then(if (statusChoices.isEmpty()) Modifier.navigationBarsPadding() else Modifier),
            verticalArrangement = Arrangement.spacedBy(DetailsPartGap),
            content = content
        )
        if (statusChoices.isNotEmpty()) {
            StatusBar(
                choices = statusChoices,
                hazeState = contentHazeState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .onSizeChanged { statusBarHeightPx = it.height }
                    .navigationBarsPadding()
                    .padding(StatusBarOuterPadding)
                    .widthIn(max = StatusBarMaxWidth)
            )
        }
    }
}

/** Shows every status side by side in a floating pill, with the current one filled. */
@Composable
private fun StatusBar(choices: List<StatusChoice>, hazeState: HazeState, modifier: Modifier) {
    val colors = detailsColors()
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(StatusBarHeight)
            .emberrBorder(CircleShape)
            .customEmberrShadow(CircleShape)
            .clip(CircleShape)
            .emberrBlur(hazeState, EmberrBlur.Regular)
            .padding(StatusBarInnerPadding),
        horizontalArrangement = Arrangement.spacedBy(StatusGap)
    ) {
        choices.forEach { choice ->
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(if (choice.isSelected) colors.chipBackground else Color.Transparent)
                    .then(if (choice.onChoose != null) Modifier.clickable(onClick = choice.onChoose) else Modifier)
                    .padding(horizontal = StatusHorizontalPadding),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(modifier = Modifier.size(StatusDotSize).background(choice.dotColor, CircleShape))
                Spacer(modifier = Modifier.width(StatusDotToNameGap))
                Text(
                    text = choice.name,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (choice.isSelected) FontWeight.Medium else FontWeight.Normal,
                    color = if (choice.isSelected) colors.text else colors.secondaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    autoSize = shrinkToFitOneLine(MaterialTheme.typography.labelSmall)
                )
            }
        }
    }
}
