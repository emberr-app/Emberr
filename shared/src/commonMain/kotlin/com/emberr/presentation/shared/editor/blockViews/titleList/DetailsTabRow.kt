// The row of tabs in a movie's or book's details.
package com.emberr.presentation.shared.editor.blockViews.titleList

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.emberr.presentation.shared.components.controls.EmberrTab

private val ScrollFadeWidth = 40.dp

/** Shows the tabs of a details sheet as pills that scroll sideways when they don't fit. */
@Composable
internal fun <Tab> DetailsTabRow(
    tabs: List<Tab>,
    selectedTab: Tab,
    labelOf: @Composable (Tab) -> String,
    onSelectTab: (Tab) -> Unit
) {
    val colors = detailsColors()
    val scrollState = rememberScrollState()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .fadesWhereItScrolls(scrollState)
            .horizontalScroll(scrollState),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        tabs.forEach { tab ->
            EmberrTab(
                label = labelOf(tab),
                isSelected = tab == selectedTab,
                contentColor = colors.text,
                selectedBackground = colors.chipBackground,
                onClick = { onSelectTab(tab) }
            )
        }
    }
}

/** Fades the start and end of a sideways scrolling row while more content is hidden there. */
internal fun Modifier.fadesWhereItScrolls(scrollState: ScrollState): Modifier =
    graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        .drawWithContent {
            drawContent()
            val fadeFraction = (ScrollFadeWidth.toPx() / size.width).coerceAtMost(0.5f)
            val startColor = if (scrollState.canScrollBackward) Color.Transparent else Color.Black
            val endColor = if (scrollState.canScrollForward) Color.Transparent else Color.Black
            drawRect(
                brush = Brush.horizontalGradient(
                    0f to startColor,
                    fadeFraction to Color.Black,
                    1f - fadeFraction to Color.Black,
                    1f to endColor
                ),
                blendMode = BlendMode.DstIn
            )
        }
